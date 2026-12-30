// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** One uniform block and one draw per field. An instance is a tile of 256 quads so the
 * vertex cache can reuse two corners per particle. No particle vertex buffer is generated. */
final class FxFieldPass {
    private static final int TILE = 256;
    static final int BYTES = 11 * 16;
    private static final boolean SOFTWARE = Boolean.getBoolean("viccolor.field.software");
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath("viccolor", "core/field");
    // Intentionally optional. An incompatible resource pack must not fail the game's shader reload.
    private static final RenderPipeline FIELD = pipeline(false), STUDIO = pipeline(true);

    private static RenderPipeline pipeline(boolean studio) {
        return RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("viccolor", studio ? "pipeline/field_preview" : "pipeline/field"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.QUADS)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Field", UniformType.UNIFORM_BUFFER)
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
            .withColorTargetState(new ColorTargetState(new BlendFunction(
                    SourceFactor.ONE, DestFactor.ONE, studio ? SourceFactor.ONE : SourceFactor.ZERO,
                    studio ? DestFactor.ZERO : DestFactor.ONE)))
            .build();
    }

    private DynamicUniformStorage<Block> uniforms;
    private Block[] blocks = new Block[8], batch = new Block[0];
    private boolean failed, warned;
    private int active;
    private GpuBufferSlice deferred;
    int points, draws;

    void begin() {
        active = points = draws = 0;
        deferred = null;
    }

    static boolean studioAvailable() {
        return !SOFTWARE && RenderSystem.isOnRenderThread()
                && RenderSystem.getDevice().precompilePipeline(STUDIO).isValid();
    }

    boolean available() {
        if (SOFTWARE || failed) return false;
        if (active > 0) return true;
        try {
            if (RenderSystem.getDevice().precompilePipeline(FIELD).isValid()) {
                warned = false;
                return true;
            }
            if (!warned) LogUtils.getLogger().warn("VicColor field shader unavailable, using bounded software samples");
            warned = true;
        } catch (RuntimeException e) { disable(e); }
        return false;
    }

    void add(FxField f, FxScene.Layer layer, double x, double y, double z, Matrix3f view, float pixel) {
        if (active == blocks.length) blocks = Arrays.copyOf(blocks, active * 2);
        if (blocks[active] == null) blocks[active] = new Block();
        blocks[active++].set(f, layer, x, y, z, view, pixel, layer.facing);
    }

    void draw() {
        if (active == 0) return;
        if (batch.length != active) batch = Arrays.copyOf(blocks, active);
        if (FxFieldBudget.limit != FxFieldBudget.FULL) FxFieldBudget.constrain(batch, FxFieldBudget.limit);
        GpuBufferSlice projection = RenderSystem.getProjectionMatrixBuffer();
        if (FabricLoader.getInstance().isModLoaded("iris")) deferred = projection;
        else submit(batch, projection, FIELD);
    }

    void afterWorld() {
        if (deferred == null) return;
        GpuBufferSlice projection = deferred;
        deferred = null;
        long start = FxFrameLog.timer();
        var color = RenderSystem.outputColorTextureOverride;
        var depth = RenderSystem.outputDepthTextureOverride;
        try {
            var target = Minecraft.getInstance().getMainRenderTarget();
            RenderSystem.outputColorTextureOverride = target.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = target.getDepthTextureView();
            submit(batch, projection, FIELD);
        } finally {
            RenderSystem.outputColorTextureOverride = color;
            RenderSystem.outputDepthTextureOverride = depth;
            FxFrameLog.add(start, true);
        }
    }

    boolean studio(Block[] data, GpuBufferSlice projection) {
        begin();
        submit(data, projection, STUDIO);
        return !failed;
    }

