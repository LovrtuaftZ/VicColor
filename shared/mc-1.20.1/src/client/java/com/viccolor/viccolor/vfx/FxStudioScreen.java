// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Single-screen, local-only creation and inspection. Opening it never issues a play command. */
public final class FxStudioScreen extends FxEditorScreen {
    static final int TOP = 26;
    private static final int FOOTER = 43;
    private static final int TABS = 23;
    enum Mode { PARAMS, LOOK, KEYS, ARRANGE }
    private final Screen parent;
    private FxPresetLink preset;
    private java.util.function.Consumer<String> updatePreset;
    final FxKeyEditor keys;
    final FxArrangement arrange;
    final FxRecovery recovery = new FxRecovery();
    private Mode mode = Mode.PARAMS;
    boolean seconds;
    private boolean guides, exiting;
    final FxDraft draft;
    final FxInspector inspector;
    final FxColors colors;
    private final FxDialogs dialogs;
    private final FxViewport view = new FxViewport();
    private final PreviewBinding preview = new PreviewBinding();
    private ScreenRectangle area;
    private Action play, undo, redo, copy, backdropButton;
    private FxBackdrop backdrop = FxBackdrop.NIGHT;
    int split, footer;
    private int trackX, trackWidth, drag;
    private FxTranslate translation;
    private Component notice;
    private int noticeColor;
    private double expires;
    private boolean showWorld;
    private boolean includePosition = true;
    private net.minecraft.world.phys.Vec3 lastAnchor;
    private String commandLine = "";

    public FxStudioScreen(Screen parent) {
        this(parent, starter());
    }

    public static boolean acceptsPreset(String command) { return FxPresetLink.accepts(command); }

    public static FxStudioScreen forPreset(Screen parent, String command, java.util.function.Consumer<String> apply) {
        var link = FxPresetLink.read(command,FxLibrary.local());
        var screen = new FxStudioScreen(parent,link.document(),link.saved());
        screen.preset = link;
        screen.updatePreset = apply;
        screen.includePosition = false;
        screen.updateCommand();
        return screen;
    }

    boolean linkedPreset() { return preset != null; }

    private void returnPreset() {
        finishFields();
        updatePreset.accept(preset.write(draft));
        exit();
    }

    private static FxLibrary.Entry starter() {
        try { return FxLibrary.local().open("studio:morpho"); }
        catch (FxError missing) { return null; }
    }

    private FxStudioScreen(Screen parent, FxLibrary.Entry entry) {
        this(parent, entry == null ? new FxDocument(FxProject.single(FxSpec.of(FxTemplate.RIFT, ""))) : entry.document(), entry);
        if (entry != null) {
            // Show the wings as the editor opens. Explicit project commands still start at tick zero.
            draft.clock().seek(FxScene.localTime(), 32);
            for (int i=0; i<draft.project().layers().size(); i++) {
                if (draft.project().layers().get(i).id().equals("sapphire")) { draft.select(i); break; }
            }
            mode = Mode.ARRANGE;
        }
    }

    public FxStudioScreen(Screen parent, FxDocument initial, FxLibrary.Entry saved) {
        super(msg("ui.title"));
        this.parent = parent;
        this.draft = new FxDraft(initial, saved);
        this.inspector = new FxInspector(this, draft);
        this.colors = new FxColors(this);
        this.keys = new FxKeyEditor(this);
        this.arrange = new FxArrangement(this);
        this.dialogs = new FxDialogs(this);
        view.fit(draft.project());
        updateCommand();
    }

