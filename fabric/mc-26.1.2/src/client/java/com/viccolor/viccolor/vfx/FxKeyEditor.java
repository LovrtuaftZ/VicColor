// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Edits one bounded track. The project playhead and local sample ages have distinct clocks. */
final class FxKeyEditor {
    private final FxStudioScreen ui;
    private final FxDraft draft;
    private FxChannel channel = FxChannel.ALPHA;
    private int selected = -1, left, right, top, bottom, row, valueY, syncedTick = -1;
    private double min, max;
    private boolean dragging, pending, syncing;
    private EditBox time, value;
    private Action ease, remove, previous, next, color;
    private String boundLayer;
    private FxCurve.Ease easing = FxCurve.Ease.SMOOTH;
    private String stagedTime, stagedValue;
    private boolean stagedSeconds;

    FxKeyEditor(FxStudioScreen ui) { this.ui = ui; draft = ui.draft; }

    FxChannel channel() { return channel; }
    FxCurve curve() { return draft.layer().curves().get(channel.id()); }
    private int length() { return channel.duration(draft.layer().spec()); }
    boolean pending() { return pending; }
    void reset() { dragging = pending = false; boundLayer = null; selected = -1; }
    void restore(FxChannel c) { reset(); channel = c; }
    void moved(FxChannel axis, int at) {
        if (axis == null || !draft.layer().curves().containsKey(axis.id())) return;
        channel = axis;
        boundLayer = draft.layer().id();
        selected = curve().lowerBound(at);
    }
    void syncPlayhead() {
        if (!pending && !dragging && syncedTick != tick() && !time.isFocused() && !value.isFocused()) {
            selected = exactKey(tick());
            sync();
        }
    }
    private int exactKey(int at) {
        if (curve()==null) return -1;
        int i=curve().lowerBound(at);
        return i<curve().keys().size() && curve().keys().get(i).tick()==at ? i : -1;
    }
    void cancelDrag() { dragging = false; }
    void select(FxChannel c) {
        channel = c;
        reset();
        boundLayer = draft.layer().id();
        ui.seek(Math.min(draft.layer().end()-1, Math.max(draft.layer().start(), ui.tickAt())));
        selected=exactKey(tick());
    }

    private int tick() {
        FxLayer l = draft.layer();
        int t = ui.tickAt() - l.start();
        if (t >= l.span()) return length();
        if (t <= 0) return 0;
        t %= l.interval();
        if (channel == FxChannel.OPACITY && draft.template() == FxTemplate.FOUNTAIN) t -= l.spec().birthTick(0);
        return Math.clamp(t, 0, length());
    }

    private void seek(int local) {
        FxLayer layer = draft.layer();
        int interval = layer.interval();
        int play = Math.clamp((ui.tickAt()-layer.start())/interval, 0, layer.repeat().plays()-1);
        int bias = channel == FxChannel.OPACITY && draft.template() == FxTemplate.FOUNTAIN
                ? layer.spec().birthTick(0) : 0;
        ui.seek(Math.min(layer.end(), layer.start() + play * interval + local + bias));
    }

