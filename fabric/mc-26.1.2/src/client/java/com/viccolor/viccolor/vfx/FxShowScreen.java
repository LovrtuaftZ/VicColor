// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** A private, orbitable rehearsal of a complete stage. Nothing on this screen sends a command. */
final class FxShowScreen extends Screen {
    private final FxStudioScreen studio;
    private final FxViewport viewport = new FxViewport();
    private FxRehearsal stage;
    private FxClock clock;
    private ScreenRectangle area;
    private Action play;
    private int split, footer, trackX, trackWidth, drag;
    private double copiedUntil;
    private static final int TOP = 30;
    private static final int[] LIMITS = {FxFieldBudget.FULL, 1048576, 262144, 65536};
    private boolean options, preserveCamera;
    private int displayRow;

    FxShowScreen(FxStudioScreen studio, FxShow show) {
        super(msg("stage.title"));
        this.studio = studio;
        select(show);
    }

    private void select(FxShow show) {
        stage = new FxRehearsal(show);
        double now = FxScene.localTime();
        clock = new FxClock(stage.duration, now, 0, false);
        clock.loop(now, true);
        copiedUntil = 0;
        if (area != null) rebuildWidgets();
    }

    private Action button(int x, int y, int w, int h, Component label, Runnable onClick) {
        return addRenderableWidget(new Action(x, y, w, h, label, onClick));
    }

    @Override protected void init() {
        drag = 0;
        split = width - Math.clamp(width / 3, 114, 210);
        footer = height - 45;
        area = new ScreenRectangle(0, TOP, split, footer - TOP);
        int left = split + 7, w = width - left - 7;
        int gap = 3;
        var choices = FxShow.values();
        int tab = (width - 34) / choices.length;
        for (int i = 0; i < choices.length; i++) {
            var show = choices[i];
            var title = msg("show." + show.id());
            if (minecraft.font.width(title) > tab - gap - 6) title = msg("stage.tab." + show.id());
            button(5 + i*tab, 5, tab - gap, 20, title, () -> select(show))
                    .selected(() -> stage.show == show).hint(msg("show." + show.id()));
        }
        button(width - 25, 5, 20, 20, Component.literal("×"), this::onClose).flat().hint(msg("stage.back"));
        button(width - 49, TOP + 2, 42, 18, msg(options ? "stage.parts_button" : "stage.display"),
                this::switchPanel).hint(msg("stage.display_hint"));
        if (options) displayControls(left, w);
        else parts(left, w, gap);
        button(left, footer - 24, w, 19, msg("stage.copy"), this::copy).primary()
                .hint(msg("stage.copy_hint", stage.command()));
        play = button(6, footer + 6, 43, 18, msg("ui.pause"), this::toggle);
        button(52, footer+6, 18, 18, Component.literal("<"), () -> step(-1)).hint(msg("stage.step_back"));
        button(72, footer+6, 18, 18, Component.literal(">"), () -> step(1)).hint(msg("stage.step_next"));
        button(width - 66, footer+6, 60, 18, msg("stage.fit"), this::fitCamera);
        trackX = 98;
        trackWidth = width - trackX - 151;
        if (!preserveCamera) fitCamera();
    }

    private void parts(int left, int w, int gap) {
        int start = TOP + 24;
        int row = Math.min(43, (footer - start - 30) / stage.parts.size());
        for (int i = 0; i < stage.parts.size(); i++) {
            String id = stage.parts.get(i);
            var item = FxLibrary.builtin(id);
            var name = msg(item.titleKey());
            var edit = button(left, start + row * i, w, row - gap, name, () -> edit(id));
            if (w >= 132 && row >= 34) edit.project(item);
            edit.hint(msg("stage.edit", name, id));
        }
    }

    private void switchPanel() {
        options = !options;
        preserveCamera = true;
        try { rebuildWidgets(); }
        finally { preserveCamera = false; }
    }

    private void displayControls(int left, int w) {
        int start = TOP + 24;
        displayRow = Math.clamp((footer - 28 - start) / 5, 17, 28);
        int col = (w + 3) / 2, h = displayRow - 3;
        for (int i = 0; i < LIMITS.length; i++) {
            int limit = LIMITS[i];
            button(left + (i % 2) * col, start + displayRow * (1 + i / 2), col-3, h,
                    msg("stage.limit." + i), () -> FxFieldBudget.limit = limit)
                    .selected(() -> FxFieldBudget.limit == limit)
                    .hint(msg("stage.limit_hint", limit == FxFieldBudget.FULL ? msg("budget.full") : limit));
        }
        for (int i = 0; i < 2; i++) {
            boolean direct = i == 1;
            String id = direct ? "stage" : "world";
            button(left + i*col, start + 4*displayRow, col-3, h, msg("lighting." + id),
                    () -> FxRenderer.stageLighting = direct)
                    .selected(() -> FxRenderer.stageLighting == direct).hint(msg("lighting.hint." + id));
        }
    }

    private void fitCamera() {
        // The scene faces south, like an explicit server stage viewed from the north.
        switch (stage.show) {
            case ORACLE -> fitStage(29, 155, 86, 13, .19f);
            case CELESTIAL -> fitStage(94, 372, 218, 8, .045f);
            case FIESTA -> fitStage(29, 161, 74, 17, .20f);
            case METROPOLIS -> fitStage(63, 312, 178, 6, .12f);
        }
    }

