// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.scriptengine.VicColorScriptConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "viccolor", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VicGpuComputeClientSetup {
    private VicGpuComputeClientSetup() {}

    @SubscribeEvent
    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) VicGpuComputeClientSetup::reload);
    }

    private static void reload(ResourceManager resources) {
        RenderSystem.assertOnRenderThread();
        VicColorScriptConfig.reload();
        VicGpuGlCapabilities.resetForReload();
        VicGpuGlCapabilities.probe();
        VicGpuComputeConfig.reload();
        VicGpuCullPipeline.clear();
        VicGpuAttributeCullPipeline.clear();
        VicGpuCullPipeline.initShaders(resources);
        VicGpuAttributeCullPipeline.initShaders(resources);
        VicRefreshGpuTransformPipeline.initShaders(resources);
        VicGpuParticleSimPool.applyVramBudget();
        VicGpuShaderClientSetup.onResourceReload(resources);
    }
}