    @Override void layout() {
        footer = height - FOOTER;
        split = width - Math.min(Mth.clamp(width * 34 / 100, 166, 220), width / 2);
        int strip = switch (mode) {
            case KEYS -> Mth.clamp(height * 26 / 100, 62, 146);
            case ARRANGE -> Mth.clamp(height * 31 / 100, 70, 162);
            default -> 0;
        };
        area = new ScreenRectangle(0, TOP + TABS, split, footer - TOP - TABS - 21 - strip);
        view.resize(area, screenBounds(area), uiScale);
        keys.cancelDrag();
        arrange.cancelDrag();
        translation = null;
        trackX = width < 410 ? 121 : 144;
        trackWidth = width - trackX - (width < 410 ? 75 : 105);
        drag = 0;
        draft.endGesture();
        bindScene();
        if (dialogs.active()) {
            dialogs.build();
            return;
        }
        toolbar();
        transport();
        if (colors.active()) colors.build();
        else {
            int left = split + 7, right = width - 9;
            String label = draft.document().title(draft.layer().id());
            String caption = (draft.locked() ? "· " : "") + msg("type." + draft.template().id()).getString() + "   /   " + label;
            action(left, TOP + 4, right - left - 22, 18, caption, () -> modal(FxDialogs.Mode.LAYERS))
                    .dot(0xff000000 | FxParam.argb(draft.layer().spec().get("color"))).hint(msg("ui.layers_hint"));
            action(right - 19, TOP + 4, 19, 18, "+", () -> modal(FxDialogs.Mode.ADD)).hint(msg("ui.add"));
            switch (mode) {
                case PARAMS, LOOK -> inspector.build();
                case KEYS -> keys.build();
                case ARRANGE -> arrange.build();
            }
        }
    }

    private void toolbar() {
        int x = width - 27;
        action(x, 4, 21, 18, "×", this::onClose).flat().hint(msg("ui.close"));
        x -= 67;
        copy = action(x, 4, 63, 18, msg(linkedPreset()?"ui.return":"ui.copy"),
                linkedPreset() ? this::returnPreset : this::copy).primary();
        copy.hint(msg(linkedPreset()?"ui.return_hint":"ui.copy_hint"));
        x -= 51;
        action(x, 4, 47, 18, msg("ui.save"), () -> modal(FxDialogs.Mode.SAVE)).hint(msg("ui.save_hint"));
        x -= 47;
        action(x, 4, 43, 18, msg("ui.open"), () -> modal(FxDialogs.Mode.LIBRARY));
        int bw = width >= 450 ? 40 : 20;
        x -= bw + 3;
        redo = action(x, 4, bw, 18, width < 450 ? ">" : msg("ui.redo").getString(), () -> history(true))
                .flat().hint(Component.literal("Ctrl + Y"));
        x -= bw + 3;
        undo = action(x, 4, bw, 18, width < 450 ? "<" : msg("ui.undo").getString(), () -> history(false))
                .flat().hint(Component.literal("Ctrl + Z"));
        action(x-42,4,39,18,msg("ui.tools"),() -> modal(FxDialogs.Mode.TOOLS)).flat().hint(msg("ui.tools_hint"));
        int step = 0;
        int[] weights = {0, 19, 38, 62, 81, 100};
        for (Mode tab : Mode.values()) {
            int a = weights[step] * split / 100;
            int b = weights[++step] * split / 100;
            String id = tab.name().toLowerCase(java.util.Locale.ROOT);
            action(a+1,TOP+1,b-a-2,TABS-2,msg("tab."+id),() -> setMode(tab))
                    .flat().selected(() -> mode == tab).hint(msg("tab."+id+"_hint"));
        }
        int createX = weights[step] * split / 100;
        action(createX+1, TOP+1, split-createX-2, TABS-2, msg("ui.new_project"),
                () -> modal(FxDialogs.Mode.NEW)).flat().hint(msg("ui.new_hint"));
        int size = split >= 260 ? 60 : 51;
        action(split - size - 6, footer - 19, size, 16, msg(showWorld ? "ui.stage" : "ui.world"), this::switchView)
                .selected(() -> showWorld).hint(msg("ui.world_hint"));
        action(split - size - 41, footer - 19, 32, 16, msg("ui.fit"), () -> {
            view.fit(draft.project());
            bindScene();
            updateCommand();
        }).flat().hint(msg("ui.camera"));
        if (!showWorld) {
            int guideX = split - size - (split >= 218 && !draft.project().tracksTarget() ? 122 : 71);
            int backdropWidth = Math.min(42, guideX-6);
            backdropButton = action(guideX-backdropWidth-2, footer-19, backdropWidth, 16, backdrop.label(), this::switchBackdrop)
                    .hint(msg("backdrop.hint"));
            action(guideX,footer-19,27,16,msg("ui.guides"),() -> guides=!guides)
                    .flat().selected(() -> guides).hint(msg("ui.guides_hint"));
        }
        if (!linkedPreset() && split >= 218 && !draft.project().tracksTarget()) {
            action(split - size - 92, footer - 19, 48, 16,
                    msg(!includePosition ? "ui.origin" : showWorld ? "ui.here" : "ui.front"), () -> {
                        includePosition = !includePosition;
                        updateCommand();
                        refresh();
                    }).flat().selected(() -> includePosition).hint(msg("ui.placement"));
        }
    }

