// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorMod;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleNetworking;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Rebuilds preset tab items whenever the creative inventory screen is initialized.
 * This keeps UI strictly data-driven and reload-friendly.
 */
@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID, value = Dist.CLIENT)
public final class VicColorPresetScreenHooks {

    private VicColorPresetScreenHooks() {
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof CreativeModeInventoryScreen) {
            VicColorCreativeTabs.rebuildClientTabContents();
        }
    }

    static void requestPreset(String name) {
        VicParticleNetworking.CHANNEL.sendToServer(new VicParticleNetworkMessages.VicParticleGivePresetItemPacket(name));
    }
}
