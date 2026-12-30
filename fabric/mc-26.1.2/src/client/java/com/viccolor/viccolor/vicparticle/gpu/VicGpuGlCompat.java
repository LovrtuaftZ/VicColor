// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3fc;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/** Minecraft 26.1 raw-GL compatibility shims for VicColor GPU instancing. */
public final class VicGpuGlCompat {

    private static final float[] WHITE = {1f, 1f, 1f, 1f};

    private VicGpuGlCompat() {}

    public static double camX(Camera camera) {
        return camera.position().x;
    }

    public static double camY(Camera camera) {
        return camera.position().y;
    }

    public static double camZ(Camera camera) {
        return camera.position().z;
    }

    public static Vector3fc forward(Camera camera) {
        return camera.forwardVector();
    }

    public static void pushModelView(Matrix4fStack stack) {
        stack.pushMatrix();
    }

    public static void popModelView(Matrix4fStack stack) {
        stack.popMatrix();
    }

    public static void mulModelView(Matrix4fStack stack, Matrix4f matrix) {
        stack.mul(matrix);
    }

    public static void syncModelViewMatrix() {
        // 26.1: model-view stack is read directly by getModelViewMatrix().
    }

    public static Matrix4f copyProjectionMatrix() {
        CameraRenderState cameraState =
                Minecraft.getInstance()
                        .gameRenderer
                        .getGameRenderState()
                        .levelRenderState
                        .cameraRenderState;
        if (cameraState != null && cameraState.projectionMatrix != null) {
            return new Matrix4f(cameraState.projectionMatrix);
        }
        return new Matrix4f();
    }

    public static void activeTexture(int unit) {
        GlStateManager._activeTexture(unit);
    }

    public static void bindTexture(int glId) {
        GlStateManager._bindTexture(glId);
    }

    public static int boundTexture2d(int textureUnit) {
        int previous = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + textureUnit);
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(previous);
        return bound;
    }

    public static void bindAtlasTexture(TextureManager textureManager, Identifier atlasId, int textureUnit) {
        if (textureManager == null || atlasId == null) {
            return;
        }
        AbstractTexture texture = textureManager.getTexture(atlasId);
        bindTextureView(texture != null ? texture.getTextureView() : null, textureUnit);
    }

    public static void bindTextureView(GpuTextureView view, int textureUnit) {
        if (view == null) {
            return;
        }
        GpuTexture texture = view.texture();
        if (texture instanceof GlTexture glTexture) {
            activeTexture(GL13.GL_TEXTURE0 + textureUnit);
            bindTexture(glTexture.glId());
        }
    }

    public static void bindLightmapTexture(int textureUnit) {
        bindTextureView(Minecraft.getInstance().gameRenderer.lightmap(), textureUnit);
    }

    public static void enableDepthTest() {
        GlStateManager._enableDepthTest();
    }

    public static void disableDepthTest() {
        GlStateManager._disableDepthTest();
    }

    public static void depthMask(boolean enabled) {
        GlStateManager._depthMask(enabled);
    }

    public static void enableBlend() {
        GlStateManager._enableBlend();
    }

    public static void disableBlend() {
        GlStateManager._disableBlend();
    }

    public static void enableCull() {
        GlStateManager._enableCull();
    }

    public static void disableCull() {
        GlStateManager._disableCull();
    }

    public static void defaultBlendFunc() {
        blendFuncSeparate(
                GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE,
                GL11.GL_ZERO);
    }

    public static void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        GlStateManager.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    public static void applyIrisBlendFunc() {
        enableBlend();
        blendFuncSeparate(
                GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ZERO,
                GL11.GL_ONE);
    }

    public static float[] shaderColor() {
        return WHITE;
    }

    public static float shaderFogStart() {
        FogData fog = cameraFogData();
        return fog != null ? fog.environmentalStart : 0f;
    }

    public static float shaderFogEnd() {
        FogData fog = cameraFogData();
        return fog != null ? fog.environmentalEnd : 1f;
    }

    public static float[] shaderFogColor() {
        FogData fog = cameraFogData();
        if (fog != null && fog.color != null) {
            return new float[] {fog.color.x, fog.color.y, fog.color.z, fog.color.w};
        }
        return WHITE;
    }

    public static int shaderFogShapeIndex() {
        CameraRenderState cameraState =
                Minecraft.getInstance()
                        .gameRenderer
                        .getGameRenderState()
                        .levelRenderState
                        .cameraRenderState;
        if (cameraState == null || cameraState.fogType == null) {
            return 0;
        }
        return cameraState.fogType.ordinal();
    }

    public static void restoreParticlePipelineShader() {
        // 26.1 render pipeline owns shader state; raw GL draw only unbinds its program.
    }

    public static void turnOnLightLayer() {
        bindLightmapTexture(2);
    }

    public static void turnOffLightLayer() {
        // Light layer stays bound for subsequent world draws.
    }

    private static FogData cameraFogData() {
        CameraRenderState cameraState =
                Minecraft.getInstance()
                        .gameRenderer
                        .getGameRenderState()
                        .levelRenderState
                        .cameraRenderState;
        return cameraState != null ? cameraState.fogData : null;
    }
}
