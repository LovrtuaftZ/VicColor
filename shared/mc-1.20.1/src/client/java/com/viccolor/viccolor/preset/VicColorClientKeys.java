// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.mojang.blaze3d.platform.InputConstants;
import com.viccolor.viccolor.vfx.FxClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Loaded on the client only. Constructing a KeyMapping also adds it to vanilla's lookup. */
final class VicColorClientKeys {
    private static KeyMapping studio;

    private VicColorClientKeys() {}

    static KeyMapping createStudioKey() {
        // Use the original backslash id so solo users retain their custom binding.
        studio = new KeyMapping("key.viccolor.open_particle_menu", InputConstants.Type.KEYSYM,
                InputConstants.KEY_BACKSLASH, "key.categories.viccolor");
        return studio;
    }

    static void tick(Minecraft client) {
        if (studio == null) return;
        while (studio.consumeClick()) {
            if (client.player != null && client.screen == null) FxClient.openStudio(null);
        }
    }

    static void fromCommandMenu() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.screen != null) FxClient.openStudio(client.screen);
    }
}
