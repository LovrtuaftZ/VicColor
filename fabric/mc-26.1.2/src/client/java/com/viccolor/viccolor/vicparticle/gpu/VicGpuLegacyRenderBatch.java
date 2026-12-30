// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** BufferBuilder 回退路径；Phase 6 在 Legacy 路径上可选 CPU 视锥剔除。 */
final class VicGpuLegacyRenderBatch {

    private static final int FLOATS_PER_VERTEX = 7;
    private static final int VERTS_PER_QUAD = 4;
    private static final int FLOATS_PER_QUAD = FLOATS_PER_VERTEX * VERTS_PER_QUAD;

    private float[] vertexScratch;
    private static final Vector3f[] CORNERS = {
        new Vector3f(-1f, -1f, 0f),
        new Vector3f(-1f, 1f, 0f),
        new Vector3f(1f, 1f, 0f),
        new Vector3f(1f, -1f, 0f)
    };
    private static final Vector3f ROTATED_SCRATCH = new Vector3f();

    void renderBucket(
            List<VicGpuParticleInstance> instances,
            VicGpuParticleSpriteBinding binding,
            PoseStack poseStack,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager,
            boolean applyParticleModelView) {
        if (instances.isEmpty()) {
            return;
        }

        // Sodium / Iris 下 RenderSystem 矩阵与粒子坐标空间不一致，CPU 视锥会误剔除全部粒子。
        final List<VicGpuParticleInstance> drawList;
        if (VicGpuComputeConfig.enableLegacyCpuCull()) {
            drawList = filterVisible(instances, camera, partialTick);
            if (drawList.isEmpty()) {
                return;
            }
        } else {
            drawList = instances;
        }

        if (VicGpuDrawOrder.needsTranslucentSort(binding.layer())) {
            VicGpuDrawOrder.sortBackToFront(drawList, camera, partialTick);
        }

        int neededFloats = drawList.size() * FLOATS_PER_QUAD;
        if (vertexScratch == null || vertexScratch.length < neededFloats) {
            vertexScratch = new float[neededFloats];
        }

        Quaternionf rotation = camera.rotation();
        float[] uvs = binding.cornerUvs();
        Vector3f rotated = ROTATED_SCRATCH;

        for (int index = 0; index < drawList.size(); index++) {
            VicGpuParticleInstance inst = drawList.get(index);
            double cx = inst.renderX(partialTick) - VicGpuGlCompat.camX(camera);
            double cy = inst.renderY(partialTick) - VicGpuGlCompat.camY(camera);
            double cz = inst.renderZ(partialTick) - VicGpuGlCompat.camZ(camera);
            float half = inst.quadSize;
            int base = index * FLOATS_PER_QUAD;
            for (int corner = 0; corner < 4; corner++) {
                rotated.set(CORNERS[corner]);
                rotated.rotate(rotation);
                rotated.mul(half);
                rotated.add((float) cx, (float) cy, (float) cz);
                int vi = base + corner * FLOATS_PER_VERTEX;
                vertexScratch[vi] = rotated.x;
                vertexScratch[vi + 1] = rotated.y;
                vertexScratch[vi + 2] = rotated.z;
                vertexScratch[vi + 3] = uvs[corner * 2];
                vertexScratch[vi + 4] = uvs[corner * 2 + 1];
                vertexScratch[vi + 5] = inst.r;
                vertexScratch[vi + 6] = inst.g;
            }
        }

        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        if (applyParticleModelView) {
            VicGpuGlCompat.pushModelView(modelViewStack);
            VicGpuGlCompat.mulModelView(modelViewStack, poseStack.last().pose());
            VicGpuGlCompat.syncModelViewMatrix();
        }

        try {
            SingleQuadParticle.Layer layer = binding.layer();
            boolean irisLegacy = VicGpuShaderPackCompat.isShaderPackInUse();
            VicGpuLegacyDraw.drawQuads(
                    layer,
                    textureManager,
                    builder -> {
                        for (int i = 0; i < drawList.size(); i++) {
                            VicGpuParticleInstance inst = drawList.get(i);
                            int light =
                                    irisLegacy ? LightCoordsUtil.FULL_BRIGHT : inst.packedLight;
                            int base = i * FLOATS_PER_QUAD;
                            for (int corner = 0; corner < 4; corner++) {
                                int vi = base + corner * FLOATS_PER_VERTEX;
                                builder.addVertex(
                                                vertexScratch[vi],
                                                vertexScratch[vi + 1],
                                                vertexScratch[vi + 2])
                                        .setUv(vertexScratch[vi + 3], vertexScratch[vi + 4])
                                        .setColor(inst.r, inst.g, inst.b, inst.a)
                                        .setLight(light);
                            }
                        }
                    });
        } finally {
            if (applyParticleModelView) {
                VicGpuGlCompat.popModelView(modelViewStack);
                VicGpuGlCompat.syncModelViewMatrix();
            }
        }
    }

