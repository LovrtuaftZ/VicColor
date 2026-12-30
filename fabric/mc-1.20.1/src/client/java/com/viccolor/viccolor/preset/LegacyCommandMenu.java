// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Fabric 1.1.0–1.1.2 own the menu but predate its optional studio entrypoint. */
final class LegacyCommandMenu {
    static final String KEY_CLASS = "com/zhuhongming/bettercommandblock/preset/CommandPresetMenuKeyMappings.class";
    private static final String MENU = "com.zhuhongming.bettercommandblock.preset.CommandPresetMenuScreen";

    private LegacyCommandMenu() {}

    // These builds expose no public mode accessor. Only extend the top-level menu,
    // never a command block's in-progress import dialog. Unknown layouts are left alone.
    private static boolean isMainMenu(Screen screen) {
        if (!MENU.equals(screen.getClass().getName())) return false;
        try {
            var mode = screen.getClass().getDeclaredField("mode");
            return mode.trySetAccessible() && mode.get(screen) instanceof Enum<?> value
                    && "GIVE_ITEM".equals(value.name());
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            return false;
        }
    }

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!isMainMenu(screen)) return;
            var widgets = Screens.getButtons(screen);
            for (var widget : widgets) {
                if (!(widget.getMessage().getContents() instanceof TranslatableContents text)
                        || !text.getKey().endsWith(".preset_menu.export_custom")) continue;
                // Use the empty right side of the title bar. Existing controls keep their bounds.
                int w = Math.min(104, widget.getWidth());
                widgets.add(new PresetUi.Action(widget.getX() + widget.getWidth() - w,
                        widget.getY() - 20, w, 16, Component.translatable("screen.viccolor.studio_button"),
                        button -> VicColorClientKeys.fromCommandMenu()).primary());
                return;
            }
        });
    }
}
