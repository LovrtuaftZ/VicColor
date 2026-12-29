package com.viccolor.viccolor.preset;

import com.mojang.blaze3d.platform.InputConstants;
import com.viccolor.viccolor.vfx.FxClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Keep the original binding and its saved options. Other mods often bind backslash too. */
final class VicColorClientKeys {
    static final KeyMapping PRESETS = key("open_particle_menu", InputConstants.KEY_BACKSLASH);
    static final KeyMapping STUDIO = key("open_studio", InputConstants.KEY_RBRACKET);

    private VicColorClientKeys() {}

    private static KeyMapping key(String action, int code) {
        return new KeyMapping("key.viccolor." + action, InputConstants.Type.KEYSYM, code, "key.categories.viccolor");
    }

    static void tick(Minecraft client) {
        while (STUDIO.consumeClick()) {
            if (client.player != null && client.screen == null) FxClient.openStudio(null);
        }
        while (PRESETS.consumeClick()) {
            if (client.player != null && client.screen == null) client.setScreen(new VicColorParticleMenuScreen());
        }
    }
}
