// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL43;

/** SSBO 实例化绘制着色器（430）。 */
public final class VicGpuSsboInstancedShader {

    private static final VicGpuRawSsboShaderProgram PROGRAM = new VicGpuRawSsboShaderProgram();
    private static final float[] MATRIX4_BUFFER = new float[16];
    private static final float[] MATRIX3_BUFFER = new float[9];

    private VicGpuSsboInstancedShader() {}

    public static boolean isReady() {
        return VicGpuComputePipeline.isRuntimeEnabled() && PROGRAM.isValid();
    }

    static void reload(net.minecraft.server.packs.resources.ResourceProvider provider) {
        if (VicGpuComputeConfig.enableCompute()) {
            PROGRAM.load(provider);
        } else {
            PROGRAM.destroy();
        }
    }

    static void unload() {
        PROGRAM.destroy();
    }

    public static void applyForDraw(
            Camera camera, Matrix4f modelView, Matrix4f projection, float partialTick) {
        applyForDraw(camera, modelView, projection, partialTick, 0);
    }

    public static void applyForDraw(
            Camera camera,
            Matrix4f modelView,
            Matrix4f projection,
            float partialTick,
            int renderPass) {
        if (!PROGRAM.isValid()) {
            return;
        }
        PROGRAM.bind();

        if (PROGRAM.sampler0Loc() >= 0) {
            GL20.glUniform1i(PROGRAM.sampler0Loc(), 0);
            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(RenderSystem.getShaderTexture(0));
        }
        if (PROGRAM.sampler2Loc() >= 0) {
            GL20.glUniform1i(PROGRAM.sampler2Loc(), 2);
            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE2);
            RenderSystem.bindTexture(RenderSystem.getShaderTexture(2));
            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
        }

        if (PROGRAM.modelViewLoc() >= 0) {
            modelView.get(MATRIX4_BUFFER);
            GL20.glUniformMatrix4fv(PROGRAM.modelViewLoc(), false, MATRIX4_BUFFER);
        }
        if (PROGRAM.projLoc() >= 0) {
            projection.get(MATRIX4_BUFFER);
            GL20.glUniformMatrix4fv(PROGRAM.projLoc(), false, MATRIX4_BUFFER);
        }
        if (PROGRAM.billboardLoc() >= 0) {
            Matrix3f billboard = new Matrix3f().rotation(camera.rotation());
            billboard.get(MATRIX3_BUFFER);
            GL20.glUniformMatrix3fv(PROGRAM.billboardLoc(), false, MATRIX3_BUFFER);
        }
        VicGpuInstancedUniforms.applyColorFogAndIris(PROGRAM);
        if (PROGRAM.fogShapeLoc() >= 0) {
            GL20.glUniform1i(PROGRAM.fogShapeLoc(), RenderSystem.getShaderFogShape().getIndex());
        }
        if (PROGRAM.cameraPosLoc() >= 0) {
            var pos = camera.getPosition();
            GL20.glUniform3f(PROGRAM.cameraPosLoc(), (float) pos.x, (float) pos.y, (float) pos.z);
        }
        if (PROGRAM.partialTickLoc() >= 0) {
            GL20.glUniform1f(PROGRAM.partialTickLoc(), partialTick);
        }
        if (PROGRAM.renderPassLoc() >= 0) {
            GL20.glUniform1i(PROGRAM.renderPassLoc(), renderPass);
        }
    }

    public static void clearAfterDraw() {
        PROGRAM.unbind();
        VicGpuParticleSimPool.ssbo().unbindAll();
        RenderSystem.setShader(GameRenderer::getParticleShader);
    }
}