    private void submit(Block[] data, GpuBufferSlice projection, RenderPipeline pipeline) {
        try {
            if (uniforms == null) uniforms = new DynamicUniformStorage<>("VicColor / field", BYTES, 16);
            var slices = uniforms.writeUniforms(data);
            var auto = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            var indices = auto.getBuffer(TILE * 6);
            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "VicColor / fields", RenderSystem.outputColorTextureOverride, OptionalInt.empty(),
                    RenderSystem.outputDepthTextureOverride, OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                pass.setUniform("Projection", projection);
                pass.setIndexBuffer(indices, auto.type());
                for (int i = 0; i < data.length; i++) {
                    int n = data[i].visible;
                    pass.setUniform("Field", slices[i]);
                    pass.drawIndexed(0, 0, 6 * Math.min(TILE, n), (n + TILE - 1) / TILE);
                    points += n;
                    draws++;
                }
            }
            uniforms.endFrame();
        } catch (RuntimeException e) {
            disable(e); // Following frames use the shared studio sampler.
        }
    }

    private void disable(RuntimeException e) {
        failed = true;
        LogUtils.getLogger().warn("VicColor switching to sampled fields for this world", e);
    }

    void clear() {
        if (uniforms != null) uniforms.close();
        uniforms = null;
        failed = warned = false;
        begin();
    }

    /** Columns 0..2 already contain the plane permutation, scale, orientation and camera basis.
     * The anchor subtraction happens in doubles, before the single float conversion. */
    static final class Block implements DynamicUniformStorage.DynamicUniform {
        final Matrix4f placement = new Matrix4f();
        int mode, seed, visible, stride, color, accent, aura, surface;
        float arms, turns, spin, flow, noise, size, pixel, intensity, glow, spread, limit;

        void set(FxField f, FxScene.Layer layer, double ax, double ay, double az, Matrix3f m, float pixel, boolean facing) {
            FxPose p = f.pose;
            double x = p.x(0,0,0), y = p.y(0,0,0), z = p.z(0,0,0);
            for (int i = 0; i < 4; i++) {
                double u = i == 0 ? f.radius : 0, v = i == 1 ? f.radius : 0, d = i == 2 ? f.depth : 0;
                double a = f.plane.equals("yz") ? d : u;
                double b = f.plane.equals("yz") ? u : f.plane.equals("xz") ? d : v;
                double c = f.plane.equals("xy") || f.plane.equals("view") ? d : v;
                double dx = i == 3 ? x : p.x(a,b,c)-x;
                double dy = i == 3 ? y : p.y(a,b,c)-y;
                double dz = i == 3 ? z : p.z(a,b,c)-z;
                double vx = facing ? dx : m.m00*dx + m.m10*dy + m.m20*dz;
                double vy = facing ? dy : m.m01*dx + m.m11*dy + m.m21*dz;
                double vz = facing ? dz : m.m02*dx + m.m12*dy + m.m22*dz;
                if (i == 3) { vx += ax; vy += ay; vz += az; }
                placement.set(i,0,(float) vx).set(i,1,(float) vy).set(i,2,(float) vz).set(i,3,i == 3 ? 1 : 0);
            }
            mode = f.shape; seed = f.seed; visible = f.visible; stride = f.stride;
            arms = f.arms; turns = (float) f.turns; spin = (float) f.spin; flow = (float) f.flow;
            noise = (float) f.noise; size = (float) f.size; this.pixel = pixel;
            double spacing = f.radius * f.scale / (f.size * Math.sqrt(f.count));
            intensity = (float) (f.alpha * Math.clamp(1.25 * Math.pow(spacing, 1.65), .025, 1));
            color = f.color; accent = f.accent; aura = layer.aura; surface = layer.surface;
            glow = (float) Math.min(6, layer.glow * f.gain); spread = layer.spread;
            // Limit overdraw when an observer flies inside a million-point performance.
            limit = (float) Math.clamp(Math.sqrt(5_000_000.0 / f.count), 2.6, 20);
        }

        private static void rgba(Std140Builder b, int c) {
            b.putVec4((c >>> 16 & 255)/255f, (c >>> 8 & 255)/255f, (c & 255)/255f, (c >>> 24)/255f);
        }

        @Override public void write(ByteBuffer data) {
            Std140Builder b = Std140Builder.intoBuffer(data);
            // The JOML native matrix fast path assumes a direct buffer. Write columns explicitly
            // so that heap-backed encoders and tests have exactly the same layout.
            for (int c = 0; c < 4; c++) b.putVec4(placement.get(c,0),placement.get(c,1),
                    placement.get(c,2),placement.get(c,3));
            b.putIVec4(mode, seed, visible, stride)
                    .putVec4(arms, turns, spin, flow).putVec4(noise, size, pixel, intensity);
            rgba(b, color); rgba(b, accent); rgba(b, aura);
            b.putVec4(glow, spread, surface, limit);
        }
    }
}
