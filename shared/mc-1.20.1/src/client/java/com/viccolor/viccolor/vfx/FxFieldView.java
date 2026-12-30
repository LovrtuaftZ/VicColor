// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.opengl.GL32C.*;

/** In-editor instancing. The scissor stack remains owned by GuiGraphics. */
final class FxFieldView {
    private static final FxFieldPass STUDIO = new FxFieldPass();
    record State(ScreenRectangle bounds, Matrix4f projection, FxFieldPass.Block[] data) {}
    static boolean supported() { return FxFieldPass.available(); }

    static Matrix4f projection(ScreenRectangle area, float focal, double dx, double dy) {
        float w = area.width(), h = area.height();
        return new Matrix4f().setPerspective((float) Math.toRadians(60), w/h, .025f, 131072)
                .m00(2*focal/w).m11(2*focal/h).m20((float) (-2*dx/w)).m21((float) (2*dy/h));
    }

    static void render(GuiGraphics graphics, State state) {
        var area = state.bounds();
        if (area.width() <= 0 || area.height() <= 0) return;
        var window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int x = (int)Math.round(area.left()*scale), y = window.getHeight()-(int)Math.round(area.bottom()*scale);
        int w = (int)Math.round(area.width()*scale), h = (int)Math.round(area.height()*scale);
        graphics.flush();
        graphics.enableScissor(area.left(), area.top(), area.right(), area.bottom());
        try (var stack = MemoryStack.stackPush(); var ignored = new FxGl(true)) {
            var previous = stack.mallocInt(4);
            glGetIntegerv(GL_VIEWPORT, previous);
            try {
                glViewport(x,y,w,h);
                STUDIO.begin();
                STUDIO.submit(state.data(), state.projection());
            } finally {
                glViewport(previous.get(0),previous.get(1),previous.get(2),previous.get(3));
            }
        } finally {
            graphics.disableScissor();
        }
    }
}
