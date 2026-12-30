// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class FxWidgets {
    static final int BASE = 0xff0b121f;
    static final int PANEL = 0xff111c2b;
    static final int FIELD = 0xff080f1a;
    static final int EDGE = 0xff29394e;
    static final int TEXT = 0xffebf2fc;
    static final int MUTED = 0xff9aaec6;
    static final int DIM = 0xff70859f;
    static final int AQUA = 0xff65ebd3;
    static final int ORANGE = 0xffffb873;
    static final int ERROR = 0xffff8f92;
    static final int HOVER = 0xff263d52;

    private FxWidgets() {}

    static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    static void center(GuiGraphics g, Font f, String text, int x, int y, int color) {
        g.drawString(f, text, x - f.width(text) / 2, y, color, false);
    }

    static void track(GuiGraphics g, int x, int y, int w, double fraction, int color, boolean hover) {
        int thumb = x + (int) Math.round(Mth.clamp(fraction, 0, 1) * (w - 1));
        g.fill(x, y, x + w, y + 2, EDGE);
        g.fill(x, y, thumb + 1, y + 2, color);
        g.fill(thumb - 1, y - 1, thumb + 2, y + 3, hover ? TEXT : color);
    }

    static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    static EditBox field(Font font, int x, int y, int width, String text, Component label) {
        EditBox box = new EditBox(font, x + 4, y + 4, width - 8, 12, label);
        box.setMaxLength(256);
        box.setBordered(false);
        box.setTextColor(TEXT);
        box.setTextColorUneditable(DIM);
        box.setValue(text);
        box.moveCursorToStart();
        return box;
    }

    static void fieldBackground(GuiGraphics g, EditBox field, boolean invalid) {
        int x = field.getX() - 4, y = field.getY() - 4, width = field.getWidth() + 8;
        g.fill(x, y, x + width, y + 16, FIELD);
        if (invalid || field.isFocused()) g.fill(x, y + 15, x + width, y + 16, invalid ? ERROR : AQUA);
    }

    static final class Action extends Button {
        private BooleanSupplier selected = () -> false;
        private boolean primary;
        private boolean flat;
        private int dot;
        private ResourceLocation cover;
        private Component title, detail;

        Action(int x, int y, int w, int h, Component text, Runnable run) {
            super(x, y, w, h, text, button -> run.run(), DEFAULT_NARRATION);
        }

        Action hint(Component hint) { setTooltip(Tooltip.create(hint)); return this; }
        Action flat() { flat = true; return this; }
        Action primary() { primary = true; return this; }
        Action dot(int dot) { this.dot = dot; return this; }
        Action selected(BooleanSupplier test) { selected = test; return this; }

        Action project(FxLibrary.Builtin item) {
            cover = java.util.Objects.requireNonNull(ResourceLocation.tryBuild("viccolor", "textures/gui/projects/" + item.name() + ".png"));
            title = FxText.msg(item.titleKey());
            detail = FxText.msg(item.rangeKey()).append("  ·  ").append(FxText.msg("ui.layer_count", item.layers()));
            return this;
        }

        private void project(GuiGraphics g, Font f, boolean hover) {
            boolean stacked = getHeight() >= 70;
            int x = getX()+2, y = getY()+2;
            int width = stacked ? getWidth()-4 : Math.min(getWidth()/2-6, (getHeight()-4)*16/9);
            int height = Math.min(getHeight()-(stacked ? 27 : 4), width*9/16);
            if (!stacked) y += (getHeight()-4-height)/2;
            g.blit(cover, x, y, width, height, 0f, 0f, 1, 1, 1, 1);
            int tx = stacked ? x+4 : x+width+5;
            int ty = stacked ? y+height+3 : getY()+(getHeight()-20)/2;
            int textWidth = getX() + getWidth() - tx - 4;
            g.drawString(f, fit(f,title.getString(),textWidth),tx,ty,hover ? AQUA : TEXT,false);
            g.drawString(f, fit(f,detail.getString(),textWidth),tx,ty+11,dot == ORANGE ? ORANGE : MUTED,false);
            g.fill(getX(),getY(),getX()+2,getY() + getHeight(),hover ? AQUA : dot);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            var font = Minecraft.getInstance().font;
            boolean hover = active && (isHovered() || (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()));
            boolean on = selected.getAsBoolean();
            int bg = primary && active ? (hover ? 0xffa5fff0 : AQUA)
                    : hover ? HOVER : on ? 0xff153e41 : flat ? 0 : 0xff1b2a3e;
            int fg = !active ? DIM : primary ? 0xff0d252a : on ? AQUA : hover ? TEXT : flat ? MUTED : TEXT;
            if (bg != 0) g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            if (cover != null) {
                project(g, font, hover);
                return;
            }
            if (on && flat) g.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(), AQUA);
            int y = getY() + (getHeight() - 8) / 2;
            if (dot != 0) {
                int x = getX() + 7;
                g.fill(x, y + 1, x + 6, y + 7, dot);
                if (getWidth() >= 28) g.drawString(font, fit(font, getMessage().getString(), getWidth() - 26), x + 12, y, fg, false);
            } else {
                center(g, font, fit(font, getMessage().getString(), getWidth() - 4), getX() + getWidth() / 2, y, fg);
            }
        }
    }
}