    private void transport() {
        int y = footer + 4;
        play = action(7, y, 36, 18, msg("ui.pause"), this::toggle).hint(Component.literal("Space"));
        action(46, y, 21, 18, "-1", () -> step(-1)).hint(msg("ui.back"));
        action(69, y, 21, 18, "+1", () -> step(1)).hint(msg("ui.next"));
        action(93, y, trackX - 99, 18, trackX < 130 ? "↻" : msg("ui.loop").getString(),
                () -> draft.clock().loop(FxScene.localTime(), !draft.clock().loop()))
                .selected(() -> draft.clock().loop()).hint(msg("ui.loop"));
    }

    Action action(int x, int y, int w, int h, String text, Runnable run) {
        return action(x, y, w, h, Component.literal(text), run);
    }

    Action action(int x, int y, int w, int h, Component text, Runnable run) {
        return addRenderableWidget(new Action(x, y, w, h, text, () -> attempt(run)));
    }

    EditBox box(int x, int y, int w, String text, Component label) {
        return addRenderableWidget(field(font, x, y, w, text, label));
    }

    void unfocus() { setFocused(null); setDragging(false); }
    void tooltip(Component message) { setTooltipForNextRenderPass(message); }
    void focusBox(EditBox box) { setFocused(box); box.moveCursorToEnd(); box.setHighlightPos(0); }
    Font typeface() { return font; }
    void refresh() { rebuildWidgets(); }

    private void attempt(Runnable action) {
        try { action.run(); }
        catch (FxError error) {
            if (dialogs.active()) dialogs.problem(FxText.error(error));
            else notice(FxText.error(error), ERROR);
        }
    }

    void modal(FxDialogs.Mode mode) {
        finishFields();
        draft.check();
        if (colors.active()) colors.close(false);
        dialogs.open(mode);
    }

    void notice(Component message, int color) {
        notice = message;
        noticeColor = color;
        expires = FxScene.localTime() + 75;
    }

    void edit(String key, String value) {
        notice = null;
        if (draft.edit(key, value)) {
            bindScene();
            updateCommand();
        }
    }

    Mode mode() { return mode; }
    int areaBottom() { return area.bottom(); }
    int tickAt() { return (int) draft.clock().at(FxScene.localTime()); }
    String formatTime(int tick) { return seconds ? FxParam.time(tick) : tick + "t"; }
    static int parseTime(String raw, boolean seconds, int min, int max) {
        String value = raw.strip();
        if (!(value.endsWith("t") || value.endsWith("s"))) value += seconds ? "s" : "t";
        return FxParam.ticks("time", value, min, max);
    }

