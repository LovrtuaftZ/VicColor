// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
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
    private float[] cullWorldX;
    private float[] cullWorldY;
    private float[] cullWorldZ;
    private float[] cullRadii;

    boolean drawBucket(
            SimpleParticleType particleType,
            List<VicGpuParticleInstance> instances,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager,
            PoseStack poseStack,
            boolean applyParticleModelViewRequested,
            boolean inParticleEnginePass) {
        VicParticleRenderPack.BillboardBucket workerBucket = null;
        if (VicGpuComputeConfig.enableWorkerRenderPack()) {
            workerBucket = VicParticleRenderPack.billboardBucket(particleType);
        }
        boolean hasWorkerPack = workerBucket != null && workerBucket.count() > 0;
        if (!VicGpuInstancedShader.shouldUseInstancing()) {
            return false;
        }
        if (instances.isEmpty() && !hasWorkerPack) {
            return false;
        }

        boolean applyParticleModelView = applyParticleModelViewRequested;

        List<VicGpuParticleInstance> cpuInstances = null;
        int gpuCount = 0;
        for (int i = 0, n = instances.size(); i < n; i++) {
            VicGpuParticleInstance inst = instances.get(i);
            if (inst.gpuSimSlot >= 0
                    && VicGpuSsboInstancedShader.isReady()
                    && VicGpuParticleSimPool.isSlotRenderable(inst.gpuSimSlot)) {
                if (gpuCount >= drawIndexScratch.length) {
                    drawIndexScratch =
                            Arrays.copyOf(
                                    drawIndexScratch,
                                    Math.max(gpuCount + 1, drawIndexScratch.length * 2));
                }
                drawIndexScratch[gpuCount++] = inst.gpuSimSlot;
            } else {
                if (cpuInstances == null) {
                    cpuInstances = new ArrayList<>(instances.size());
                }
                cpuInstances.add(inst);
            }
        }

        try (VicGpuIrisRenderBridge.DrawScope irisScope =
                VicGpuIrisRenderBridge.DrawScope.open(inParticleEnginePass)) {
            if (irisScope.requiresFramebuffer() && !irisScope.irisFramebufferBound()) {
                return false;
            }

            ParticleRenderType renderType = binding.renderType();
            boolean irisInstancedPass = VicGpuIrisInstancedDraw.useIrisInstancedPass(inParticleEnginePass);
            boolean irisParticlePass =
                    VicGpuIrisInstancedDraw.useParticlePassPath(inParticleEnginePass);
            if (irisParticlePass) {
                VicGpuIrisInstancedDraw.beginParticlePass(renderType, textureManager);
            } else if (irisInstancedPass) {
                VicGpuIrisInstancedDraw.beginIrisInstancedPass(renderType, textureManager);
            } else if (inParticleEnginePass) {
                VicGpuIrisRenderBridge.beginParticlePassInstancing(renderType);
                VicGpuRenderState.begin(renderType, textureManager);
            } else {
                VicGpuIrisRenderBridge.beginInstancedPass(renderType);
                VicGpuRenderState.begin(renderType, textureManager);
            }

            mesh.updateSpriteUvs(binding.cornerUvs());

            var modelViewStack = RenderSystem.getModelViewStack();
            if (applyParticleModelView) {
                modelViewStack.pushPose();
                modelViewStack.mulPoseMatrix(poseStack.last().pose());
                RenderSystem.applyModelViewMatrix();
            }

            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());

            try {
                int renderPass = irisInstancedPass ? VicGpuIrisInstancedDraw.PASS_ALL : 0;
                int drawn =
                        drawInstancedBuckets(
                                particleType,
                                gpuCount,
                                cpuInstances,
                                binding,
                                camera,
                                partialTick,
                                modelView,
                                projection,
                                renderPass);
                if (drawn <= 0) {
                    return false;
                }
            } finally {
                if (applyParticleModelView) {
                    modelViewStack.popPose();
                    RenderSystem.applyModelViewMatrix();
                }
            }

            if (irisParticlePass) {
                VicGpuIrisInstancedDraw.endParticlePass(renderType);
            } else if (irisInstancedPass) {
                VicGpuIrisInstancedDraw.endIrisInstancedPass(renderType);
            } else {
                VicGpuRenderState.end(renderType);
                if (inParticleEnginePass) {
                    VicGpuIrisRenderBridge.endParticlePassInstancing(renderType);
                } else {
                    VicGpuIrisRenderBridge.endInstancedPass(renderType);
                }
            }

            if (GL11.glGetError() != GL11.GL_NO_ERROR) {
                VicGpuInstancedShader.disableInstancingPath("OpenGL error after instanced draw");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            VicGpuInstancedShader.disableInstancingPath(exception.getMessage());
            return false;
        }
    }

    private int drawInstancedBuckets(
            SimpleParticleType particleType,
            int gpuCount,
            List<VicGpuParticleInstance> cpuInstances,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        int drawn = 0;
        if (gpuCount > 0) {
            drawn += drawSsboInstanced(
                    particleType,
                    gpuCount,
                    binding,
                    camera,
                    partialTick,
                    modelView,
                    projection,
                    renderPass);
        }

        if (cpuInstances != null && !cpuInstances.isEmpty()) {
            drawn +=
                    drawAttributeInstanced(
                            particleType,
                            cpuInstances,
                            binding.renderType(),
                            camera,
                            partialTick,
                            modelView,
                            projection,
                            renderPass);
        } else if (VicGpuComputeConfig.enableWorkerRenderPack()) {
            drawn +=
                    drawAttributeInstancedFromPack(
                            particleType,
                            binding.renderType(),
                            camera,
                            partialTick,
                            modelView,
                            projection,
                            renderPass);
        }
        return drawn;
    }

    private int drawSsboInstanced(
            SimpleParticleType particleType,
            int gpuCandidateCount,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        VicGpuParticleSimPool.flushCpuBufferToGpuForDraw();

        // GPU cull 仅 perf 统计；SSBO sim 始终按 live slot 列表 direct draw（全槽位 cull/indirect 会误杀）
        if (VicGpuCullPipeline.shouldRunCull() && gpuCandidateCount > 0) {
            VicGpuCullPipeline.cullForParticleType(
                    particleType,
                    VicGpuParticleSimPool.highWaterMark(),
                    gpuCandidateCount,
                    camera,
                    projection,
                    modelView);
        }

        VicGpuParticleSsbo ssbo = VicGpuParticleSimPool.ssbo();
        VicGpuGlDebugLabels.pushGroup("VicColor sim draw SSBO");
        try {
            ssbo.bindForDraw();

            VicGpuSsboInstancedShader.applyForDraw(camera, modelView, projection, partialTick, renderPass);

            mesh.bind();
            VicGpuParticleSimPool.uploadDrawIndices(drawIndexScratch, gpuCandidateCount);
            if (gpuCandidateCount <= 0) {
                mesh.unbind();
                VicGpuSsboInstancedShader.clearAfterDraw();
                ssbo.unbindAll();
                return 0;
            }
            mesh.drawInstanced(gpuCandidateCount);
            mesh.unbind();

            VicGpuSsboInstancedShader.clearAfterDraw();
            ssbo.unbindAll();
            return gpuCandidateCount;
        } finally {
            VicGpuGlDebugLabels.popGroup();
        }
    }

    private int drawAttributeInstanced(
            SimpleParticleType particleType,
            List<VicGpuParticleInstance> cpuInstances,
            ParticleRenderType renderType,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        List<VicGpuParticleInstance> drawInstances = cpuInstances;
        boolean translucent = VicGpuDrawOrder.needsTranslucentSort(renderType);
        if (translucent && VicGpuAttributeCullPipeline.shouldRunCull()) {
            ensureCullScratch(cpuInstances.size());
            VicGpuAttributeCullPipeline.extractWorldFromInstances(
                    cpuInstances,
                    camera,
                    partialTick,
                    cullWorldX,
                    cullWorldY,
                    cullWorldZ,
                    cullRadii);
            if (!VicGpuAttributeCullPipeline.shouldBypassFrustumCull(
                    cpuInstances.size(), camera, cullWorldX, cullWorldY, cullWorldZ)) {
                drawInstances =
                        VicGpuFrustum.filterVisibleOrdered(
                                cpuInstances, camera, partialTick, projection, modelView);
            }
            VicGpuDrawOrder.sortBackToFront(drawInstances, camera, partialTick);
        } else if (translucent) {
            VicGpuDrawOrder.sortBackToFront(drawInstances, camera, partialTick);
        }
        int count = instanceBuffer.fillStagingFromInstances(drawInstances, camera, partialTick);
        return drawAttributeWithOptionalCull(
                count,
                drawInstances,
                renderType,
                camera,
                partialTick,
                modelView,
                projection,
                renderPass);
    }

    private int drawAttributeInstancedFromPack(
            SimpleParticleType particleType,
            ParticleRenderType renderType,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        VicParticleRenderPack.BillboardBucket bucket =
                VicParticleRenderPack.billboardBucket(particleType);
        if (bucket == null || bucket.count() <= 0) {
            return 0;
        }
        float[] world = bucket.instanceWorld();
        int[] lights = bucket.packedLights();
        int count = bucket.count();
        boolean translucent = VicGpuDrawOrder.needsTranslucentSort(renderType);
        if (translucent) {
            if (VicGpuAttributeCullPipeline.shouldRunCull()
                    && !VicGpuAttributeCullPipeline.shouldBypassFrustumCull(count, camera)) {
                count =
                        VicGpuFrustum.filterVisibleWorkerPackOrdered(
                                world, lights, count, camera, projection, modelView);
            }
            if (count > 0) {
                VicGpuDrawOrder.sortBillboardPackBackToFront(world, lights, count, camera);
            }
        }
        if (count <= 0) {
            return 0;
        }
        instanceBuffer.fillStagingFromWorkerPack(world, lights, count, camera, partialTick);
        return drawAttributeWithOptionalCullFromPack(
                count, world, renderType, camera, partialTick, modelView, projection, renderPass);
    }

    private int drawAttributeWithOptionalCull(
            int count,
            List<VicGpuParticleInstance> cpuInstances,
            ParticleRenderType renderType,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        ensureCullScratch(count);
        VicGpuAttributeCullPipeline.extractWorldFromInstances(
                cpuInstances, camera, partialTick, cullWorldX, cullWorldY, cullWorldZ, cullRadii);
        return drawAttributeWithOptionalCullInternal(
                count, renderType, camera, partialTick, modelView, projection, renderPass);
    }

    private int drawAttributeWithOptionalCullFromPack(
            int count,
            float[] worldInstances,
            ParticleRenderType renderType,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        ensureCullScratch(count);
        VicGpuAttributeCullPipeline.extractWorldFromWorkerPack(
                worldInstances, count, camera, cullWorldX, cullWorldY, cullWorldZ, cullRadii);
        return drawAttributeWithOptionalCullInternal(
                count, renderType, camera, partialTick, modelView, projection, renderPass);
    }

    private int drawAttributeWithOptionalCullInternal(
            int count,
            ParticleRenderType renderType,
            Camera camera,
            float partialTick,
            Matrix4f modelView,
            Matrix4f projection,
            int renderPass) {
        int cullResult = -1;
        boolean stagingUploaded = false;
        boolean vboDirectCull = VicGpuComputeConfig.enableAttributeCullSsboInput();
        if (VicGpuAttributeCullPipeline.shouldRunCull()
                && !VicGpuDrawOrder.needsTranslucentSort(renderType)
                && !VicGpuAttributeCullPipeline.shouldBypassFrustumCull(
                        count, camera, cullWorldX, cullWorldY, cullWorldZ)) {
            if (VicGpuComputeConfig.enableIndirectDraw()) {
                instanceBuffer.ensureGpuCapacityForInstances(count);
            }
            instanceBuffer.uploadStaging(count);
            stagingUploaded = true;
            java.nio.ByteBuffer staging = null;
            try {
                if (vboDirectCull) {
                    VicGpuAttributeCullPipeline.uploadSourceFromInstanceVbo(
                            instanceBuffer.vboId(), count);
                } else {
                    staging = instanceBuffer.stagingBufferSnapshot(count);
                }
                cullResult =
                        VicGpuAttributeCullPipeline.cullAndCompactInstances(
                                staging,
                                cullWorldX,
                                cullWorldY,
                                cullWorldZ,
                                cullRadii,
                                count,
                                instanceBuffer.vboId(),
                                projection,
                                modelView);
            } finally {
                VicGpuDirectBufferPool.release(staging);
            }
        }
        if (cullResult == -1 && !stagingUploaded) {
            instanceBuffer.uploadStaging(count);
        }

        instanceBuffer.vboId();
        mesh.linkInstanceBuffer(instanceBuffer.vboId());
        VicGpuInstancedShader.applyForDraw(camera, modelView, projection, renderPass);

        mesh.bind();
        if (cullResult == -2) {
            VicGpuAttributeCullPipeline.bindIndirectDraw();
            mesh.drawIndirect();
            VicGpuAttributeCullPipeline.unbindIndirectDraw();
            mesh.unbind();
            VicGpuInstancedShader.clearAfterDraw();
            return count;
        }
        int drawCount = cullResult >= 0 ? cullResult : count;
        if (drawCount <= 0) {
            mesh.unbind();
            VicGpuInstancedShader.clearAfterDraw();
            return 0;
        }
        mesh.drawInstanced(drawCount);
        mesh.unbind();
        VicGpuInstancedShader.clearAfterDraw();
        return drawCount;
    }

    private void ensureCullScratch(int count) {
        if (cullWorldX == null || cullWorldX.length < count) {
            cullWorldX = new float[count];
            cullWorldY = new float[count];
            cullWorldZ = new float[count];
            cullRadii = new float[count];
        }
    }

    boolean hasPeakInstanceCapacity() {
        return instanceBuffer.hasPeakCapacity();
    }

    long estimatedVramBytes() {
        return instanceBuffer.estimatedVramBytes();
    }

    void shrinkToFit(int requiredInstances) {
        instanceBuffer.shrinkToFit(requiredInstances);
    }

    void shrinkInstanceBuffers() {
        instanceBuffer.shrinkToInitial();
    }

    void destroy() {
        mesh.destroy();
        instanceBuffer.destroy();
    }
}
