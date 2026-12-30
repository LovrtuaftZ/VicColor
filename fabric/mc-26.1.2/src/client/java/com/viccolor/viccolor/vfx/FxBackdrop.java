// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

/** Private studio lighting check. Never changes a project's color, command, clock or undo history. */
enum FxBackdrop {
    NIGHT("night", 0xff070d17, 0xff0b1927),
    SKY("sky", 0xff83afff, 0xffdbedff),
    PAPER("paper", 0xffe3e7ed, 0xfff7f8fa),
    SPLIT("split", 0xff070d17, 0xff0b1927);

    private final String name;
    private final int start, end;

    FxBackdrop(String name, int start, int end) {
        this.name = name;
        this.start = start;
        this.end = end;
    }

    FxBackdrop next() { return values()[(ordinal()+1)%values().length]; }
    Component label() { return FxText.msg("backdrop." + name); }

    private boolean bright(int x, int half) {
        return this == PAPER || this == SKY || this == SPLIT && x >= half;
    }

    int ink(int x, int half) { return bright(x, half) ? 0xff264569 : FxWidgets.MUTED; }

    void draw(GuiGraphicsExtractor g, ScreenRectangle area) {
        int mid = area.left() + area.width()/2;
        int cy = area.top() + area.height()/2;
        g.fillGradient(area.left(), area.top(), this == SPLIT ? mid : area.right(), area.bottom(), start, end);
        if (this == SPLIT) g.fillGradient(mid, area.top(), area.right(), area.bottom(), SKY.start, SKY.end);
        if (this == PAPER) return;
        for (int y = cy % 20; y < area.bottom(); y += 20) {
            if (y < area.top()) continue;
            for (int x = mid % 20; x < area.right(); x += 20)
                g.fill(x, y, x+1, y+1, bright(x, mid) ? 0x405179af : 0xff203249);
        }
    }
}