    void toggleUnit() {
        finishFields();
        seconds = !seconds;
        refresh();
    }
    private boolean pending() { return keys.pending() || arrange.pending(); }
    private void finishFields() {
        if (keys.pending()) keys.commitPending();
        if (arrange.pending()) arrange.commitPending();
        draft.endGesture();
    }
    private void setMode(Mode next) {
        finishFields();
        draft.check();
        if (colors.active()) colors.close(false);
        mode = next;
        inspector.first();
        refresh();
    }
    void showArrangement() { mode = Mode.ARRANGE; changed(false); refresh(); }
    void openArrangement() { mode = Mode.ARRANGE; refresh(); }

    void rehearse() {
        minecraft.setScreen(new FxShowScreen(this, FxShow.ORACLE));
    }

    void openPart(FxLibrary.Entry entry) {
        load(entry.document(), entry);
        dialogs.close();
    }

    void load(FxDocument doc, FxLibrary.Entry saved) {
        finishFields();
        draft.check();
        backup();
        draft.load(doc, saved);
        recovery.detach();
        mode = Mode.PARAMS;
        changed(true);
    }

    void restore(FxRecovery.Snapshot snapshot) {
        finishFields();
        backup();
        draft.recover(snapshot);
        recovery.detach();
        mode = draft.error() == null ? Mode.KEYS : Mode.PARAMS;
        changed(true);
        if (mode == Mode.KEYS) keys.restore(snapshot.channel());
        else inspector.reveal(draft.error().key());
    }

    void backup() {
        if (!exiting) recovery.store(draft, keys.channel());
    }

    void discard() {
        recovery.clear();
        exiting = true;
        exit();
    }

    void exportPreset() {
        if (linkedPreset()) { dialogs.close(); copy(); return; }
        String cmd = draft.command("");
        String name = draft.project().id();
        dialogs.close();
        minecraft.setScreen(com.viccolor.viccolor.preset.VicColorPresetExportScreen.forEffect(this,
                name.substring(name.indexOf(':')+1), cmd.substring(1)));
    }

    @Override public void tick() {
        for (var child : children()) if (child instanceof EditBox box) box.tick();
        recovery.tick(draft, keys.channel(), FxScene.localTime());
    }

    private void history(boolean forward) {
        if (colors.active()) colors.close(false);
        if (pending()) { keys.reset(); arrange.reset(); refresh(); return; }
        FxTemplate before = draft.template();
        if (forward) draft.redo(); else draft.undo();
        changed(draft.template() != before);
        refresh();
    }

    void changed(boolean fit) {
        keys.reset();
        arrange.reset();
        notice = null;
        inspector.first();
        if (fit) view.fit(draft.project());
        bindScene();
        updateCommand();
    }

    void mutated() { notice = null; bindScene(); updateCommand(); }

    /** A save can replace the draft scene immediately before removal, without another UI refresh. */
    static final class PreviewBinding {
        private FxScene shown;

        void bind(FxScene scene) {
            if (FxClient.preview() != scene) FxClient.preview(scene);
            shown = scene;
        }

        void release() {
            if (shown != null && FxClient.preview() == shown) FxClient.preview(null);
            shown = null;
        }
    }

    private void bindScene() {
        FxScene scene = draft.scene();
        scene.inWorld = showWorld;
        if (showWorld) view.updateAnchor(scene, area, width, height);
        preview.bind(scene);
    }

    private String placement() {
        if (!includePosition || draft.project().tracksTarget()) return "";
        if (!showWorld) return FxViewport.front(draft.project());
        var p = draft.scene().anchor;
        // Explicit decimal X/Z must not acquire Vec3Argument's block-centering offset.
        return String.format(java.util.Locale.ROOT, "%.3f %.3f %.3f", p.x, p.y, p.z);
    }

    private void updateCommand() {
        lastAnchor = draft.scene().anchor;
        try { commandLine = linkedPreset() ? preset.write(draft) : draft.command(placement()); }
        catch (FxError invalid) { commandLine = FxText.error(invalid).getString(); }
    }

    private void switchView() {
        showWorld = !showWorld;
        bindScene();
        updateCommand();
        refresh();
    }

