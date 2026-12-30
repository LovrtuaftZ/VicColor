// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.mojang.blaze3d.platform.InputConstants;
import com.viccolor.viccolor.vfx.FxStudioScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class VicColorMenuKeyMappings {
    private VicColorMenuKeyMappings() {}

    public static void register() {
        if (FabricLoader.getInstance().getModContainer("lovicsbettercommandblock")
                .filter(mod -> mod.getMetadata().containsCustomValue("viccolor:studio_button")).isPresent()) return;

        // Construct the binding only when VicColor owns the key, including in vanilla's lookup.
        var category = new KeyMapping.Category(Identifier.fromNamespaceAndPath("viccolor", "viccolor"));
        var studio = new KeyMapping("key.viccolor.open_particle_menu",
                InputConstants.Type.KEYSYM, InputConstants.KEY_BACKSLASH, category);
        KeyMappingHelper.registerKeyMapping(studio);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (studio.consumeClick()) {
                if (client.player != null && client.screen == null) client.setScreen(new FxStudioScreen(null));
            }
        });
    }

    /** Optional Fabric client entrypoint. Esc must return to the originating command menu. */
    public static void openStudio() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.screen != null) client.setScreen(new FxStudioScreen(client.screen));
    }
}
