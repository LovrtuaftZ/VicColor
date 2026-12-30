// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureManager;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Refresh 点云 GPU instanced 绘制（与 Billboard attribute 路径共用 mesh/shader）。 */
public final class VicRefreshInstancedDrawer {

    private final VicGpuInstancedMesh mesh = new VicGpuInstancedMesh();
    private final VicRefreshInstanceBuffer instanceBuffer = new VicRefreshInstanceBuffer();

    public boolean drawBucket(
            VicGpuParticleSpriteBinding binding,
            float[] packedScratch,
            int pointCount,
            float baseQuadSize,
            Camera camera,
            Matrix4f modelView,
            Matrix4f projection,
            TextureManager textureManager,
            boolean inParticleEnginePass) {
        if (pointCount <= 0) {
            return false;
        }

        ParticleRenderType renderType = binding.renderType();
        boolean irisInstancedPass = VicGpuIrisInstancedDraw.useIrisInstancedPass(inParticleEnginePass);
        boolean irisParticlePass = VicGpuIrisInstancedDraw.useParticlePassPath(inParticleEnginePass);
        try (VicGpuIrisRenderBridge.DrawScope irisScope =
                VicGpuIrisRenderBridge.DrawScope.open(inParticleEnginePass)) {
            if (irisScope.requiresFramebuffer() && !irisScope.irisFramebufferBound()) {
                return false;
            }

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

            instanceBuffer.uploadFromPacked(packedScratch, pointCount, baseQuadSize);
            mesh.updateSpriteUvs(binding.cornerUvs());
            mesh.linkInstanceBuffer(instanceBuffer.vboId());

            int renderPass = irisInstancedPass ? VicGpuIrisInstancedDraw.PASS_ALL : 0;
            VicGpuInstancedShader.applyForDraw(camera, modelView, projection, renderPass);
            mesh.bind();
            mesh.drawInstanced(pointCount);
            mesh.unbind();
            VicGpuInstancedShader.clearAfterDraw();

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
                VicGpuInstancedShader.disableRefreshInstancingPath("OpenGL error after refresh instanced draw");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            VicGpuInstancedShader.disableRefreshInstancingPath(exception.getMessage());
            return false;
        }
    }

    public boolean drawBucketFromWorldPack(
            VicGpuParticleSpriteBinding binding,
            float[] packedWorld,
            int pointCount,
            float baseQuadSize,
            double camX,
            double camY,
            double camZ,
            Camera camera,
            Matrix4f modelView,
            Matrix4f projection,
            TextureManager textureManager,
            boolean inParticleEnginePass) {
        if (pointCount <= 0) {
            return false;
        }

        ParticleRenderType renderType = binding.renderType();
        boolean irisInstancedPass = VicGpuIrisInstancedDraw.useIrisInstancedPass(inParticleEnginePass);
        boolean irisParticlePass = VicGpuIrisInstancedDraw.useParticlePassPath(inParticleEnginePass);
        try (VicGpuIrisRenderBridge.DrawScope irisScope =
                VicGpuIrisRenderBridge.DrawScope.open(inParticleEnginePass)) {
            if (irisScope.requiresFramebuffer() && !irisScope.irisFramebufferBound()) {
                return false;
            }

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

            instanceBuffer.uploadFromPackedWorld(
                    packedWorld, pointCount, camX, camY, camZ, baseQuadSize);
            mesh.updateSpriteUvs(binding.cornerUvs());
            mesh.linkInstanceBuffer(instanceBuffer.vboId());

            int renderPass = irisInstancedPass ? VicGpuIrisInstancedDraw.PASS_ALL : 0;
            VicGpuInstancedShader.applyForDraw(camera, modelView, projection, renderPass);
            mesh.bind();
            mesh.drawInstanced(pointCount);
            mesh.unbind();
            VicGpuInstancedShader.clearAfterDraw();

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
                VicGpuInstancedShader.disableRefreshInstancingPath(
                        "OpenGL error after refresh instanced draw (worker pack)");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            VicGpuInstancedShader.disableRefreshInstancingPath(exception.getMessage());
            return false;
        }
    }

    public boolean drawBucketFromGpuOutput(
            VicGpuParticleSpriteBinding binding,
            int pointCount,
            Camera camera,
            Matrix4f modelView,
            Matrix4f projection,
            TextureManager textureManager,
            boolean inParticleEnginePass) {
        if (pointCount <= 0) {
            return false;
        }
        int ssboId = VicRefreshGpuTransformPipeline.outputSsboId();
        if (ssboId < 0) {
            return false;
        }

        ParticleRenderType renderType = binding.renderType();
        boolean irisInstancedPass = VicGpuIrisInstancedDraw.useIrisInstancedPass(inParticleEnginePass);
        boolean irisParticlePass = VicGpuIrisInstancedDraw.useParticlePassPath(inParticleEnginePass);
        try (VicGpuIrisRenderBridge.DrawScope irisScope =
                VicGpuIrisRenderBridge.DrawScope.open(inParticleEnginePass)) {
            if (irisScope.requiresFramebuffer() && !irisScope.irisFramebufferBound()) {
                return false;
            }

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

            if (!instanceBuffer.copyFromSsbo(ssboId, pointCount)) {
                return false;
            }
            mesh.updateSpriteUvs(binding.cornerUvs());
            mesh.linkInstanceBuffer(instanceBuffer.vboId());

            int renderPass = irisInstancedPass ? VicGpuIrisInstancedDraw.PASS_ALL : 0;
            VicGpuInstancedShader.applyForDraw(camera, modelView, projection, renderPass);
            mesh.bind();
            mesh.drawInstanced(pointCount);
            mesh.unbind();
            VicGpuInstancedShader.clearAfterDraw();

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
                VicGpuInstancedShader.disableRefreshInstancingPath(
                        "OpenGL error after refresh GPU instanced draw");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            VicGpuInstancedShader.disableRefreshInstancingPath(exception.getMessage());
            return false;
        }
    }

    public long lastUploadNanos() {
        return instanceBuffer.lastUploadNanos();
    }

    void resetInstanceBuffer() {
        instanceBuffer.resetGpuBuffer();
    }

    void shrinkInstanceBuffers() {
        instanceBuffer.shrinkToInitial();
    }

    void shrinkToFit(int requiredInstances) {
        instanceBuffer.shrinkToFit(requiredInstances);
    }

    long estimatedVramBytes() {
        return instanceBuffer.estimatedVramBytes();
    }

    boolean hasPeakInstanceCapacity() {
        return instanceBuffer.hasPeakCapacity();
    }

    void destroy() {
        mesh.destroy();
        instanceBuffer.destroy();
    }
}