    private void copy() {
        finishFields();
        String command = linkedPreset() ? preset.write(draft) : draft.command(placement());
        if (!command.startsWith("/")) command = "/" + command;
        minecraft.keyboardHandler.setClipboard(command);
        notice(msg(draft.project().inline() && !command.contains(" hash=") ? "ui.copied" : "ui.copied_project"), AQUA);
    }

    private void toggle() {
        finishFields();
        draft.check();
        double now = FxScene.localTime();
        FxClock clock = draft.clock();
        if (clock.at(now) >= clock.duration()) {
            clock.seek(now, 0);
            clock.pause(now, false);
        } else clock.pause(now, !clock.paused());
    }

    void seek(double at) {
        if (draft.error() != null) return;
        double now = FxScene.localTime();
        draft.clock().pause(now, true);
        draft.clock().seek(now, Math.round(at));
    }

    private void step(int delta) { seek(Math.floor(draft.clock().at(FxScene.localTime())) + delta); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        try { backup(); }
        finally { preview.release(); }
    }
    @Override public void onClose() {
        if (dialogs.active()) { dialogs.close(); return; }
        if (colors.active()) { colors.close(true); return; }
        if (pending()) { keys.reset(); arrange.reset(); refresh(); return; }
        if (draft.error() != null) { draft.resetInvalid(); refresh(); return; }
        if (draft.dirty()) { modal(FxDialogs.Mode.QUIT); return; }
        exit();
    }
    void exit() { minecraft.setScreen(parent); }

    @Override void drawEditor(GuiGraphics g, int mx, int my, float delta) {
        double now = FxScene.localTime();
        double time = draft.clock().at(now);
        if (showWorld) {
            view.updateAnchor(draft.scene(), area, width, height);
            if (!draft.scene().anchor.equals(lastAnchor)) updateCommand();
        }
        else {
            backdrop.draw(g, area);
            drawHints(g);
            long started = FxFrameLog.timer();
            view.draw(g, area, draft.scene(), time);
            if (guides || translation != null) view.guides(g, area, draft.scene(), draft.index(), time);
            FxFrameLog.add(started, false);
        }
        g.fill(0, 0, width, TOP, PANEL);
        g.fill(0, TOP - 1, width, TOP, EDGE);
        g.fill(0, TOP, split, TOP + TABS, BASE);
        g.fill(0, footer - 21, split, footer, BASE);
        g.fill(0, footer, width, height, PANEL);
        g.fill(0, footer, width, footer + 1, EDGE);
        g.fill(split, TOP, width, footer, PANEL);
        g.fill(split, TOP, split+1, footer, EDGE);
        brand(g);
        drawTime(g, mx, my, time, now);
        if (dialogs.active()) dialogs.draw(g, mx, my);
        else {
            undo.active = draft.canUndo();
            redo.active = draft.canRedo();
            play.active = copy.active = draft.error() == null;
            if (colors.active()) colors.draw(g, mx, my);
            else switch (mode) {
                case PARAMS, LOOK -> inspector.draw(g, mx, my);
                case KEYS -> { keys.syncPlayhead(); keys.draw(g, mx, my); }
                case ARRANGE -> arrange.draw(g, mx, my);
            }
        }
    }

