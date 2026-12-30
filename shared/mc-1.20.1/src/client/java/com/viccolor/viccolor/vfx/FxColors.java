// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** RGBA picker. The effect remains visible while the inspector is replaced. */
final class FxColors {
    private static final int[] SWATCHES = {
            0xf3ffff, 0xffcc72, 0xff7e43, 0xff405e, 0xfa78c4, 0xc690ff,
            0x704cff, 0x567bff, 0x74d9ff, 0x32f2ec, 0x66f5b2, 0xbdf45d
    };
    private static final int[] SHIFTS = {16, 8, 0, 24};
    private static final int[] CHANNELS = {0xfffa7b8a, 0xff6adeae, 0xff74b9ff, 0xffc2cae4};
    private final FxStudioScreen ui;
    private String key;
    private String original;
    private int left, right, step, channel = -1, y, pitch, cell;

    FxColors(FxStudioScreen ui) { this.ui = ui; }

    boolean active() { return key != null; }

    void open(String key) {
        if (ui.draft.error() != null) { ui.notice(FxText.error(ui.draft.error()), ERROR); return; }
        this.key = key;
        original = input();
        ui.draft.endGesture();
        ui.refresh();
    }

    void close(boolean cancel) {
        if (cancel) {
            if (key.equals("tint")) ui.keys.tint(FxParam.argb(original));
            else ui.edit(key, original);
        }
        key = null;
        channel = -1;
        ui.draft.endGesture();
        ui.refresh();
    }

    void build() {
        left = ui.split + 12; right = ui.width - 12;
        int top = FxStudioScreen.TOP;
        int available = ui.footer - top;
        step = (right - left) / 6;
        cell = Math.min((available - 108) / 2, 19);
        y = top + 37 + cell * 2;
        pitch = Math.min(32, (ui.footer - y - 24) / 4);
        int mid = (right + left) / 2;
        ui.action(left, ui.footer - 23, mid - left - 2, 17, msg("ui.cancel"), () -> close(true));
        ui.action(mid + 2, ui.footer - 23, right - mid - 2, 17, msg("ui.done"), () -> close(false)).primary();
    }

    private String input() { return key.equals("tint") ? FxChannel.TINT.format(ui.keys.tint() & 0xffffff) : ui.draft.input(key); }
    private int color() { return key.equals("tint") ? ui.keys.tint() : FxParam.argb(ui.draft.layer().spec().get(key)); }

    private void pick(int argb) {
        if (key.equals("tint")) ui.keys.tint(argb);
        else ui.edit(key, String.format(Locale.ROOT, "#%06X%02X", argb & 0xffffff, argb >>> 24));
    }

    void draw(GuiGraphics g, int mx, int my) {
        var font = ui.typeface();
        int top = FxStudioScreen.TOP;
        g.fill(ui.split, top, ui.width, ui.footer, PANEL);
        g.drawString(font, msg("param." + key), left, top + 10, TEXT, false);
        int argb = color();
        g.fill(right - 82, top + 7, right - 67, top + 22, argb | 0xff000000);
        g.drawString(font, input(), right - 62, top + 10, MUTED, false);
        for (int i = 0; i < SWATCHES.length; i++) {
            int x = left + i % 6 * step, yy = top + 29 + i / 6 * cell;
            if (inside(mx, my, x, yy, step, cell)) g.fill(x - 1, yy - 1, x + step - 1, yy + cell - 1, TEXT);
            g.fill(x, yy, x + step - 2, yy + cell - 2, SWATCHES[i] | 0xff000000);
        }
        for (int i = 0; i < (key.equals("tint") ? 3 : 4); i++) {
            int v = (argb >>> SHIFTS[i]) & 255, cy = y + i * pitch + pitch / 2;
            g.drawString(font, "RGBA".substring(i, i + 1), left, cy - 3, CHANNELS[i], false);
            track(g, left + 14, cy, right - left - 43, v / 255.0, CHANNELS[i],
                    channel == i || inside(mx, my, left, cy - 5, right - left, 10));
            g.drawString(font, "" + v, right - 20, cy - 3, TEXT, false);
        }
    }

    boolean click(double mx, double my) {
        if (inside(mx, my, left, FxStudioScreen.TOP + 29, step * 6, 2 * cell)) {
            int index = (int) ((my - FxStudioScreen.TOP - 29) / cell) * 6 + (int) ((mx - left) / step);
            ui.draft.endGesture();
            pick((color() & 0xff000000) | SWATCHES[index]);
            return true;
        }
        if (inside(mx, my, left + 10, y, right - left - 34, pitch * (key.equals("tint") ? 3 : 4))) {
            ui.draft.endGesture();
            channel = (int) (my - y) / pitch;
            return drag(mx);
        }
        return false;
    }

    boolean drag(double x) {
        if (channel < 0) return false;
        int v = (int) Math.round(255 * Mth.clamp((x - left - 14) / (right - left - 44), 0, 1));
        int shift = SHIFTS[channel];
        pick((color() & ~(255 << shift)) | (v << shift));
        return true;
    }

    boolean release() {
        boolean held = channel >= 0;
        channel = -1;
        return held;
    }
}
