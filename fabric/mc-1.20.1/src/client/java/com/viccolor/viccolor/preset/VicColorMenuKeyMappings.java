// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;

public final class VicColorMenuKeyMappings {
    private VicColorMenuKeyMappings() {}

    public static void register() {
        var loader = FabricLoader.getInstance();
        var commands = loader.getModContainer("lovicsbettercommandblock")
                .or(() -> loader.getModContainer("bettercommandblock")
                        .filter(mod -> mod.findPath(LegacyCommandMenu.KEY_CLASS).isPresent()));
        if (commands.isPresent()) {
            // Pre-integration builds already own backslash, but lack the new toolbar slot.
            if (!commands.get().getMetadata().containsCustomValue("viccolor:studio_button")) {
                LegacyCommandMenu.register();
            }
            return;
        }
        KeyBindingHelper.registerKeyBinding(VicColorClientKeys.createStudioKey());
        ClientTickEvents.END_CLIENT_TICK.register(VicColorClientKeys::tick);
    }

    /** Optional Fabric entrypoint. Queried only on a compatible command menu. */
    public static void openStudio() {
        VicColorClientKeys.fromCommandMenu();
    }
}
