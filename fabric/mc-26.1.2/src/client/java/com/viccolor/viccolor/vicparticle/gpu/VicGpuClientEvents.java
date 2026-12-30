// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.refresh.VicRefreshPointRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;

/**
 * GPU 粒子绘制：Refresh 点云 + Billboard 公式粒子双通道。
 *
 * <p>MC 26.1 主路径 {@link com.viccolor.viccolor.mixin.ParticleEngineMixin}（extract → submit）。
 */
public final class VicGpuClientEvents {

    private VicGpuClientEvents() {}

    public static void register() {
        LevelRenderEvents.START_MAIN.register(
                context -> {
                    VicRenderFrameGuard.beginFrame();
                    VicEffectLodGate.beginFrameSim(
                            VicRenderFrameGuard.frameSerial(),
                            context.gameRenderer().getMainCamera());
                    com.viccolor.viccolor.scriptengine.ScriptSimClock.onRenderFrame();
                });
        LevelRenderEvents.END_MAIN.register(
                context -> {
                    if (Minecraft.getInstance().level == null) {
                        return;
                    }
                    VicGpuMemoryManager.endFrameVramSync(
                            VicGpuPerformanceMonitor.lastBillboardCount(),
                            VicGpuPerformanceMonitor.lastRefreshPointCount());
                });
        LevelRenderEvents.AFTER_TRANSLUCENT_FEATURES.register(
                context -> {
                    if (!VicGpuRenderRouting.usePostWorldCompositePass()) {
                        return;
                    }
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level == null) {
                        return;
                    }
                    float partialTick =
                            mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
                    if (!VicRenderFrameGuard.wasRefreshRendered()) {
                        VicRefreshPointRenderer.render(
                                context.poseStack(), mc.gameRenderer.getMainCamera(), partialTick);
                    }
                    if (!VicRenderFrameGuard.wasBillboardRendered()) {
                        VicGpuParticleRenderer.render(
                                context.poseStack(), mc.gameRenderer.getMainCamera(), partialTick);
                    }
                });
    }
}
