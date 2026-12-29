package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.slf4j.Logger;

/**
 * Iris / Complementary 实验性 SSBO instancing 时的 GL 状态辅助。
 *
 * <p>Legacy BufferBuilder 路径依赖 {@link ParticleRenderType#begin} 的原版状态，不在此篡改 depth/blend。
 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuIrisRenderBridge {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedHybrid;

    private VicGpuIrisRenderBridge() {}

    public static boolean useHybridInstancing() {
        return VicGpuComputeConfig.enableIrisHybrid() && VicGpuShaderPackCompat.isShaderPackInUse();
    }

    public static boolean isComplementaryPack() {
        return VicGpuShaderPackCompat.isComplementaryShaderPack();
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

    /** Legacy BufferBuilder：保持空操作，由原版粒子渲染类型管理混合/深度。 */
    public static void beginParticlePass(ParticleRenderType renderType) {}

    public static void endParticlePass(ParticleRenderType renderType) {}

    static void invalidateLog() {
        loggedHybrid = false;
    }
}