    void build() {
        if (!channel.available(draft.layer().spec())) channel = FxChannel.ALPHA;
        if (!draft.layer().id().equals(boundLayer)) {
            reset();
            boundLayer = draft.layer().id();
            selected=exactKey(tick());
        }
        if (!valid()) selected = -1;
        int x = ui.split + 8, w = ui.width - x - 8, y = FxStudioScreen.TOP + 28;
        row = Math.clamp((ui.footer - y - 2) / 7, 18, 26);
        left = ui.split >= 260 ? 40 : 23;
        right = ui.split - 10;
        top = ui.areaBottom() + 18;
        bottom = ui.footer - 21 - 15;
        double[] span = range();
        min = span[0]; max = span[1];
        String title = msg("track." + channel.id()).getString() + "   ·   " + (curve() == null ? 0 : curve().keys().size());
        ui.action(x, y, w, 17, title + "  ▾", () -> ui.modal(FxDialogs.Mode.TRACKS)).hint(msg("keys.channels"));
        y += row;
        previous = ui.action(x, y, 19, 16, "<", () -> jump(-1)).hint(msg("keys.prev"));
        next = ui.action(x+w-19, y, 19, 16, ">", () -> jump(1)).hint(msg("keys.next"));
        int mid = w/2;
        ui.action(x+21, y, mid-22, 16, msg("keys.add"), this::insert).primary().hint(msg("keys.add_hint")).active = !draft.locked();
        remove = ui.action(x+mid+1, y, w-mid-22, 16, msg("keys.delete"), this::remove).hint(msg("keys.delete_hint"));
        y += row;
        int label = Math.clamp(w/3, 42, 61);
        time = ui.box(x+label, y, w-label, "", msg("keys.time"));
        valueY = y + row;
        value = ui.box(x+label, valueY, w-label-(channel == FxChannel.TINT ? 20 : 0), "", msg("keys.value"));
        time.active = value.active = !draft.locked();
        time.setEditable(time.active);
        value.setEditable(value.active);
        time.setResponder(ignored -> stage());
        value.setResponder(ignored -> stage());
        color = channel == FxChannel.TINT ? ui.action(x+w-18, valueY, 18, 16, "", () -> {
            commitPending();
            if (!valid()) insert();
            ui.colors.open("tint");
        }).hint(msg("ui.palette")) : null;
        y += 2*row;
        ease = ui.action(x, y, w, 16, "", this::cycle).hint(msg("keys.ease_hint"));
        y += row;
        ui.action(x, y, mid-2, 17, msg("keys.apply"), this::apply).primary().active = !draft.locked();
        ui.action(x+mid+2, y, w-mid-2, 17, msg("keys.actions"), () -> ui.modal(FxDialogs.Mode.MOTIONS)).active = !draft.locked();
        y += row;
        boolean fold = channel == FxChannel.OPACITY && curve() == null && draft.layer().spec().ticks("fade") > 0;
        if (fold) {
            ui.action(x, y, w, 16, msg("keys.expand"), () -> {
                draft.expandFade(); ui.mutated(); selected = 0; ui.refresh();
            }).hint(msg("keys.expand_hint")).active = !draft.locked();
        } else {
            ui.action(x, y, mid-2, 16, msg("keys.clear"), () -> {
                draft.setCurve(channel, null, false); reset(); ui.mutated(); ui.refresh();
            }).hint(msg("keys.clear_hint")).active = curve()!=null && !draft.locked();
            ui.action(x+mid+2, y, w-mid-2, 16, ui.seconds ? "1.0 s" : "20 t", ui::toggleUnit).hint(msg("keys.unit"));
        }
        sync();
    }

    private double[] range() {
        double lo = switch (channel) {
            case X, Y, Z -> -4;
            case ROLL, YAW, PITCH -> -180;
            default -> 0;
        };
        double hi = switch (channel) {
            case X, Y, Z -> 4;
            case ROLL, YAW, PITCH -> 180;
            case SCALE, GLOW, SIZE -> 2;
            default -> 1;
        };
        if (channel != FxChannel.TINT && curve() != null) for (var k : curve().keys()) {
            hi = Math.max(hi, k.value());
            lo = Math.min(lo, k.value());
        }
        return new double[]{lo, hi};
    }

    private boolean valid() { return curve() != null && selected >= 0 && selected < curve().keys().size(); }
    private FxCurve.Key key() { return curve().keys().get(selected); }
    private void stage() {
        if (syncing) return;
        if (!pending) {
            stagedSeconds = ui.seconds;
            ui.seek(ui.tickAt());
        }
        pending = true;
        stagedTime = time.getValue();
        stagedValue = value.getValue();
    }

    private void sync() {
        if (time == null) return;
        int at = valid() ? key().tick() : tick();
        syncedTick = at;
        if (valid()) easing = key().ease();
        syncing = true;
        time.setValue(pending ? stagedTime : ui.formatTime(at));
        value.setValue(pending ? stagedValue : channel.format(channel.sample(curve(), at)));
        time.moveCursorToStart(false);
        value.moveCursorToStart(false);
        syncing = false;
        ease.setMessage(msg("keys.ease", msg("ease." + easing.id())));
        ease.active = !draft.locked();
        previous.active = next.active = curve()!=null;
        remove.active = valid() && !draft.locked();
        if (color != null) {
            color.dot(0xff000000 | (int) channel.sample(curve(), at));
            color.active = !draft.locked();
        }
    }