    private void brand(GuiGraphics g) {
        g.fill(9, 7, 11, 19, AQUA);
        g.fill(13, 10, 15, 19, 0xff73bcfc);
        g.fill(17, 5, 19, 19, 0xffab9aff);
        if (width >= 372) g.drawString(font, "VicColor", 25, 9, TEXT, false);
        if (width >= 480) g.drawString(font, msg("ui.title"), 78, 9, AQUA, false);
        if (width >= 557) {
            String name = (draft.dirty() || pending() ? "* " : "") + draft.project().id();
            g.drawString(font, fit(font, name, width - 488), 150, 9, MUTED, false);
        }
        int available = !showWorld && backdropButton != null ? backdropButton.getX()-22
                : split - (split >= 218 && !draft.project().tracksTarget() ? 176 : 123);
        if (available < 12) return;
        g.fill(9, footer - 13, 13, footer - 9, AQUA);
        String summary = msg("ui.local").getString();
        if (split >= 235) summary += "  ·  " + (showWorld ? msg("ui.world").getString() : view.magnification() + "%");
        if (draft.project().fieldPoints() > 0) {
            summary += "  ·  " + msg("ui.field_world", draft.project().fieldPoints()).getString();
            if (showWorld ? !FxRenderer.fieldSupported() : view.sampled())
                summary += "  ·  " + msg("ui.software").getString();
        } else if (split >= 345) summary += "  ·  " + msg("ui.cost", draft.project().peak()).getString();
        g.drawString(font, fit(font, summary, available), 18, footer - 15,
                draft.project().peak() > FxTemplate.MAX_POINTS*.85 ? ORANGE : MUTED, false);
    }

    private void switchBackdrop() {
        backdrop = backdrop.next();
        backdropButton.setMessage(backdrop.label());
    }

    private void drawHints(GuiGraphics g) {
        int x = area.left()+9, y = area.top()+8;
        int limit = backdrop == FxBackdrop.SPLIT ? area.width()/2-14 : area.width()-16;
        int ink = backdrop.ink(0, area.width()/2);
        if (draft.project().tracksTarget())
            g.drawString(font, fit(font, msg("ui.synthetic").getString(), limit), x, y, ink, false);
        else if (area.width() > 240 && !guides && translation == null)
            g.drawString(font, fit(font, msg("ui.viewport").getString(), limit), x, y,
                    backdrop == FxBackdrop.NIGHT ? DIM : ink, false);
    }

    private void drawTime(GuiGraphics g, int mx, int my, double time, double now) {
        int duration = draft.clock().duration();
        if (!dialogs.active()) {
            String key = time >= duration ? "ui.replay" : draft.clock().paused() ? "ui.play" : "ui.pause";
            play.setMessage(msg(key));
        }
        for (int i = 0; i <= 10; i++) {
            int x = trackX + i * (trackWidth - 1) / 10;
            g.fill(x, footer + 6, x + 1, footer + (i % 5 == 0 ? 10 : 8), DIM);
        }
        boolean over = inside(mx, my, trackX, footer + 3, trackWidth, 20);
        track(g, trackX, footer + 13, trackWidth, time / duration, AQUA, over || drag == 1);
        int thumb = trackX + (int) Math.round((trackWidth - 1) * time / duration);
        g.fill(thumb - 1, footer + 9, thumb + 2, footer + 19, TEXT);
        if (over && !dialogs.active()) {
            int tick = atMouse(mx);
            setTooltipForNextRenderPass(Component.literal(tick + "t  /  " + FxParam.time(tick)));
        }
        String timing = seconds ? FxParam.time((int)time) + "/" + FxParam.time(duration) : (int)time + "/" + duration + "t";
        if (width>=410 && !seconds && duration < 1000) timing += "  " + FxParam.time((int)time);
        center(g,font,fit(font,timing,width-trackX-trackWidth-5),(trackX+trackWidth+width)/2,footer+9,TEXT);
        if (!dialogs.active() && inside(mx,my,trackX+trackWidth,footer+3,width-trackX-trackWidth,19))
            setTooltipForNextRenderPass(msg("ui.time_hint"));
        boolean showing = notice != null && now < expires;
        Component status = draft.error() != null ? fieldError(draft.error()) : showing ? notice : Component.literal(commandLine);
        int color = draft.error() != null ? ERROR : showing ? noticeColor : MUTED;
        int tail = 0;
        if (width >= 400 && (draft.dirty() || pending() || recovery.failed())) {
            String line = msg(recovery.failed() ? "ui.draft_error" : pending() ? "keys.pending"
                    : recovery.backedUp(draft) ? "ui.draft_saved" : "ui.draft_dirty").getString();
            tail = font.width(line)+16;
            g.drawString(font,line,width-tail+7,footer+28,recovery.failed()?ERROR:pending()?ORANGE:AQUA,false);
        }
        g.drawString(font, fit(font, status.getString(), width-18-tail), 9, footer+28, color, false);
        if (my >= footer + 25 && !dialogs.active()) setTooltipForNextRenderPass(status);
    }

