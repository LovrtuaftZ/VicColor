package com.viccolor.viccolor.preset;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class VicColorMenuKeyMappings {

    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath("viccolor", "viccolor"));

    public static final KeyMapping OPEN_PRESET_MENU = new KeyMapping(
            "key.viccolor.open_particle_menu",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_BACKSLASH,
            CATEGORY);

    private VicColorMenuKeyMappings() {}

    public static void register() {
        KeyMappingHelper.registerKeyMapping(OPEN_PRESET_MENU);
        ClientTickEvents.END_CLIENT_TICK.register(VicColorMenuKeyMappings::onClientTickEnd);
    }

    private static void onClientTickEnd(Minecraft minecraft) {
        if (minecraft.player == null) {
            return;
        }
        while (OPEN_PRESET_MENU.consumeClick()) {
            if (minecraft.screen == null) {
                minecraft.setScreen(new VicColorParticleMenuScreen());
            }
        }
    }
}