    void commitPending() { if (pending) apply(); }
    void apply() {
        if (draft.locked()) throw new FxError(draft.layer().id(), "locked");
        int at = FxStudioScreen.parseTime(time.getValue(), pending ? stagedSeconds : ui.seconds, 0, length());
        double v = channel.parse(value.getValue().trim());
        var k = new FxCurve.Key(at, v, easing);
        FxCurve c = valid() ? curve().move(selected, k) : put(k);
        draft.setCurve(channel, c, false);
        pending = false;
        selected = c.lowerBound(at);
        seek(at);
        ui.mutated();
        ui.refresh();
    }

    private FxCurve put(FxCurve.Key key) { return curve() == null ? new FxCurve(List.of(key)) : curve().put(key); }

    void insert() {
        if (pending) { apply(); return; }
        int at = tick();
        int i = curve() == null ? 0 : curve().lowerBound(at);
        if (curve() != null && i < curve().keys().size() && curve().keys().get(i).tick() == at) {
            selectKey(i, true); return;
        }
        add(at, channel.sample(curve(), at), false);
        ui.refresh();
    }
    private void add(int at, double v, boolean drag) {
        FxCurve c = put(new FxCurve.Key(at, v, easing));
        draft.setCurve(channel, c, drag);
        selected = c.lowerBound(at);
        seek(at);
        ui.mutated();
        sync();
    }
    private void cycle() {
        commitPending();
        FxCurve.Ease[] all = FxCurve.Ease.values();
        var nextEase = all[(easing.ordinal()+1) % all.length];
        if (valid()) {
            var before = key();
            draft.setCurve(channel, curve().move(selected, new FxCurve.Key(before.tick(), before.value(), nextEase)), false);
            ui.mutated();
        }
        easing = nextEase;
        sync();
    }
    void remove() {
        if (!valid()) return;
        var keys = new ArrayList<>(curve().keys());
        keys.remove(selected);
        draft.setCurve(channel, keys.isEmpty() ? null : new FxCurve(keys), false);
        pending = false;
        selected = Math.min(selected, keys.size()-1);
        if (valid()) seek(key().tick());
        ui.mutated();
        ui.refresh();
    }
    private void jump(int direction) {
        commitPending();
        if (curve()==null) return;
        int i = valid() ? selected+direction : curve().lowerBound(tick())+(direction<0 ? -1 : 0);
        selectKey(Math.floorMod(i,curve().keys().size()), true);
    }
    private void selectKey(int index, boolean move) {
        selected = index;
        pending = false;
        if (move && valid()) seek(key().tick());
        sync();
    }
    int tint() { return valid() ? 0xff000000 | (int) key().value() : -1; }
    void tint(int rgb) {
        if (!valid()) return;
        draft.setCurve(channel, curve().move(selected, new FxCurve.Key(key().tick(), rgb & 0xffffff, key().ease())), true);
        ui.mutated();
    }
    private int px(int tick) { return left + Math.round(tick * (right-left) / (float) length()); }
    private int py(double value) {
        if (channel == FxChannel.TINT) return (top + bottom)/2;
        return bottom - (int) Math.round((value - min) / (max-min) * (bottom-top));
    }
    private int at(double x) { return Math.clamp((int) Math.round((x-left)/(right-left)*length()), 0, length()); }
    private double value(double y) {
        double v = min + (max-min)*Math.clamp((bottom-y)/(bottom-top), 0, 1);
        return Math.round(v * 1000) / 1000.0;
    }
    private int near(double x, double y) {
        if (curve() == null) return -1;
        int result = -1; double best = 49;
        var keys = curve().keys();
        for (int i = 0; i < keys.size(); i++) {
            FxCurve.Key k = keys.get(i);
            double dx = px(k.tick())-x, dy = py(k.value())-y, d = dx*dx + dy*dy;
            if (d < best) { best = d; result = i; }
        }
        return result;
    }
    boolean insideGraph(double x, double y) {
        return inside(x,y,0,ui.areaBottom(),ui.split,ui.footer-21-ui.areaBottom());
    }

    void click(double x, double y, int button) {
        commitPending();
        draft.endGesture();
        ui.unfocus();
        if (y > bottom+4 || y < top-5 || x < left-5) { seek(at(x)); return; }
        int index = near(x, y);
        if (index >= 0) {
            selectKey(index, true);
            if (button == 1 && !draft.locked()) { remove(); return; }
        } else if (button == 0 && !draft.locked()) {
            int at = at(x);
            add(at, channel == FxChannel.TINT ? channel.sample(curve(), at) : value(y), true);
        } else { seek(at(x)); return; }
        dragging = button == 0 && !draft.locked();
    }

