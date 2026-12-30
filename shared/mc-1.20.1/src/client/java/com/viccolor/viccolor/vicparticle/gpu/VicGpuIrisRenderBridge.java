// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.particle.ParticleRenderType;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * Iris / Complementary 实验性 SSBO instancing 与半透明 FBO 注入时的 GL 状态辅助。
 *
 * <p>Legacy BufferBuilder 路径依赖 {@link ParticleRenderType#begin} 的原版状态，不在此篡改 depth/blend。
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
            // raw GL 不经过 Iris 粒子着色器 hook，须显式绑定半透明 FBO（Legacy BufferBuilder 无需此步）
            reboundFramebuffer = VicGpuIrisFramebufferBridge.bindParticleFramebuffer();
            irisFramebufferBound = reboundFramebuffer;
            mutateGlState = false;
            if (!irisFramebufferBound) {
                markIrisInstancedFallback();
            }
        }

        private static void applyIrisInstancedGlState() {
            VicGpuInstancedUniforms.applyIrisBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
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
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
        }
    }

    /** Iris 粒子 pass 内 instancing：GL 由 {@link VicGpuIrisInstancedDraw} + renderType.begin 管理。 */
    static void beginParticlePassInstancing(ParticleRenderType renderType) {}

    static void endParticlePassInstancing(ParticleRenderType renderType) {
        // 与 Legacy beginParticlePass/endParticlePass 一致：不篡改 Iris 粒子 pass 尾部 GL 状态
    }

    /** Instanced 绘制前：Iris 光影下补混合/深度（与 Refresh 路径一致）。 */
    public static void beginInstancedPass(ParticleRenderType renderType) {
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            beginHybridInstancedPass(renderType);
            if (!useHybridInstancing()) {
                VicGpuInstancedUniforms.applyIrisBlendFunc();
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(false);
            }
            return;
        }
        beginHybridInstancedPass(renderType);
    }

    /** 仅在 Iris hybrid instancing 绘制前调整 GL（Legacy 路径不调用）。 */
    public static void beginHybridInstancedPass(ParticleRenderType renderType) {
        if (!useHybridInstancing()) {
            return;
        }
        if (!loggedHybrid) {
            loggedHybrid = true;
            LOGGER.info(
                    "VicColor Phase6: Iris hybrid instancing enabled (Complementary={})",
                    isComplementaryPack());
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT
                || renderType == ParticleRenderType.TERRAIN_SHEET) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
        } else if (renderType == ParticleRenderType.PARTICLE_SHEET_OPAQUE
                || renderType == ParticleRenderType.PARTICLE_SHEET_LIT) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    public static void endInstancedPass(ParticleRenderType renderType) {
        if (VicGpuShaderPackCompat.isShaderPackInUse() && !useHybridInstancing()) {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            if (renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT) {
                RenderSystem.enableBlend();
            }
        }
        endHybridInstancedPass(renderType);
    }

    public static void endHybridInstancedPass(ParticleRenderType renderType) {
        if (!useHybridInstancing()) {
            return;
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        if (renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT) {
            RenderSystem.enableBlend();
        }
    }

    /** Legacy BufferBuilder：在 renderType.begin 之后恢复 Iris 半透明 GL 状态。 */
    public static void reinforceParticlePass(ParticleRenderType renderType) {
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT
                || renderType == ParticleRenderType.TERRAIN_SHEET) {
            VicGpuInstancedUniforms.applyIrisBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
        }
    }

    /** Legacy BufferBuilder：保持空操作，由原版粒子渲染类型管理混合/深度。 */
    public static void beginParticlePass(ParticleRenderType renderType) {}

    public static void endParticlePass(ParticleRenderType renderType) {}

    static void invalidateLog() {
        loggedHybrid = false;
        DrawScope.resetParticlePassLog();
        VicGpuIrisFramebufferBridge.invalidateLog();
    }
}