    private int atMouse(double x) {
        return (int) Math.round(draft.clock().duration() * Mth.clamp((x - trackX) / (trackWidth - 1), 0, 1));
    }

    private Component fieldError(FxError error) {
        String key = error.key();
        if (FxBurstReach.KEY.equals(key) || draft.template().fields().containsKey(key))
            return FxText.error(error, msg("param." + key));
        return FxText.error(error);
    }

    @Override public boolean mouseClicked(double rawX, double rawY, int button) {
        double x = rawX / uiScale, y = rawY / uiScale;
        if (!dialogs.active()) {
            if (inside(x,y,trackX+trackWidth+2,footer+3,width-trackX-trackWidth-2,20)) {
                attempt(() -> { if (button==1) modal(FxDialogs.Mode.SEEK); else toggleUnit(); });
                return true;
            }
            if (!colors.active() && x < split && y >= areaBottom() && y < footer-21) {
                if (mode==Mode.KEYS) attempt(() -> keys.click(x,y,button));
                else if (mode==Mode.ARRANGE && button==0) attempt(() -> arrange.click(x,y,hasControlDown()));
                return true;
            }
            if (button == 0 && inside(x, y, trackX - 3, footer + 3, trackWidth + 6, 20)) {
                if (pending()) { attempt(this::finishFields); if (pending()) return true; }
                unfocus();
                drag = 1;
                seek(atMouse(x));
                return true;
            }
            if (inside(x, y, area.left(), area.top(), area.width(), area.height())) {
                unfocus();
                if (button == 0 && !showWorld && !colors.active() && hasControlDown()) {
                    attempt(() -> {
                        finishFields();
                        draft.check();
                        if (draft.locked()) throw new FxError(draft.layer().id(), "locked");
                        if (!draft.scene().shown(draft.index())) throw new FxError(draft.layer().id(), "hidden_layer");
                        int at = tickAt();
                        translation = view.beginMove(draft.layer(), at, area, x, y);
                        seek(at);
                        drag = 4;
                    });
                    return true;
                }
                drag = button == 0 && !showWorld ? 2 : 3;
                return true;
            }
            if (colors.active() ? colors.click(x,y) : (mode == Mode.PARAMS || mode == Mode.LOOK)
                    && inspector.click(x,y,button)) return true;
        }
        boolean handled = super.mouseClicked(x, y, button);
        if (getFocused() != null && !children().contains(getFocused())) unfocus();
        if (!handled) { draft.endGesture(); unfocus(); }
        return handled;
    }