    void renderPackBucket(
            VicParticleRenderPack.BillboardBucket bucket,
            VicGpuParticleSpriteBinding binding,
            PoseStack poseStack,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager,
            boolean applyParticleModelView) {
        if (bucket == null || bucket.count() <= 0) {
            return;
        }

        int count = bucket.count();
        float[] world = bucket.instanceWorld();
        int[] lights = bucket.packedLights();
        if (VicGpuDrawOrder.needsTranslucentSort(binding.layer())) {
            VicGpuDrawOrder.sortBillboardPackBackToFront(world, lights, count, camera);
        }

        int neededFloats = count * FLOATS_PER_QUAD;
        if (vertexScratch == null || vertexScratch.length < neededFloats) {
            vertexScratch = new float[neededFloats];
        }

        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        Quaternionf rotation = camera.rotation();
        float[] uvs = binding.cornerUvs();
        Vector3f rotated = ROTATED_SCRATCH;
        boolean irisLegacy = VicGpuShaderPackCompat.isShaderPackInUse();

        for (int index = 0; index < count; index++) {
            int worldBase = index * 8;
            double cx = world[worldBase] - camX;
            double cy = world[worldBase + 1] - camY;
            double cz = world[worldBase + 2] - camZ;
            float half = world[worldBase + 3];
            float r = world[worldBase + 4];
            float g = world[worldBase + 5];
            float b = world[worldBase + 6];
            float a = world[worldBase + 7];
            int base = index * FLOATS_PER_QUAD;
            for (int corner = 0; corner < 4; corner++) {
                rotated.set(CORNERS[corner]);
                rotated.rotate(rotation);
                rotated.mul(half);
                rotated.add((float) cx, (float) cy, (float) cz);
                int vi = base + corner * FLOATS_PER_VERTEX;
                vertexScratch[vi] = rotated.x;
                vertexScratch[vi + 1] = rotated.y;
                vertexScratch[vi + 2] = rotated.z;
                vertexScratch[vi + 3] = uvs[corner * 2];
                vertexScratch[vi + 4] = uvs[corner * 2 + 1];
                vertexScratch[vi + 5] = r;
                vertexScratch[vi + 6] = g;
            }
        }

        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        if (applyParticleModelView) {
            VicGpuGlCompat.pushModelView(modelViewStack);
            VicGpuGlCompat.mulModelView(modelViewStack, poseStack.last().pose());
            VicGpuGlCompat.syncModelViewMatrix();
        }

        try {
            SingleQuadParticle.Layer layer = binding.layer();
            VicGpuLegacyDraw.drawQuads(
                    layer,
                    textureManager,
                    builder -> {
                        for (int index = 0; index < count; index++) {
                            int worldBase = index * 8;
                            float r = world[worldBase + 4];
                            float g = world[worldBase + 5];
                            float b = world[worldBase + 6];
                            float a = world[worldBase + 7];
                            int light =
                                    irisLegacy ? LightCoordsUtil.FULL_BRIGHT : lights[index];
                            int base = index * FLOATS_PER_QUAD;
                            for (int corner = 0; corner < 4; corner++) {
                                int vi = base + corner * FLOATS_PER_VERTEX;
                                builder.addVertex(
                                                vertexScratch[vi],
                                                vertexScratch[vi + 1],
                                                vertexScratch[vi + 2])
                                        .setUv(vertexScratch[vi + 3], vertexScratch[vi + 4])
                                        .setColor(r, g, b, a)
                                        .setLight(light);
                            }
                        }
                    });
        } finally {
            if (applyParticleModelView) {
                VicGpuGlCompat.popModelView(modelViewStack);
                VicGpuGlCompat.syncModelViewMatrix();
            }
        }
    }

    private static List<VicGpuParticleInstance> filterVisible(
            List<VicGpuParticleInstance> instances, Camera camera, float partialTick) {
        Matrix4f projection = VicGpuGlCompat.copyProjectionMatrix();
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
        Matrix4f clip = VicGpuFrustum.clipMatrix(projection, modelView);
        List<VicGpuParticleInstance> out = new ArrayList<>(instances.size());
        int culled = 0;
        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        for (VicGpuParticleInstance inst : instances) {
            double px = inst.renderX(partialTick) - camX;
            double py = inst.renderY(partialTick) - camY;
            double pz = inst.renderZ(partialTick) - camZ;
            if (VicGpuFrustum.isCenterVisibleInClip(px, py, pz, clip)) {
                out.add(inst);
            } else {
                culled++;
            }
        }
        if (!out.isEmpty() || culled > 0) {
            VicGpuPerformanceMonitor.recordCull(instances.size(), out.size(), culled);
        }
        return out;
    }
}
