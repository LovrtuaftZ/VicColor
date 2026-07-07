package com.viccolor.viccolor.preset;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class VicColorMenuKeyMappings {

    public static final KeyMapping OPEN_PRESET_MENU = new KeyMapping(
            "key.viccolor.open_particle_menu",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_BACKSLASH,
            "key.categories.viccolor");

    private VicColorMenuKeyMappings() {}

    public static void register() {
        KeyBindingHelper.registerKeyBinding(OPEN_PRESET_MENU);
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
