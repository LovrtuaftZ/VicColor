// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.VicColorMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(
        modid = VicColorMod.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class VicParticleCpuClientSetup {

    private VicParticleCpuClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(VicParticleCpuConfig::loadFromDisk);
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(
                new net.minecraft.server.packs.resources.SimplePreparableReloadListener<Object>() {
                    @Override
                    protected Object prepare(
                            net.minecraft.server.packs.resources.ResourceManager resourceManager,
                            net.minecraft.util.profiling.ProfilerFiller profiler) {
                        return null;
                    }

                    @Override
                    protected void apply(
                            Object object,
                            net.minecraft.server.packs.resources.ResourceManager resourceManager,
                            net.minecraft.util.profiling.ProfilerFiller profiler) {
                        VicParticleCpuConfig.reload();
                    }
                });
    }
}
