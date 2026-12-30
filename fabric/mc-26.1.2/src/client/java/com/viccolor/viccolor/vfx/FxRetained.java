// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * One view only. Hold an immutable GPU copy after two identical stationary samples. Check the
 * actual visible list (after culling) on every render, including the order of duplicates.
 * Depth, projection, fog and texture bindings are read from the current pass on every draw.
 */
final class FxRetained {
    private static final int MAX_BYTES = 32 << 20;
    private static final boolean DISABLED = Boolean.getBoolean("viccolor.replay.disable");
    private final Quaternionf orientation = new Quaternionf();
    private final Vector4f white = new Vector4f(1, 1, 1, 1);
    private final Vector3f zero = new Vector3f();
    private final Matrix4f identity = new Matrix4f();
    private final ArrayList<Page> pages = new ArrayList<>();
    private Entry[] inputs = new Entry[16];
    private boolean possible, same, tracking, ready, capturing, failed;
    private float scale;
    private int lastCount, count, bytes, quads;

    static final class Entry {
        FxScene.Layer layer;
        FxFrame frame;
        double tick, x, y, z;
        float yaw;
    }

    void begin(Quaternionf rotation, float pixel) {
        count = 0;
        possible = !DISABLED && !failed;
        same = possible && tracking && pixel == scale && orientation.equals(rotation);
        orientation.set(rotation);
        scale = pixel;
    }

    void add(FxScene.Layer layer, FxFrame frame, double tick, double x, double y, double z, float yaw, boolean stable) {
        if (count == inputs.length) inputs = Arrays.copyOf(inputs, 2 * count);
        Entry e = inputs[count];
        if (e == null) inputs[count] = e = new Entry();
        possible &= stable && layer.plan.path() == null;
        same = same && e.layer == layer && e.tick == tick && e.x == x && e.y == y && e.z == z && e.yaw == yaw;
        e.layer = layer;
        e.frame = frame;
        e.tick = tick;
        e.yaw = yaw;
        e.x = x; e.y = y; e.z = z;
        count++;
    }

    int count() { return count; }
    Entry get(int index) { return inputs[index]; }

    boolean matches() {
        possible &= count != 0;
        same &= possible && count == lastCount;
        tracking = possible;
        for (int i = count; i < lastCount; i++) inputs[i].layer = null;
        lastCount = count;
        if (!same) drop();
        capturing = same && !ready;
        return same;
    }

    boolean ready() { return ready; }

    void release() {
        for (int i = 0; i < count; i++) {
            inputs[i].frame = null;
            if (!tracking) inputs[i].layer = null;
        }
    }

    void capture(RenderType type, ByteBuffer data, int indices) {
        if (!capturing) return;
        int length = data.remaining();
        if (length > MAX_BYTES - bytes) {
            drop();
            return;
        }
        try {
            var gpu = RenderSystem.getDevice().createBuffer(() -> "VicColor / still", GpuBuffer.USAGE_VERTEX, data.duplicate());
            pages.add(new Page(type, gpu, indices));
            bytes += length;
        } catch (RuntimeException unavailable) {
            failed = true;
            drop();
            LogUtils.getLogger().warn("VicColor paused-frame reuse unavailable, keeping streaming draws", unavailable);
        }
    }

    void finish(int produced) {
        if (capturing && produced > 0 && bytes == produced * 4 * 24) {
            ready = true;
            quads = produced;
            capturing = false;
        } else drop();
    }

    boolean capturing() { return capturing; }

    int draw() {
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        for (Page page : pages) {
            var indexBuffer = indices.getBuffer(page.indices);
            drawPage(page.type, page.vertices, indexBuffer, indices.type(), page.indices);
        }
        return quads;
    }

    /** Shared by captured meshes and the live, globally sorted index stream. */
    void drawPage(RenderType type, GpuBuffer vertices, GpuBuffer indexBuffer,
                  VertexFormat.IndexType indexType, int count) {
        var transform = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrix(), white, zero, identity);
        var atlas = Minecraft.getInstance().getTextureManager().getTexture(FxAtlas.ID);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var pass = encoder.createRenderPass(() -> "VicColor / quads",
                RenderSystem.outputColorTextureOverride, OptionalInt.empty(),
                RenderSystem.outputDepthTextureOverride, OptionalDouble.empty())) {
            pass.setPipeline(type.pipeline());
            var scissor = RenderSystem.getScissorStateForRenderTypeDraws();
            if (scissor.enabled()) pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            pass.setVertexBuffer(0, vertices);
            pass.bindTexture("Sampler0", atlas.getTextureView(), atlas.getSampler());
            pass.setIndexBuffer(indexBuffer, indexType);
            pass.drawIndexed(0, 0, count, 1);
        }
    }

    void drop() {
        ready = capturing = false;
        for (int i = 0; i < pages.size(); i++) pages.get(i).vertices.close();
        pages.clear();
        bytes = quads = 0;
    }

    void clear() {
        drop();
        tracking = false;
        for (int i = 0; i < lastCount; i++) {
            inputs[i].layer = null;
            inputs[i].frame = null;
        }
        lastCount = count = 0;
    }

    private record Page(RenderType type, GpuBuffer vertices, int indices) {}
}
