package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** BufferBuilder 回退路径；Phase 6 在 Legacy 路径上可选 CPU 视锥剔除。 */
final class VicGpuLegacyRenderBatch {

    private static final int FLOATS_PER_VERTEX = 7;
    private static final int VERTS_PER_QUAD = 4;
    private static final int FLOATS_PER_QUAD = FLOATS_PER_VERTEX * VERTS_PER_QUAD;

    private float[] vertexScratch;

    void renderBucket(
            List<VicGpuParticleInstance> instances,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager) {
        if (instances.isEmpty()) {
            return;
        }

        // Iris/Oculus 激活时 RenderSystem 的投影/模型视图与粒子世界坐标不一致，CPU 视锥会误剔除全部粒子。
        final List<VicGpuParticleInstance> drawList;
        if (VicGpuComputeConfig.enableLegacyCpuCull()) {
            drawList = filterVisible(instances, camera, partialTick);
            if (drawList.isEmpty()) {
                return;
            }
        } else {
            drawList = instances;
        }

        int neededFloats = drawList.size() * FLOATS_PER_QUAD;
        if (vertexScratch == null || vertexScratch.length < neededFloats) {
            vertexScratch = new float[Math.max(neededFloats, 65536)];
        }

        Quaternionf rotation = camera.rotation();
        Vector3f[] corners =
                new Vector3f[] {
                    new Vector3f(-1f, -1f, 0f),
                    new Vector3f(-1f, 1f, 0f),
                    new Vector3f(1f, 1f, 0f),
                    new Vector3f(1f, -1f, 0f)
                };
        float[] uvs = binding.cornerUvs();

        VicGpuTickExecutor.parallelForIndices(
                drawList.size(),
                index -> {
                    VicGpuParticleInstance inst = drawList.get(index);
                    double cx =
                            Mth.lerp(partialTick, inst.xo, inst.x) - camera.getPosition().x;
                    double cy =
                            Mth.lerp(partialTick, inst.yo, inst.y) - camera.getPosition().y;
                    double cz =
                            Mth.lerp(partialTick, inst.zo, inst.z) - camera.getPosition().z;
                    float half = inst.quadSize;
                    int base = index * FLOATS_PER_QUAD;
                    for (int corner = 0; corner < 4; corner++) {
                        Vector3f local = corners[corner];
                        Vector3f world = new Vector3f(local);
                        world.rotate(rotation);
                        world.mul(half);
                        world.add((float) cx, (float) cy, (float) cz);
                        int vi = base + corner * FLOATS_PER_VERTEX;
                        vertexScratch[vi] = world.x;
                        vertexScratch[vi + 1] = world.y;
                        vertexScratch[vi + 2] = world.z;
                        vertexScratch[vi + 3] = uvs[corner * 2];
                        vertexScratch[vi + 4] = uvs[corner * 2 + 1];
                        vertexScratch[vi + 5] = inst.r;
                        vertexScratch[vi + 6] = inst.g;
                    }
                });

        ParticleRenderType renderType = binding.renderType();
        VicGpuIrisRenderBridge.beginParticlePass(renderType);
        RenderSystem.setShader(GameRenderer::getParticleShader);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        renderType.begin(builder, textureManager);
        for (int i = 0; i < drawList.size(); i++) {
            VicGpuParticleInstance inst = drawList.get(i);
            int base = i * FLOATS_PER_QUAD;
            for (int corner = 0; corner < 4; corner++) {
                int vi = base + corner * FLOATS_PER_VERTEX;
                builder.vertex(
                                vertexScratch[vi],
                                vertexScratch[vi + 1],
                                vertexScratch[vi + 2])
                        .uv(vertexScratch[vi + 3], vertexScratch[vi + 4])
                        .color(inst.r, inst.g, inst.b, inst.a)
                        .uv2(inst.packedLight)
                        .endVertex();
            }
        }

        renderType.end(Tesselator.getInstance());
        VicGpuIrisRenderBridge.endParticlePass(renderType);
    }

    private static List<VicGpuParticleInstance> filterVisible(
            List<VicGpuParticleInstance> instances, Camera camera, float partialTick) {
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
        List<VicGpuParticleInstance> out = new ArrayList<>(instances.size());
        int culled = 0;
        for (VicGpuParticleInstance inst : instances) {
            float radius = inst.quadSize * 1.42f;
            if (VicGpuFrustum.isSphereVisible(
                    inst.x, inst.y, inst.z, radius, projection, modelView, partialTick, inst.xo, inst.yo, inst.zo)) {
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
