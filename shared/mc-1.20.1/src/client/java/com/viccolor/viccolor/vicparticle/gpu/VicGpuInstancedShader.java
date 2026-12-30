// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.slf4j.Logger;

/** 驱动 VicColor 实例化粒子 raw GL 着色器（兼容 Iris/Oculus）。 */
public final class VicGpuInstancedShader {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final VicGpuRawShaderProgram PROGRAM = new VicGpuRawShaderProgram();
    private static final float[] MATRIX4_BUFFER = new float[16];
    private static final float[] MATRIX3_BUFFER = new float[9];

    private static boolean loadAttempted;
    /** Billboard 实例化 draw 失败或不可信时强制走 BufferBuilder。 */
    private static boolean forceLegacyPath;
    /** Refresh 实例化 draw 失败时回退 BufferBuilder（不影响 Billboard）。 */
    private static boolean forceRefreshLegacyPath;
    private static boolean loggedIrisRefreshLegacy;
    private static boolean loggedIrisBillboardLegacy;
    private static boolean loggedIrisRawGlDeferred;

    private VicGpuInstancedShader() {}

    /**
     * Iris/Complementary 下是否启用 raw GL instancing 绘制。
     *
     * <p>P1 结论：raw GL 写入 FBO 后 Complementary 合成仍不可视（draw 成功但无 Legacy 粒子着色器 hook）。
     * {@code enable_iris_instanced=true} 时改走 Legacy BufferBuilder，视觉与 {@code false} 一致。
     */
    public static boolean isIrisRawGlDrawEnabled() {
        return irisInstancingEnabled();
    }

    private static boolean irisInstancingEnabled() {
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return true;
        }
        logIrisRawGlDeferredOnce();
        return false;
    }

    private static void logIrisRawGlDeferredOnce() {
        if (loggedIrisRawGlDeferred || !VicGpuComputeConfig.enableIrisInstanced()) {
            return;
        }
        loggedIrisRawGlDeferred = true;
        LOGGER.info(
                "VicColor P1: Iris/Complementary 下 raw GL instancing 暂禁用；"
                        + "enable_iris_instanced=true 时使用 Legacy BufferBuilder（Iris 粒子着色器）");
    }

    /** 无 Iris 且配置开启时 VS 列向量展开。Iris instancing 使用 BillboardMat + 完整 ModelView。 */
    public static boolean useViewSpaceBillboard() {
        return VicGpuComputeConfig.enableViewSpaceBillboard()
                && !VicGpuShaderPackCompat.isShaderPackInUse();
    }

    public static boolean isReady() {
        ensureLoaded();
        return PROGRAM.isValid() && !forceLegacyPath && VicGpuDivisor.current() != VicGpuDivisor.UNAVAILABLE;
    }

    /** Refresh 着色器是否可用（Sodium 下仍可使用，与 Billboard 门控解耦）。 */
    public static boolean isRefreshShaderReady() {
        ensureLoaded();
        return PROGRAM.isValid() && !forceRefreshLegacyPath && VicGpuDivisor.current() != VicGpuDivisor.UNAVAILABLE;
    }

    public static boolean shouldUseRefreshInstancing() {
        if (!VicGpuComputeConfig.enableRefreshInstanced()) {
            return false;
        }
        if (!irisInstancingEnabled()) {
            logIrisRefreshLegacyOnce();
            return false;
        }
        return isRefreshShaderReady();
    }

    /**
     * Billboard 是否走 GL Instancing。Iris 下需 {@link VicGpuIrisRenderBridge.DrawScope} 绑定 FBO；
     * 无 Iris 时 attribute-instanced（Sodium 下 Legacy 不可见）。
     */
    public static boolean shouldUseInstancing() {
        if (!irisInstancingEnabled()) {
            logIrisBillboardLegacyOnce();
            return false;
        }
        return isReady();
    }

    private static void logIrisRefreshLegacyOnce() {
        if (VicGpuShaderPackCompat.isShaderPackInUse()
                && !loggedIrisRefreshLegacy
                && !VicGpuComputeConfig.enableIrisInstanced()) {
            loggedIrisRefreshLegacy = true;
            LOGGER.info(
                    "VicColor: Iris shader pack active — Refresh instancing disabled (enable_iris_instanced=false)");
        }
    }

    private static void logIrisBillboardLegacyOnce() {
        if (VicGpuShaderPackCompat.isShaderPackInUse()
                && !loggedIrisBillboardLegacy
                && !VicGpuComputeConfig.enableIrisInstanced()) {
            loggedIrisBillboardLegacy = true;
            LOGGER.info(
                    "VicColor: Iris shader pack active — Billboard instancing disabled (enable_iris_instanced=false)");
        }
    }

    static String fallbackReason() {
        if (forceLegacyPath) {
            return "instancing disabled after error";
        }
        if (!PROGRAM.isValid()) {
            return "instanced shader not loaded";
        }
        if (VicGpuDivisor.current() == VicGpuDivisor.UNAVAILABLE) return "no per-instance attributes";
        return "unknown";
    }

    public static void disableInstancingPath(String reason) {
        if (!forceLegacyPath) {
            forceLegacyPath = true;
            LOGGER.warn("VicColor instancing disabled, falling back to BufferBuilder: {}", reason);
        }
    }

    public static void disableRefreshInstancingPath(String reason) {
        if (!forceRefreshLegacyPath) {
            forceRefreshLegacyPath = true;
            LOGGER.warn(
                    "VicColor refresh instancing disabled, falling back to BufferBuilder: {}",
                    reason);
        }
    }

    static void onShaderPackToggled() {
        loggedIrisBillboardLegacy = false;
        loggedIrisRefreshLegacy = false;
        loggedIrisRawGlDeferred = false;
    }

    public static void reload(net.minecraft.server.packs.resources.ResourceProvider provider) {
        loadAttempted = true;
        forceLegacyPath = false;
        forceRefreshLegacyPath = false;
        loggedIrisBillboardLegacy = false;
        loggedIrisRefreshLegacy = false;
        loggedIrisRawGlDeferred = false;
        PROGRAM.load(provider);
        if (PROGRAM.isValid()) {
            VicGpuRenderBatch.onShaderReady();
        }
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
        applyForDraw(camera, modelView, projection, 0);
    }

    public static void applyForDraw(
            Camera camera, Matrix4f modelView, Matrix4f projection, int renderPass) {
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
        if (PROGRAM.viewSpaceBillboardLoc() >= 0) {
            GL20.glUniform1i(PROGRAM.viewSpaceBillboardLoc(), useViewSpaceBillboard() ? 1 : 0);
        }
        if (PROGRAM.renderPassLoc() >= 0) {
            GL20.glUniform1i(PROGRAM.renderPassLoc(), renderPass);
        }
        if (!useViewSpaceBillboard() && PROGRAM.billboardLoc() >= 0) {
            Matrix3f billboard = new Matrix3f().rotation(camera.rotation());
            billboard.get(MATRIX3_BUFFER);
            GL20.glUniformMatrix3fv(PROGRAM.billboardLoc(), false, MATRIX3_BUFFER);
        }
        VicGpuInstancedUniforms.applyColorFogAndIris(PROGRAM);
        if (PROGRAM.fogShapeLoc() >= 0) {
            GL20.glUniform1i(PROGRAM.fogShapeLoc(), RenderSystem.getShaderFogShape().getIndex());
        }
    }

    public static void clearAfterDraw() {
        PROGRAM.unbind();
        RenderSystem.setShader(GameRenderer::getParticleShader);
    }
}