    boolean dragging() { return dragging; }
    void drag(double x, double y) {
        if (!dragging || !valid()) return;
        List<FxCurve.Key> keys = curve().keys();
        int low = selected == 0 ? 0 : keys.get(selected-1).tick()+1;
        int high = selected+1 == keys.size() ? length() : keys.get(selected+1).tick()-1;
        int at = Math.clamp(at(x), low, high);
        double v = channel == FxChannel.TINT ? key().value() : value(y);
        draft.setCurve(channel, curve().move(selected, new FxCurve.Key(at, v, key().ease())), true);
        seek(at);
        ui.mutated();
        sync();
    }
    void release() {
        dragging = false;
        draft.endGesture();
        ui.refresh();
    }

    private static final String[] MOTIONS = {"breathe", "grow", "fade", "lift", "spin", "flash", "swing", "spectrum"};
    static String[] motions() { return MOTIONS.clone(); }

    void motion(String name) {
        FxChannel track;
        double[] v;
        switch (name) {
            case "breathe" -> { track = FxChannel.SCALE; v = new double[]{.8, 1.14, .8}; }
            case "grow" -> { track = FxChannel.SCALE; v = new double[]{0, 1.12, 1, 1}; }
            case "fade" -> { track = FxChannel.ALPHA; v = new double[]{0, 1, 1, 0}; }
            case "lift" -> { track = FxChannel.Y; v = new double[]{-1, 1, 2.5}; }
            case "spin" -> { track = FxChannel.ROLL; v = new double[]{0, 360}; }
            case "flash" -> { track = FxChannel.GLOW; v = new double[]{.28, 2.8, .5, 1.7, 0}; }
            case "swing" -> { track = FxChannel.YAW; v = new double[]{-35, 35, -35}; }
            case "spectrum" -> { track = FxChannel.TINT; v = new double[]{0xff8298, 0xffdf89, 0x65ffdc, 0x788bff, 0xff8298}; }
            default -> throw new IllegalArgumentException(name);
        }
        int span = track.duration(draft.layer().spec());
        if (span < v.length - 1) throw new FxError("life", "short_clip", ""+(v.length-1));
        var keys = new ArrayList<FxCurve.Key>();
        for (int i = 0; i < v.length; i++) {
            int at = Math.round((float) span * i / (v.length-1));
            keys.add(new FxCurve.Key(at, v[i], name.equals("spin") ? FxCurve.Ease.LINEAR : FxCurve.Ease.SMOOTH));
        }
        draft.setCurve(track, new FxCurve(keys), false);
        channel = track;
        boundLayer = draft.layer().id();
        selected = v.length > 2 ? 1 : 0;
        seek(v.length > 2 ? keys.get(1).tick() : span/2);
        ui.mutated();
    }