    private void fitStage(double y, double wide, double high, double front, float pitch) {
        double w = area.width(), h = area.height();
        double focal = 1.19 * Math.min(w, h);
        viewport.fitShow(y, front + focal * Math.max(wide / w, high / h), pitch);
    }

    private void copy() {
        minecraft.keyboardHandler.setClipboard(stage.command());
        copiedUntil = FxScene.localTime() + 55;
    }

    private void edit(String id) {
        var entry = FxLibrary.local().open(id);
        if (studio == null) minecraft.setScreen(new FxStudioScreen(null, entry.document(), entry));
        else {
            minecraft.setScreen(studio);
            studio.openPart(entry);
        }
    }

    private void toggle() {
        double now = FxScene.localTime();
        if (clock.at(now) >= stage.duration) clock.seek(now, 0);
        clock.pause(now, !clock.paused());
    }

    private void seek(double position) {
        double now = FxScene.localTime();
        clock.pause(now, true);
        clock.seek(now, Math.round(position));
    }

    private void step(int change) { seek(Math.floor(clock.at(FxScene.localTime())) + change); }
    private void scrub(double x) { seek(stage.duration * (x - trackX) / (trackWidth - 1)); }
    private boolean trackAt(double x, double y) {
        return y >= footer + 4 && y < footer + 25 && x >= trackX - 4 && x < trackX + trackWidth + 4;
    }
    private boolean over(double x, double y) { return x >= 0 && x < split && y >= TOP && y < footer; }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        double now = FxScene.localTime(), time = clock.at(now);
        g.fill(0, 0, width, height, PANEL);
        g.fillGradient(0, TOP, split, footer, 0xff070d1b, 0xff101f31);
        long started = FxFrameLog.timer();
        viewport.drawShow(g, area, stage, time);
        FxFrameLog.add(started, false);
        g.fill(split, TOP, split + 1, footer, EDGE);
        g.fill(0, footer, width, footer + 1, EDGE);
        var font = minecraft.font;
        int sidebar = width - split - 14;
        String heading = options ? msg("stage.local").getString() : msg("stage.parts", stage.scenes.length).getString();
        if (!options && font.width(heading) > sidebar - 46)
            heading = msg("stage.short", stage.scenes.length).getString();
        g.text(font, fit(font, heading, sidebar - 46), split+7, TOP + 7, TEXT, false);
        if (options) {
            int top = TOP + 24 + (displayRow-10)/2;
            Object limit = FxFieldBudget.limit == FxFieldBudget.FULL ? msg("budget.full") : FxFieldBudget.limit;
            g.text(font, fit(font, msg("stage.cap", limit).getString(), sidebar), split+7, top, MUTED, false);
            g.text(font, fit(font, msg("stage.mode").getString(), sidebar), split+7, top + 3*displayRow, MUTED, false);
            int y = top + 5*displayRow;
            if (footer - 26 - y >= 28) {
                g.text(font, fit(font, msg("stage.session").getString(), sidebar), split+7, y, MUTED, false);
                g.text(font, fit(font, msg("stage.private").getString(), sidebar), split+7, y+14, MUTED, false);
            }
        }
        track(g, trackX, footer+14, trackWidth, time / stage.duration, AQUA, trackAt(mx, my));
        String position = (int)time + " / " + stage.duration + "t";
        center(g, font, position, width - 109, footer+10, TEXT);
        play.setMessage(msg(clock.paused() ? "ui.play" : "ui.pause"));
        String hint = now < copiedUntil ? msg("stage.copied", stage.command()).getString() :
                msg(viewport.sampled() ? "stage.sampled" : width < 430 ? "stage.keys" : "stage.orbit").getString();
        g.text(font, fit(font, hint, width - 14), 7, height - 15, now < copiedUntil ? AQUA : MUTED, false);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(studio); }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == 0 && trackAt(event.x(), event.y())) {
            drag = 1; scrub(event.x()); return true;
        }
        if (over(event.x(), event.y()) && (event.button() == 0 || event.button() == 1)) {
            drag = event.button() == 0 ? 2 : 3;
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag == 1) { scrub(event.x()); return true; }
        if (drag == 2) { viewport.rotate(dx, dy); return true; }
        if (drag == 3) { viewport.pan(dx, dy); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (drag != 0) { drag = 0; return true; }
        return super.mouseReleased(event);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        if (over(x, y)) { viewport.zoom(delta); return true; }
        return super.mouseScrolled(x, y, horizontal, delta);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (options && event.key() == GLFW.GLFW_KEY_ESCAPE) { switchPanel(); return true; }
        if (event.hasControlDown() && event.key() == GLFW.GLFW_KEY_C) { copy(); return true; }
        switch (event.key()) {
            case GLFW.GLFW_KEY_SPACE -> toggle();
            case GLFW.GLFW_KEY_HOME -> seek(0);
            case GLFW.GLFW_KEY_LEFT -> step(-1);
            case GLFW.GLFW_KEY_RIGHT -> step(1);
            case GLFW.GLFW_KEY_R -> fitCamera();
            default -> { return super.keyPressed(event); }
        }
        return true;
    }
}
