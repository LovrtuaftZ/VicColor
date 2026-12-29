package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.slf4j.Logger;

/** 驱动 VicColor 实例化粒子 raw GL 着色器（兼容 Iris/Oculus）。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuInstancedShader {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final VicGpuRawShaderProgram PROGRAM = new VicGpuRawShaderProgram();
    private static final float[] MATRIX4_BUFFER = new float[16];
    private static final float[] MATRIX3_BUFFER = new float[9];

    private static boolean loadAttempted;
    /** 实例化 draw 失败或不可信时强制走 BufferBuilder。 */
    private static boolean forceLegacyPath;

    private VicGpuInstancedShader() {}

    public static boolean isReady() {
        ensureLoaded();
        return PROGRAM.isValid() && !forceLegacyPath;
    }

    /** 是否应走 GL Instancing（默认光影下 Legacy；可选 Iris hybrid）。 */
    public static boolean shouldUseInstancing() {
        if (!isReady()) {
            return false;
        }
        if (VicGpuIrisRenderBridge.useHybridInstancing()) {
            return true;
        }
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            return false;
        }
        return true;
    }

    static String fallbackReason() {
        if (forceLegacyPath) {
            return "instancing disabled after error";
        }
        if (!PROGRAM.isValid()) {
            return "instanced shader not loaded";
        }
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            return "Iris/Oculus shader pack active";
        }
        return "unknown";
    }

    public static void disableInstancingPath(String reason) {
        if (!forceLegacyPath) {
            forceLegacyPath = true;
            LOGGER.warn("VicColor instancing disabled, falling back to BufferBuilder: {}", reason);
        }
    }

    public static void reload(net.minecraft.server.packs.resources.ResourceProvider provider) {
        loadAttempted = true;
        forceLegacyPath = false;
        PROGRAM.load(provider);
        if (PROGRAM.isValid()) {
            VicGpuRenderBatch.onShaderReady();
        }
    }

    public static void clear() {
        PROGRAM.destroy();
        loadAttempted = false;
        forceLegacyPath = false;
    }

    static void ensureLoaded() {
        if (loadAttempted) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getResourceManager() != null) {
            reload(mc.getResourceManager());
        }
    }

    public static void applyForDraw(Camera camera, Matrix4f modelView, Matrix4f projection) {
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
        if (PROGRAM.colorModLoc() >= 0) {
            float[] color = RenderSystem.getShaderColor();
            GL20.glUniform4f(PROGRAM.colorModLoc(), color[0], color[1], color[2], color[3]);
        }
        if (PROGRAM.fogStartLoc() >= 0) {
            GL20.glUniform1f(PROGRAM.fogStartLoc(), RenderSystem.getShaderFogStart());
        }
        if (PROGRAM.fogEndLoc() >= 0) {
            GL20.glUniform1f(PROGRAM.fogEndLoc(), RenderSystem.getShaderFogEnd());
        }
        if (PROGRAM.fogColorLoc() >= 0) {
            float[] fog = RenderSystem.getShaderFogColor();
            GL20.glUniform4f(PROGRAM.fogColorLoc(), fog[0], fog[1], fog[2], fog[3]);
        }
        if (PROGRAM.fogShapeLoc() >= 0) {
            GL20.glUniform1i(PROGRAM.fogShapeLoc(), RenderSystem.getShaderFogShape().getIndex());
        }
    }

    public static void clearAfterDraw() {
        PROGRAM.unbind();
        RenderSystem.setShader(GameRenderer::getParticleShader);
    }
}
