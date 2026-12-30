// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.CreativeModeTab;

public final class VicColorCreativeTabClient {

    private VicColorCreativeTabClient() {}

    public static void rebuildClientTabContents() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        VicColorCreativeTabs.PRESET_PARTICLE_TAB.buildContents(
                new CreativeModeTab.ItemDisplayParameters(
                        minecraft.player.connection.enabledFeatures(),
                        minecraft.player.canUseGameMasterBlocks()
                                && minecraft.options.operatorItemsTab().get(),
                        minecraft.player.level().registryAccess()));
    }
}