    @Override public boolean mouseDragged(double rawX, double rawY, int button, double dx, double dy) {
        double x = rawX / uiScale, y = rawY / uiScale;
        dx /= uiScale;
        dy /= uiScale;
        if (!dialogs.active()) {
            if (drag == 1) { seek(atMouse(x)); return true; }
            if (drag == 2) { view.rotate(dx, dy); return true; }
            if (drag == 3) { view.pan(dx, dy); return true; }
            if (drag == 4 && translation != null) {
                attempt(() -> {
                    FxLayer next = translation.at(x, y, hasShiftDown());
                    draft.replace(next, next.id() + ":move");
                    mutated();
                    notice(msg("ui.moving", formatTime(translation.tick()), axis(next, "x"), axis(next, "y"),
                            axis(next, "z")), AQUA);
                });
                return true;
            }
            if (keys.dragging()) { attempt(() -> keys.drag(x, y)); return true; }
            if (arrange.dragging()) { attempt(() -> arrange.drag(x)); return true; }
            if (colors.active() ? colors.drag(x) : (mode == Mode.PARAMS || mode == Mode.LOOK)
                    && inspector.drag(x)) return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    private String axis(FxLayer layer, String key) {
        FxCurve c = layer.curves().get(key);
        return c == null ? "0" : FxParam.number(Math.round(c.at(translation.tick())*1000)/1000.0);
    }

    @Override public boolean mouseReleased(double rawX, double rawY, int button) {
        double x = rawX / uiScale, y = rawY / uiScale;
        boolean held = drag != 0;
        drag = 0;
        if (translation != null) {
            draft.endGesture();
            if (mode == Mode.KEYS) keys.moved(translation.main(), translation.tick());
            translation = null;
            refresh();
            return true;
        }
        if (keys.dragging()) { keys.release(); return true; }
        if (arrange.dragging()) { arrange.release(); return true; }
        if (held || colors.release() || inspector.release()) return true;
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double rawX, double rawY, double delta) {
        double x = rawX / uiScale, y = rawY / uiScale;
        if (translation != null) return true;
        int direction = delta > 0 ? -1 : 1;
        if (dialogs.active()) dialogs.page(direction);
        else if (!colors.active() && mode == Mode.ARRANGE && x < split && y >= areaBottom()) arrange.scroll(direction);
        else if (x < split && y < areaBottom()) view.zoom(delta);
        else if (!colors.active() && (mode == Mode.PARAMS || mode == Mode.LOOK)) inspector.next(direction);
        return true;
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (translation != null) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (dialogs.active()) { attempt(dialogs::enter); return true; }
            if (getFocused() instanceof EditBox) {
                unfocus(); draft.endGesture();
                if (pending()) attempt(() -> { finishFields(); refresh(); });
                return true;
            }
        }
        if (!dialogs.active() && control(modifiers)) {
            switch (key) {
                case GLFW.GLFW_KEY_Z -> { history((modifiers & GLFW.GLFW_MOD_SHIFT) != 0); return true; }
                case GLFW.GLFW_KEY_Y -> { history(true); return true; }
                case GLFW.GLFW_KEY_S -> { attempt(() -> modal(FxDialogs.Mode.SAVE)); return true; }
                case GLFW.GLFW_KEY_O -> { attempt(() -> modal(FxDialogs.Mode.LIBRARY)); return true; }
                case GLFW.GLFW_KEY_G -> { attempt(() -> modal(FxDialogs.Mode.GROUP)); return true; }
                case GLFW.GLFW_KEY_D -> {
                    if (!(getFocused() instanceof EditBox)) {
                        attempt(() -> { finishFields(); draft.duplicate(); showArrangement(); });
                        return true;
                    }
                }
            }
        }
        if (!dialogs.active() && !colors.active() && !(getFocused() instanceof EditBox)) {
            if (mode == Mode.KEYS && !pending()) {
                if (key==GLFW.GLFW_KEY_K) { attempt(keys::insert); return true; }
                if (key==GLFW.GLFW_KEY_DELETE) { attempt(keys::remove); return true; }
            }
            if (key==GLFW.GLFW_KEY_B && !control(modifiers) && !showWorld) { switchBackdrop(); return true; }
            if (key==GLFW.GLFW_KEY_G) { attempt(() -> modal(FxDialogs.Mode.SEEK)); return true; }
            switch (key) {
                case GLFW.GLFW_KEY_SPACE -> { attempt(this::toggle); return true; }
                case GLFW.GLFW_KEY_LEFT -> { step(-1); return true; }
                case GLFW.GLFW_KEY_RIGHT -> { step(1); return true; }
                case GLFW.GLFW_KEY_HOME -> { seek(0); return true; }
                case GLFW.GLFW_KEY_END -> { seek(draft.clock().duration()); return true; }
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }
}
