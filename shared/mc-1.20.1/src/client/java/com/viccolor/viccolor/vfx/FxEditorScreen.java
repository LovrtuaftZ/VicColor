// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Minecraft 1.20.1 can round the GUI scale up when Unicode glyphs are forced.
 * Keep the editor's 320 by 240 layout usable even when the scaled window is smaller.
 */
abstract class FxEditorScreen extends Screen {
    float uiScale = 1;

    FxEditorScreen(Component title) { super(title); }

    @Override protected final void init() {
        // A widget rebuild may call init() repeatedly without resetting width or height.
        var window = minecraft.getWindow();
        int w = Math.max(1, window.getGuiScaledWidth());
        int h = Math.max(1, window.getGuiScaledHeight());
        uiScale = Math.min(1f, Math.min(w / 320f, h / 240f));
        width = Math.round(w / uiScale);
        height = Math.round(h / uiScale);
        layout();
    }

    abstract void layout();
    abstract void drawEditor(GuiGraphics g, int x, int y, float delta);

    @Override public final void render(GuiGraphics g, int mx, int my, float delta) {
        int x = (int) Math.floor(mx / uiScale), y = (int) Math.floor(my / uiScale);
        g.pose().pushPose();
        try {
            g.pose().scale(uiScale, uiScale, 1);
            drawEditor(g, x, y, delta);
            super.render(g, x, y, delta);
        } finally {
            g.pose().popPose();
        }
    }

    // In this game version GuiGraphics.enableScissor ignores the pose stack.
    ScreenRectangle screenBounds(ScreenRectangle area) {
        if (uiScale == 1) return area;
        int x = Math.round(area.left() * uiScale), y = Math.round(area.top() * uiScale);
        return new ScreenRectangle(x, y, Math.max(1, Math.round(area.right() * uiScale) - x),
                Math.max(1, Math.round(area.bottom() * uiScale) - y));
    }

    static boolean control(int modifiers) {
        return (modifiers & (Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL)) != 0;
    }
}
