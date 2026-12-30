// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

/**
 * Rebuilds preset tab items whenever the creative inventory screen is initialized.
 * This keeps UI strictly data-driven and reload-friendly.
 */
public final class VicColorPresetScreenHooks {

    private VicColorPresetScreenHooks() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof CreativeModeInventoryScreen) {
                VicColorCreativeTabClient.rebuildClientTabContents();
            }
        });
    }
}
