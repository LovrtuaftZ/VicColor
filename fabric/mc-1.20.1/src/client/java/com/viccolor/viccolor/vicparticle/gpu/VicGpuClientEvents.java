// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.refresh.VicRefreshPointRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;

/**
 * GPU 粒子绘制：Refresh 点云 + Billboard 公式粒子双通道。
 *
 * <p>无光影主路径 {@link WorldRenderEvents#LAST}（云层 / transparencyChain 合成之后，避免被白云漂白遮挡）。
 * Iris 主路径 {@link com.viccolor.viccolor.mixin.ParticleEngineMixin}。
 */
public final class VicGpuClientEvents {

    private VicGpuClientEvents() {}

    public static void register() {
        WorldRenderEvents.START.register(
                context -> {
                    VicRenderFrameGuard.beginFrame();
                    VicEffectLodGate.beginFrameSim(
                            VicRenderFrameGuard.frameSerial(), context.camera());
                    com.viccolor.viccolor.scriptengine.ScriptSimClock.onRenderFrame();
                });
        WorldRenderEvents.END.register(
                context -> {
                    if (Minecraft.getInstance().level == null) {
                        return;
                    }
                    VicGpuMemoryManager.endFrameVramSync(
                            VicGpuPerformanceMonitor.lastBillboardCount(),
                            VicGpuPerformanceMonitor.lastRefreshPointCount());
                });
        WorldRenderEvents.LAST.register(
                context -> {
                    if (!VicGpuRenderRouting.usePostWorldCompositePass()) {
                        return;
                    }
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level == null) {
                        return;
                    }
                    if (!VicRenderFrameGuard.wasRefreshRendered()) {
                        VicRefreshPointRenderer.render(
                                context.matrixStack(), context.camera(), context.tickDelta());
                    }
                    if (!VicRenderFrameGuard.wasBillboardRendered()) {
                        VicGpuParticleRenderer.render(
                                context.matrixStack(), context.camera(), context.tickDelta());
                    }
                });
    }
}
