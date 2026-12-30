// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vfx.FxRenderer;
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
    private static final int MAX_REUSABLE_QUADS = 65_536;
    private static QuadParticleRenderState previous;

    private VicGpuParticleExtractBridge() {}

    public static void extract(ParticlesRenderState particlesRenderState, Camera camera, float partialTick) {
        if (particlesRenderState == null || camera == null) {
            return;
        }
        if (VicRenderFrameGuard.wasBillboardRendered() && VicRenderFrameGuard.wasRefreshRendered()) {
            return;
        }

        QuadParticleRenderState quadState = acquireState();
        int billboardCount = VicGpuParticleRenderer.extractBillboards(quadState, camera, partialTick);
        int refreshCount = VicRefreshPointRenderer.extractPoints(quadState, camera, partialTick);
        int rodCount = FxRenderer.extractRods(quadState, camera, partialTick);

        VicGpuPerformanceMonitor.recordRefreshFrame(
                refreshCount > 0
                        ? VicGpuPerformanceMonitor.RefreshPath.REFRESH_BUFFER
                        : VicGpuPerformanceMonitor.RefreshPath.NONE,
                refreshCount, 0, 0, 0);
        if (quadState.isEmpty()) {
            return;
        }

        submit(particlesRenderState, quadState, billboardCount + refreshCount + rodCount);

        if (VicGpuComputeConfig.debug() && !loggedDebugOnce) {
            loggedDebugOnce = true;
            LOGGER.info(
                    "VicColor particle extract: billboard={} refresh={} path=quad-state",
                    billboardCount,
                    refreshCount);
        }
    }

    // LevelRenderer owns a submitted state until ParticlesRenderState.reset() clears it.
    // Never clear an in-flight frame here, even when a second camera extracts in the same tick.
    static QuadParticleRenderState acquireState() {
        var state = previous;
        previous = null;
        return state != null && state.isEmpty() ? state : new QuadParticleRenderState();
    }

    static void submit(ParticlesRenderState owner, QuadParticleRenderState state, int count) {
        owner.add(state);
        previous = count <= MAX_REUSABLE_QUADS ? state : null;
    }

    static void reset() {
        previous = null;
    }

    static void onShaderPackToggled() {
        reset();
        loggedDebugOnce = false;
    }
}
