package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.refresh.VicRefreshPointRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.slf4j.Logger;

/**
 * MC 26.1：在 {@link net.minecraft.client.particle.ParticleEngine#extract} 阶段将 VicColor 粒子写入
 * {@link ParticlesRenderState}，由原版 {@code ParticleFeatureRenderer} 统一提交。
 */
public final class VicGpuParticleExtractBridge {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedDebugOnce;

    private VicGpuParticleExtractBridge() {}

    public static void extract(ParticlesRenderState particlesRenderState, Camera camera, float partialTick) {
        if (particlesRenderState == null || camera == null) {
            return;
        }

        QuadParticleRenderState quadState = new QuadParticleRenderState();
        int billboardCount = VicGpuParticleRenderer.extractBillboards(quadState, camera, partialTick);
        int refreshCount = VicRefreshPointRenderer.extractPoints(quadState, camera, partialTick);

        if (quadState.isEmpty()) {
            VicGpuPerformanceMonitor.recordBillboardFrame(
                    VicGpuPerformanceMonitor.BillboardPath.NONE, 0);
            VicGpuPerformanceMonitor.recordRefreshFrame(
                    VicGpuPerformanceMonitor.RefreshPath.NONE, 0, 0, 0, 0);
            return;
        }

        particlesRenderState.add(quadState);

        int total = billboardCount + refreshCount;
        VicGpuPerformanceMonitor.recordBillboardFrame(
                VicGpuPerformanceMonitor.BillboardPath.LEGACY, billboardCount);
        if (refreshCount > 0) {
            VicGpuPerformanceMonitor.recordRefreshFrame(
                    VicGpuPerformanceMonitor.RefreshPath.REFRESH_BUFFER, refreshCount, 0, 0, 0);
        }

        if (VicGpuComputeConfig.debug() && !loggedDebugOnce) {
            loggedDebugOnce = true;
            LOGGER.info(
                    "VicColor particle extract: billboard={} refresh={} path=quad-state",
                    billboardCount,
                    refreshCount);
        }
    }

    static void onShaderPackToggled() {
        loggedDebugOnce = false;
    }
}
