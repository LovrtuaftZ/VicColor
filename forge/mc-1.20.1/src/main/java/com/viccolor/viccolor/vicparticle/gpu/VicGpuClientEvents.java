// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.scriptengine.ScriptSimClock;
import com.viccolor.viccolor.vicparticle.refresh.VicRefreshPointRenderer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "viccolor", value = Dist.CLIENT)
public final class VicGpuClientEvents {
    private VicGpuClientEvents() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (Minecraft.getInstance().level == null) return;
        var stage = event.getStage();
        if (stage == Stage.AFTER_SKY) {
            VicRenderFrameGuard.beginFrame();
            VicEffectLodGate.beginFrameSim(VicRenderFrameGuard.frameSerial(), event.getCamera());
            ScriptSimClock.onRenderFrame();
        } else if (stage == Stage.AFTER_PARTICLES && VicGpuRenderRouting.useParticleEnginePass()) {
            VicRefreshPointRenderer.renderInParticlePass(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            VicGpuParticleRenderer.renderInParticlePass(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        } else if (stage == Stage.AFTER_LEVEL) {
            if (!VicRenderFrameGuard.wasRefreshRendered()) {
                VicRefreshPointRenderer.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            }
            if (!VicRenderFrameGuard.wasBillboardRendered()) {
                VicGpuParticleRenderer.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            }
            VicGpuMemoryManager.endFrameVramSync(
                    VicGpuPerformanceMonitor.lastBillboardCount(), VicGpuPerformanceMonitor.lastRefreshPointCount());
        }
    }
}
