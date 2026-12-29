package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.SimpleParticleType;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** 每类型桶：GPU SSBO 实例 + CPU VBO 实例；Phase 6 支持 GPU 剔除与间接绘制。 */
final class VicGpuInstancedDrawer {

    private final VicGpuInstancedMesh mesh = new VicGpuInstancedMesh();
    private final VicGpuInstanceBuffer instanceBuffer = new VicGpuInstanceBuffer();
    private int[] drawIndexScratch = new int[4096];

    void drawBucket(
            SimpleParticleType particleType,
            List<VicGpuParticleInstance> instances,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager) {
        if (!VicGpuInstancedShader.shouldUseInstancing() || instances.isEmpty()) {
            return;
        }

        List<VicGpuParticleInstance> cpuInstances = null;
        int gpuCount = 0;
        for (int i = 0, n = instances.size(); i < n; i++) {
            VicGpuParticleInstance inst = instances.get(i);
            if (inst.gpuSimSlot >= 0
                    && VicGpuSsboInstancedShader.isReady()
                    && VicGpuParticleSimPool.isSlotRenderable(inst.gpuSimSlot)) {
                if (!VicGpuCullPipeline.isRuntimeEnabled()) {
                    if (gpuCount >= drawIndexScratch.length) {
                        drawIndexScratch =
                                Arrays.copyOf(
                                        drawIndexScratch,
                                        Math.max(gpuCount + 1, drawIndexScratch.length * 2));
                    }
                    drawIndexScratch[gpuCount++] = inst.gpuSimSlot;
                } else {
                    gpuCount++;
                }
            } else {
                if (cpuInstances == null) {
                    cpuInstances = new ArrayList<>(instances.size());
                }
                cpuInstances.add(inst);
            }
        }

        try {
            ParticleRenderType renderType = binding.renderType();
            VicGpuIrisRenderBridge.beginHybridInstancedPass(renderType);
            VicGpuRenderState.begin(renderType, textureManager);

            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableCull();

            mesh.updateSpriteUvs(binding.cornerUvs());

            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());

            if (gpuCount > 0) {
                drawSsboInstanced(particleType, gpuCount, binding, camera, partialTick, modelView, projection);
            }

            if (cpuInstances != null && !cpuInstances.isEmpty()) {
                drawAttributeInstanced(cpuInstances, camera, partialTick, modelView, projection);
            }

            VicGpuRenderState.end(renderType);
            VicGpuIrisRenderBridge.endHybridInstancedPass(renderType);

            if (GL11.glGetError() != GL11.GL_NO_ERROR) {
                VicGpuInstancedShader.disableInstancingPath("OpenGL error after instanced draw");
            }
        } catch (RuntimeException exception) {
            VicGpuInstancedShader.disableInstancingPath(exception.getMessage());
        }
    }

    private void drawSsboInstanced(
            SimpleParticleType particleType,
            int gpuCandidateCount,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection) {
        VicGpuParticleSimPool.flushCpuBufferToGpuForDraw();

        int drawCount = gpuCandidateCount;
        boolean useGpuCull = VicGpuCullPipeline.isRuntimeEnabled();
        if (useGpuCull) {
            int activeSlots = VicGpuParticleSimPool.highWaterMark();
            int visible =
                    VicGpuCullPipeline.cullForParticleType(
                            particleType, activeSlots, projection, modelView);
            if (visible >= 0) {
                drawCount = visible;
            }
        } else {
            VicGpuParticleSimPool.uploadDrawIndices(drawIndexScratch, gpuCandidateCount);
        }

        if (drawCount <= 0) {
            return;
        }

        VicGpuParticleSsbo ssbo = VicGpuParticleSimPool.ssbo();
        ssbo.bindForDraw();

        VicGpuSsboInstancedShader.applyForDraw(camera, modelView, projection, partialTick);

        mesh.bind();
        if (VicGpuComputeConfig.enableIndirectDraw() && useGpuCull) {
            ssbo.bindIndirectDraw();
            mesh.drawIndirect();
            ssbo.unbindIndirectDraw();
        } else {
            mesh.drawInstanced(drawCount);
        }
        mesh.unbind();

        VicGpuSsboInstancedShader.clearAfterDraw();
        ssbo.unbindAll();
        VicGpuPerformanceMonitor.recordFrameRendered(drawCount);
    }

    private void drawAttributeInstanced(
            List<VicGpuParticleInstance> cpuInstances,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection) {
        instanceBuffer.upload(cpuInstances, camera, partialTick);
        mesh.linkInstanceBuffer(instanceBuffer.vboId());

        VicGpuInstancedShader.applyForDraw(camera, modelView, projection);

        mesh.bind();
        mesh.drawInstanced(cpuInstances.size());
        mesh.unbind();

        VicGpuInstancedShader.clearAfterDraw();
    }

    void destroy() {
        mesh.destroy();
        instanceBuffer.destroy();
    }
}
