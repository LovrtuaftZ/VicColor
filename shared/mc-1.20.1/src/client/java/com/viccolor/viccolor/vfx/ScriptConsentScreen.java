// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Local consent for one revision of an external Python file. Never grants trust on close. */
public final class ScriptConsentScreen extends FxEditorScreen {
    private static final int DELAY_TICKS = 20;
    private final String file, digest;
    private final BiConsumer<Boolean, Boolean> decision;
    private List<FormattedCharSequence> risk, safe, reset;
    private int x, y, inner, line, checkY, buttonY;
    private int delay = DELAY_TICKS;
    private Action allow;
    private boolean remember, answered;

    public ScriptConsentScreen(String filename, String shortHash, BiConsumer<Boolean, Boolean> decision) {
        super(msg("consent.title"));
        // A filename must not add formatting, line breaks or bidi overrides to the question.
        this.file = filename.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}\u00a7]", "\ufffd");
        this.digest = "SHA-256  " + shortHash;
        this.decision = decision;
    }

    @Override void layout() {
        var f = minecraft.font;
        inner = Math.max(1, Math.min(348, width - 40));
        x = (width - inner) / 2;
        risk = f.split(msg("consent.risk"), inner);
        safe = f.split(msg("consent.safe"), inner);
        reset = f.split(msg("consent.reset"), inner);
        int lines = risk.size() + safe.size() + reset.size();
        line = Math.max(10, Math.min(12, (height - 144) / Math.max(1, lines)));
        y = (height - 132 - lines * line) / 2;
        checkY = y + 68 + (risk.size() + safe.size()) * line;
        buttonY = checkY + 30 + reset.size() * line;

        int half = (inner - 6) / 2;
        var name = Component.literal(file);
        var decline = addRenderableWidget(new Action(x, buttonY, half, 21, msg("consent.deny"),
                () -> finish(false, remember)).primary().hint(name));
        allow = addRenderableWidget(new Action(x + half + 6, buttonY, inner - half - 6, 21,
                msg("consent.allow"), () -> finish(true, remember)).hint(name));
        allow.active = delay == 0;
        addRenderableWidget(new RememberBox(x, checkY, inner));
        setInitialFocus(decline);
    }

    @Override public void tick() {
        if (delay > 0 && --delay == 0) allow.active = true;
    }

    private void finish(boolean accepted, boolean persist) {
        if (answered || (accepted && delay > 0)) return;
        answered = true;
        decision.accept(accepted, persist);
    }

    @Override public void onClose() { finish(false, false); }

    @Override public Component getNarrationMessage() {
        return msg("consent.title").append(" ").append(file).append(". ").append(msg("consent.risk"))
                .append(" ").append(msg("consent.safe")).append(" ").append(msg("consent.reset"));
    }

    @Override void drawEditor(GuiGraphics g, int mx, int my, float delta) {
        var f = minecraft.font;
        int right = x + inner;
        g.fill(0, 0, width, height, 0xb4070d18);
        g.fill(x - 13, y - 1, right + 13, buttonY + 35, EDGE);
        g.fill(x - 12, y, right + 12, buttonY + 34, PANEL);
        g.fill(x, y + 10, x + 14, y + 24, ORANGE);
        center(g, f, "!", x + 7, y + 13, FIELD);
        g.drawString(f, fit(f, getTitle().getString(), inner - 21), x + 21, y + 13, TEXT, false);
        if (f.width(getTitle()) + f.width("VicColor") + 33 < inner)
            g.drawString(f, "VicColor", right - f.width("VicColor"), y + 13, AQUA, false);

        g.fill(x, y + 32, right, y + 53, FIELD);
        int hashX = right - 7 - f.width(digest);
        g.drawString(f, fit(f, file, hashX - x - 16), x + 7, y + 39, AQUA, false);
        g.drawString(f, digest, hashX, y + 39, MUTED, false);
        int textY = y + 60;
        for (var row : risk) {
            g.drawString(f, row, x, textY, TEXT, false);
            textY += line;
        }
        for (var row : safe) {
            g.drawString(f, row, x, textY + 2, MUTED, false);
            textY += line;
        }
        textY = checkY + 23;
        for (var row : reset) {
            g.drawString(f, row, x, textY, MUTED, false);
            textY += line;
        }
        if (delay > 0) {
            int end = allow.getX() + allow.getWidth() * (DELAY_TICKS - delay) / DELAY_TICKS;
            g.fill(allow.getX(), buttonY + 21, end, buttonY + 22, ORANGE);
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(x / uiScale, y / uiScale, button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(x / uiScale, y / uiScale, button);
    }

    private Component checkLabel() {
        return msg("consent.remember").append(" ").append(Component.translatable(remember ? "options.on" : "options.off"));
    }

    private final class RememberBox extends Button {
        RememberBox(int x, int y, int w) {
            super(x, y, w, 19, checkLabel(), button -> {
                remember = !remember;
                button.setMessage(checkLabel());
            }, DEFAULT_NARRATION);
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            var f = ScriptConsentScreen.this.minecraft.font;
            int left = getX() + 4, top = getY() + 4;
            boolean hover = isHoveredOrFocused();
            if (hover) g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), HOVER);
            g.fill(left, top, left + 11, top + 11, remember ? AQUA : hover ? TEXT : MUTED);
            g.fill(left + 1, top + 1, left + 10, top + 10, FIELD);
            if (remember) {
                for (int i = 0; i < 3; i++) g.fill(left + 2 + i, top + 5 + i, left + 4 + i, top + 7 + i, AQUA);
                for (int i = 0; i < 5; i++) g.fill(left + 4 + i, top + 7 - i, left + 6 + i, top + 9 - i, AQUA);
            }
            g.drawString(f, fit(f, msg("consent.remember").getString(), getWidth() - 24), left + 16, top + 2,
                    remember ? AQUA : TEXT, false);
        }
    }
}