    void draw(GuiGraphicsExtractor g, int mx, int my) {
        var font = ui.typeface();
        int x = ui.split + 8, w = ui.width - x - 8, y = FxStudioScreen.TOP + 28;
        fieldBackground(g, time, false);
        fieldBackground(g, value, false);
        int labels = time.getX() - x - 6;
        g.text(font, fit(font, msg("keys.time").getString(), labels), x, y+row*2+4, MUTED, false);
        g.text(font, fit(font, msg(channel == FxChannel.TINT ? "keys.tint" : "keys.value").getString(), labels),
                x, valueY+4, pending ? ORANGE : MUTED, false);
        int below = y + row * 7 + 1;
        if (below+12 < ui.footer) {
            String tip = msg(channel == FxChannel.OPACITY || channel == FxChannel.WIDTH
                    ? "keys.age" : "keys.local", ui.formatTime(length())).getString();
            g.text(font, fit(font, tip, w), x, below, MUTED, false);
            if (below+28 < ui.footer) {
                Component hint=msg(pending ? "keys.pending" : "keys.mouse");
                g.text(font,fit(font,hint.getString(),w),x,below+15,pending ? ORANGE : MUTED,false);
                if (inside(mx,my,x,below+12,w,14)) g.setTooltipForNextFrame(hint,mx,my);
            }
            if (below+43 < ui.footer) {
                String range = channel == FxChannel.TINT ? "#RRGGBB" : channel.format(channel.min) + " … " + channel.format(channel.max);
                g.text(font, fit(font, range, w), x, below+30, DIM, false);
            }
        }
        drawGraph(g, mx, my);
    }
    private void drawGraph(GuiGraphicsExtractor g, int mx, int my) {
        var font = ui.typeface();
        FxCurve curve = curve();
        boolean rgb = channel == FxChannel.TINT;
        int y0 = ui.areaBottom();
        g.fill(0, y0, ui.split, ui.footer-21, 0xff0b1422);
        g.fill(0, y0, ui.split, y0+1, EDGE);
        int cursor = tick();
        String label = msg("track." + channel.id()).getString();
        if (ui.split >= 225) label += "  ·  " + msg(channel == FxChannel.OPACITY || channel == FxChannel.WIDTH
                ? "keys.age" : "keys.local", ui.formatTime(length())).getString();
        String read = ui.formatTime(cursor) + "   " + channel.format(channel.sample(curve,cursor));
        g.text(font, fit(font, label, ui.split-18-font.width(read)), 7,y0+5,TEXT,false);
        g.text(font, read, right-font.width(read),y0+5,AQUA,false);
        for (int i = 0; i <= 4; i++) {
            int x = left+(right-left)*i/4;
            g.fill(x,top,x+1,bottom+1,EDGE);
            if (i % 2 == 0) {
                String str = ui.formatTime(Math.round(i * length()/4f));
                center(g,font,str,Math.clamp(x, font.width(str)/2 + 1,ui.split-font.width(str)/2-3),bottom+5,MUTED);
            }
        }
        for (int i = 0; i <= 2; i++) {
            int y = top+(bottom-top)*i/2;
            g.fill(left,y,right,y+1,i==1 ? EDGE : 0xff1d2b40);
            if (!rgb && (i != 1 || bottom-top >= 34)) {
                String txt = FxParam.number(Math.round((max-(max-min)*i*.5)*100)/100.0);
                if (font.width(txt) < left-3) g.text(font,txt,left-font.width(txt)-3,y-3,DIM,false);
            }
        }
        int previous = py(channel.sample(curve,0));
        int stride = Math.max(1,(right-left)/210);
        for (int x = left; x < right; x+=stride) {
            int nx = Math.min(right,x+stride);
            double t = (double)(nx-left)/(right-left)*length();
            double v = channel.sample(curve,t);
            if (rgb) g.fill(x,top+1,nx,bottom,0xff000000|(int)v);
            else {
                int cy = py(v);
                g.fill(x, Math.min(previous,cy), nx, Math.max(previous,cy)+1, curve==null ? DIM : AQUA);
                if (curve != null && cy < bottom) g.fill(x,cy+1,nx,bottom+1,0x194ee8d2);
                previous=cy;
            }
        }
        int marker=px(cursor);
        g.fill(marker,top-2,marker+1,bottom+2,ORANGE);
        int hover=near(mx,my);
        if (curve != null) for (int i = 0; i < curve.keys().size(); i++) {
            var k = curve.keys().get(i);
            int x = px(k.tick()), y = py(k.value());
            int color = selected == i ? ORANGE : hover == i ? TEXT : AQUA;
            for (int dy=-4; dy<=4; dy++) {
                int dx=4-Math.abs(dy);
                g.fill(x-dx,y+dy,x+dx+1,y+dy+1,BASE);
                if (dx>0) g.fill(x-dx+1,y+dy,x+dx,y+dy+1,color);
            }
        }
        if (insideGraph(mx,my) && !dragging) {
            if (hover>=0) {
                var k=curve.keys().get(hover);
                g.setTooltipForNextFrame(Component.literal(ui.formatTime(k.tick())+"   "+channel.format(k.value())+"   ")
                        .append(msg("ease."+k.ease().id())),mx,my);
            } else if (my>=top-3 && my<=bottom+3) {
                double n = rgb ? channel.sample(curve,at(mx)) : value(my);
                g.setTooltipForNextFrame(Component.literal(ui.formatTime(at(mx))+"   "+channel.format(n))
                        .append("\n").append(msg("keys.mouse")),mx,my);
            }
        }
    }
}
