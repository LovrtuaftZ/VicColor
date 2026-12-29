package com.viccolor.viccolor.preset;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

public final class VicColorMenuKeyMappings {
    public static final KeyMapping OPEN_PRESET_MENU = VicColorClientKeys.PRESETS;
    public static final KeyMapping OPEN_STUDIO = VicColorClientKeys.STUDIO;

    private VicColorMenuKeyMappings() {}

    public static void register() {
        KeyBindingHelper.registerKeyBinding(OPEN_PRESET_MENU);
        KeyBindingHelper.registerKeyBinding(OPEN_STUDIO);
        ClientTickEvents.END_CLIENT_TICK.register(VicColorClientKeys::tick);
    }
}
