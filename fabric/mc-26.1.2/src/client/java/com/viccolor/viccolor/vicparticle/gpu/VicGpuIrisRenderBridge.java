// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import net.minecraft.client.particle.SingleQuadParticle;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * Iris / Complementary 实验性 SSBO instancing 与半透明 FBO 注入时的 GL 状态辅助。
 *
 * <p>Legacy BufferBuilder 路径依赖 {@link SingleQuadParticle.Layer} 的原版状态，不在此篡改 depth/blend。
 */
public final class VicGpuIrisRenderBridge {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedHybrid;
    private static boolean irisInstancedFallbackThisFrame;

    private VicGpuIrisRenderBridge() {}

    public static void beginIrisInstancedFrame() {
        irisInstancedFallbackThisFrame = false;
    }

    public static void markIrisInstancedFallback() {
        irisInstancedFallbackThisFrame = true;
    }

    public static boolean shouldFallbackLegacyThisFrame() {
        return irisInstancedFallbackThisFrame;
    }

    /** LevelRenderer 粒子 invoke 前显式绑定 Iris FBO（非 ParticleEngine 路径兜底）。 */
    public static boolean bindIrisInstancedFramebuffer() {
        return VicGpuIrisFramebufferBridge.bindParticleFramebuffer();
    }

    public static boolean useHybridInstancing() {
        return VicGpuComputeConfig.enableIrisHybrid() && VicGpuShaderPackCompat.isShaderPackInUse();
    }

    public static boolean isComplementaryPack() {
        return VicGpuShaderPackCompat.isComplementaryShaderPack();
    }

    public static boolean isIrisShaderPackActive() {
        return VicGpuShaderPackCompat.isShaderPackInUse();
    }

    /** Iris 光影下 instancing 的 FBO / GL 状态作用域。 */
    public static final class DrawScope implements AutoCloseable {

        private final int previousFramebuffer;
        private final boolean irisFramebufferBound;
        private final boolean requiresFramebuffer;
        /** 是否在本作用域内重绑过 FBO（粒子 pass 内不重绑）。 */
        private final boolean reboundFramebuffer;
        private final boolean mutateGlState;

        private DrawScope(boolean inParticleEnginePass) {
            requiresFramebuffer =
                    VicGpuShaderPackCompat.isShaderPackInUse()
                            && VicGpuComputeConfig.enableIrisInstanced();
            if (!requiresFramebuffer) {
                previousFramebuffer = -1;
                irisFramebufferBound = false;
                reboundFramebuffer = false;
                mutateGlState = false;
                return;
            }
            previousFramebuffer = GL30.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            reboundFramebuffer = VicGpuIrisFramebufferBridge.bindParticleFramebuffer();
            irisFramebufferBound = reboundFramebuffer;
            mutateGlState = false;
            if (!irisFramebufferBound) {
                markIrisInstancedFallback();
            }
        }

        private static boolean loggedParticlePass;

        private static void logParticlePassOnce() {
            if (!loggedParticlePass) {
                loggedParticlePass = true;
                LOGGER.info(
                        "VicColor P1: Iris instancing via ParticleEngine + explicit translucent FBO bind");
            }
        }

        static void resetParticlePassLog() {
            loggedParticlePass = false;
        }

        public static void logLevelPassOnce() {
            logParticlePassOnce();
        }

        public static DrawScope open() {
            return new DrawScope(false);
        }

        /** @param inParticleEnginePass 是否在 {@code ParticleEngineMixin} 粒子 pass 内绘制 */
        public static DrawScope open(boolean inParticleEnginePass) {
            return new DrawScope(inParticleEnginePass);
        }

        /** 当前帧是否必须在 Iris FBO 上绘制 instancing。 */
        public boolean requiresFramebuffer() {
            return requiresFramebuffer;
        }

        /** @return 是否已成功绑定 Iris 半透明 FBO */
        public boolean irisFramebufferBound() {
            return irisFramebufferBound;
        }

        @Override
        public void close() {
            if (reboundFramebuffer && previousFramebuffer >= 0) {
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFramebuffer);
            }
            if (!mutateGlState) {
                return;
            }
            VicGpuGlCompat.enableCull();
            VicGpuGlCompat.depthMask(true);
            VicGpuGlCompat.defaultBlendFunc();
        }
    }

    static void beginParticlePassInstancing(SingleQuadParticle.Layer layer) {}

    static void endParticlePassInstancing(SingleQuadParticle.Layer layer) {}

    public static void beginInstancedPass(SingleQuadParticle.Layer layer) {
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            beginHybridInstancedPass(layer);
            if (!useHybridInstancing()) {
                VicGpuInstancedUniforms.applyIrisBlendFunc();
                VicGpuGlCompat.enableDepthTest();
                VicGpuGlCompat.depthMask(false);
            }
            return;
        }
        beginHybridInstancedPass(layer);
    }

    public static void beginHybridInstancedPass(SingleQuadParticle.Layer layer) {
        if (!useHybridInstancing()) {
            return;
        }
        if (!loggedHybrid) {
            loggedHybrid = true;
            LOGGER.info(
                    "VicColor Phase6: Iris hybrid instancing enabled (Complementary={})",
                    isComplementaryPack());
        }
        if (layer != null && layer.translucent()) {
            VicGpuGlCompat.enableBlend();
            VicGpuGlCompat.defaultBlendFunc();
            VicGpuGlCompat.depthMask(false);
        } else {
            VicGpuGlCompat.enableDepthTest();
            VicGpuGlCompat.depthMask(true);
            VicGpuGlCompat.disableBlend();
        }
    }

    public static void endInstancedPass(SingleQuadParticle.Layer layer) {
        if (VicGpuShaderPackCompat.isShaderPackInUse() && !useHybridInstancing()) {
            VicGpuGlCompat.depthMask(true);
            VicGpuGlCompat.enableDepthTest();
            if (layer != null && layer.translucent()) {
                VicGpuGlCompat.enableBlend();
            }
        }
        endHybridInstancedPass(layer);
    }

    public static void endHybridInstancedPass(SingleQuadParticle.Layer layer) {
        if (!useHybridInstancing()) {
            return;
        }
        VicGpuGlCompat.depthMask(true);
        VicGpuGlCompat.enableDepthTest();
        if (layer != null && layer.translucent()) {
            VicGpuGlCompat.enableBlend();
        }
    }

    public static void reinforceParticlePass(SingleQuadParticle.Layer layer) {
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return;
        }
        if (layer != null && layer.translucent()) {
            VicGpuInstancedUniforms.applyIrisBlendFunc();
            VicGpuGlCompat.enableDepthTest();
            VicGpuGlCompat.depthMask(false);
            VicGpuGlCompat.disableCull();
        }
    }

    public static void beginParticlePass(SingleQuadParticle.Layer layer) {}

    public static void endParticlePass(SingleQuadParticle.Layer layer) {}

    static void invalidateLog() {
        loggedHybrid = false;
        DrawScope.resetParticlePassLog();
        VicGpuIrisFramebufferBridge.invalidateLog();
    }
}
