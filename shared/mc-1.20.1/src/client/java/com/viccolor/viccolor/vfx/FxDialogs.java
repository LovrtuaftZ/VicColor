// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.Util;
import net.minecraft.util.Mth;

/** Small local dialogs keep the studio scene and its playhead alive. */
final class FxDialogs {
    enum Mode { NONE, LIBRARY, SAVE, REPLACE, LAYERS, ADD, QUIT, NEW, TRACKS, MOTIONS, TOOLS,
        INSERT, DRAFTS, SEEK, COMPARE, GROUP }
    private final FxStudioScreen ui;
    private final FxDraft draft;
    private final FxLibrary library = FxLibrary.local();
    private Mode mode = Mode.NONE;
    private List<String> names = List.of(), matches = List.of();
    private final List<Action> entries = new java.util.ArrayList<>();
    private Action earlier, later;
    private String query = "";
    private boolean examples;
    private String series = "", range = "";
    private int firstRow;
    private String input, revision, pinned;
    private String spacing = "5t";
    private List<FxRecovery.Item> backups = List.of();
    private List<String> comparison = List.of();
    private boolean append;
    private boolean quitAfterSave;
    private int page, pages, x, y, w, h;
    private EditBox box;
    private Component problem;
    private static final int[] DOTS = {0xff74d9ff, 0xffb999ff, 0xffffa859, 0xff67efd2, 0xff6a97ff,
            0xff53eee3, 0xffff86b0, 0xffbfabff, 0xffffca83, 0xff95b6ff};

    FxDialogs(FxStudioScreen ui) { this.ui = ui; this.draft = ui.draft; }
    boolean active() { return mode != Mode.NONE; }

    void open(Mode mode) {
        problem = null;
        if (mode == Mode.LIBRARY || mode == Mode.INSERT) {
            names = library.names();
            examples = mode == Mode.INSERT || names.size() == FxLibrary.BUILTINS.size();
            query = series = range = "";
        }
        if (mode == Mode.INSERT) {
            ui.seek(ui.tickAt());
            append = false;
        }
        if (mode == Mode.SEEK) input = ui.formatTime(ui.tickAt());
        if (mode == Mode.GROUP) {
            ui.seek(ui.tickAt());
            ui.arrange.prepareSelection();
        }
        if (mode == Mode.DRAFTS) backups = ui.recovery.list();
        if (mode == Mode.COMPARE) comparison = compare();
        if (mode == Mode.TOOLS) {
            backups = ui.recovery.list();
            pinned = draft.saved()==null ? msg("ui.unsaved_id").getString() : draft.saved().document().digest().substring(0,12);
        }
        if (mode == Mode.SAVE) {
            quitAfterSave = this.mode == Mode.QUIT;
            String id = draft.project().id();
            input = FxLibrary.BUILTINS.contains(id) ? "local:" + id.substring(id.indexOf(':') + 1) : id;
            revision = null;
        }
        if (mode == Mode.LAYERS) input = FxParam.time(draft.layer().start());
        page = 0;
        this.mode = mode;
        ui.refresh();
    }

    void problem(Component text) { problem = text; }
    void close() { open(Mode.NONE); }

    void build() {
        boolean catalog = examples && (mode == Mode.LIBRARY || mode == Mode.INSERT);
        w = Math.min(catalog ? 506 : 300, ui.width - 20);
        h = switch (mode) {
            case LIBRARY, INSERT, DRAFTS, COMPARE -> Math.min(ui.height - 16, catalog ? 310 : 246);
            case TRACKS -> 214;
            case GROUP -> 224;
            case TOOLS -> 192;
            case MOTIONS -> 166;
            case LAYERS -> 177;
            case NEW, ADD -> 178;
            case SAVE, REPLACE -> 124;
            default -> 112;
        };
        x = (ui.width - w) / 2;
        y = (ui.height - h) / 2;
        ui.action(x + w - 24, y + 5, 18, 16, "×", this::close).flat();
        int left = x + 12, bottom = y + h - 28, half = (w - 28) / 2;
        box = null;
        switch (mode) {
            case LIBRARY, INSERT -> library(left, bottom);
            case GROUP -> group(left,half);
            case SEEK -> {
                box = ui.box(left, y+39, w-24, input, msg("keys.time"));
                box.setResponder(v -> { input = v; problem = null; });
                ui.action(left, bottom, half, 18, msg("ui.cancel"), this::close);
                ui.action(left+half+4, bottom, half, 18, msg("ui.goto"), this::go).primary();
            }
            case TRACKS -> {
                int i = 0;
                for (FxChannel c : FxChannel.forSpec(draft.layer().spec())) {
                    int cell = i++;
                    Action b = ui.action(left + cell%2*(half+4),y+29+cell/2*21,half,18,
                            msg("track."+c.id()), () -> { ui.keys.select(c); close(); })
                            .selected(() -> c == ui.keys.channel());
                    if (draft.layer().curves().containsKey(c.id())) b.dot(AQUA);
                    b.hint(msg(c == FxChannel.OPACITY || c == FxChannel.WIDTH ? "keys.age" : "keys.local",
                            ui.formatTime(c.duration(draft.layer().spec()))));
                }
            }
            case MOTIONS -> {
                int i = 0;
                for (String id : FxKeyEditor.motions()) {
                    int cell = i++;
                    ui.action(left + cell%2*(half+4),y+30+cell/2*21,half,18,msg("motion."+id),
                            () -> { ui.keys.motion(id); close(); }).hint(msg("keys.motion_hint"))
                            .active = !draft.locked() && (!id.equals("flash") || FxChannel.GLOW.available(draft.layer().spec()));
                }
            }
            case TOOLS -> {
                ui.action(left,y+29,half,19,msg("arr.merge"),() -> open(Mode.INSERT)).hint(msg("arr.merge_hint"));
                ui.action(left+half+4,y+29,half,19,msg("ui.goto"),() -> open(Mode.SEEK));
                ui.action(left,y+52,half,19,msg("ui.drafts",backups.size()),() -> open(Mode.DRAFTS));
                ui.action(left+half+4,y+52,half,19,msg("ui.compare"),() -> open(Mode.COMPARE));
                ui.action(left,y+75,half,19,msg(ui.linkedPreset()?"ui.copy":"ui.export"),ui::exportPreset)
                        .hint(msg(ui.linkedPreset()?"ui.copy_hint":"ui.export_hint"));
                ui.action(left+half+4,y+75,half,19,msg("ui.folder"),this::folder);
                ui.action(left,bottom,w-24,18,msg("ui.done"),this::close);
            }
            case DRAFTS -> drafts(left, bottom);
            case COMPARE -> navigation(left,bottom,Math.max(1,(h-76)/14),comparison.size());
            case SAVE -> {
                box = ui.box(left, y + 45, w - 24, input, msg("ui.project_id"));
                box.setMaxLength(81);
                box.setResponder(value -> { input = value; problem = null; });
                ui.action(left, bottom, half, 18, msg("ui.cancel"), this::close);
                ui.action(left + half + 4, bottom, half, 18, msg("ui.save"), this::save).primary();
            }
            case REPLACE -> {
                ui.action(left, bottom, half, 18, msg("ui.cancel"), () -> {
                    revision = null;
                    mode = Mode.SAVE;
                    ui.refresh();
                });
                ui.action(left + half + 4, bottom, half, 18, msg("ui.replace"), this::save).primary();
            }
            case QUIT -> {
                ui.action(left, bottom, half, 18, msg("ui.discard"), ui::discard);
                ui.action(left + half + 4, bottom, half, 18, msg("ui.save"), () -> open(Mode.SAVE)).primary();
            }
            case ADD, NEW -> {
                int i = 0;
                for (FxTemplate type : FxTemplate.values()) {
                    int b = i++;
                    ui.action(left + b % 2 * (half + 4), y + 32 + b / 2 * 22, half, 19,
                            msg("type." + type.id()), () -> {
                                if (mode == Mode.ADD) {
                                    draft.add(type);
                                    ui.changed(false);
                                } else ui.load(new FxDocument(FxProject.single(FxSpec.of(type, ""))), null);
                                close();
                            }).dot(DOTS[b]).hint(msg("ui.new", msg("type." + type.id())));
                }
            }
            case LAYERS -> {
                int n = draft.project().layers().size();
                ui.action(left, y + 30, 22, 18, "<", () -> select(-1)).active = n > 1;
                ui.action(x + w - 34, y + 30, 22, 18, ">", () -> select(1)).active = n > 1;
                box = ui.box(x + w - 92, y + 55, 80, input, msg("ui.delay"));
                box.setResponder(value -> { input = value; problem = null; });
                box.active = !draft.locked();
                box.setEditable(box.active);
                int third = (w - 32) / 3;
                ui.action(left, y + 82, third, 18, msg("ui.earlier"), () -> move(-1)).active = !draft.locked() && draft.index() > 0;
                ui.action(left + third + 4, y + 82, third, 18, msg("ui.later"), () -> move(1)).active = !draft.locked() && draft.index() < n - 1;
                ui.action(left + (third + 4) * 2, y + 82, third, 18, msg("ui.remove"), () -> {
                    draft.remove(); ui.changed(false); close();
                }).active = !draft.locked() && n > 1;
                ui.action(left, bottom, half, 18, msg("ui.add"), () -> { updateDelay(); open(Mode.ADD); });
                ui.action(left + half + 4, bottom, half, 18, msg("ui.done"), this::commitDelay).primary();
            }
            default -> {}
        }
    }

    private void select(int delta) {
        updateDelay();
        draft.select(draft.index() + delta);
        input = FxParam.time(draft.layer().start());
        ui.changed(false);
        problem = null;
        ui.refresh();
    }

    private void updateDelay() {
        int delay = FxParam.ticks("start", input, 0, FxTemplate.MAX_DURATION);
        if (delay != draft.layer().start()) { draft.delay(delay); ui.changed(false); }
    }

    private void commitDelay() { updateDelay(); close(); }

    private void group(int left, int half) {
        var layers = draft.project().layers();
        for (int i=0; i<layers.size(); i++) {
            FxLayer layer=layers.get(i);
            boolean locked=draft.document().locked(layer.id());
            String text = (draft.index()==i ? "› " : "") + draft.document().title(layer.id());
            var label=ui.action(left+i%2*(half+4),y+25+i/2*17,half,15,text,() -> {
                ui.arrange.toggle(layer);
                problem=null;
            }).selected(() -> ui.arrange.selected(layer)).dot(locked?ORANGE:0xff000000 | FxParam.argb(layer.spec().get("color")));
            label.active=!locked;
            label.hint(locked ? msg("error.locked") : Component.literal(layer.id()+"   "+ui.formatTime(layer.start())+" → "+ui.formatTime(layer.end())));
        }
        int row=y+129;
        ui.action(left,row,44,16,msg("group.all"),() -> { ui.arrange.selectAll(true); problem=null; });
        ui.action(left+47,row,44,16,msg("group.none"),() -> { ui.arrange.selectAll(false); problem=null; });
        box=ui.box(x+w-72,row,60,spacing,msg("group.delay"));
        box.setMaxLength(18);
        box.setResponder(text -> { spacing=text; problem=null; });
        int third=(w-30)/3;
        for (var op : FxOrchestration.Action.values()) {
            int k=op.ordinal();
            String name=op.name().toLowerCase(Locale.ROOT);
            ui.action(left+k%3*(third+3),y+149+k/3*19,third,17,msg("group."+name),() -> {
                int delay = op==FxOrchestration.Action.STAGGER || op==FxOrchestration.Action.SERIES
                        ? FxStudioScreen.parseTime(spacing,ui.seconds,0,FxTemplate.MAX_DURATION) : 0;
                ui.arrange.batch(op,delay);
                close();
                ui.openArrangement();
            }).hint(msg("group."+name+"_hint",draft.document().title(draft.layer().id()),msg("track."+ui.keys.channel().id())));
        }
        ui.action(left,y+201,w-24,17,msg("ui.done"),() -> { close(); ui.openArrangement(); });
    }

    private void move(int delta) {
        updateDelay();
        draft.move(delta);
        ui.changed(false);
        ui.refresh();
    }

    private void library(int left, int bottom) {
        int count = names.size() - FxLibrary.BUILTINS.size();
        ui.action(x+w-176,y+5,75,16,msg("ui.mine", count),() -> shelf(false))
                .selected(() -> !examples).flat();
        ui.action(x+w-98,y+5,71,16,msg("ui.examples", FxLibrary.BUILTINS.size()),() -> shelf(true))
                .selected(() -> examples).flat();
        int searchWidth = w-24;
        firstRow = y+49;
        if (examples) {
            int rangeWidth = w < 392 ? 32 : 44;
            searchWidth -= (FxLibrary.RANGES.size()+1)*rangeWidth+4;
            for (int i=0; i<=FxLibrary.RANGES.size(); i++) {
                String key = i == 0 ? "" : FxLibrary.RANGES.get(i-1);
                ui.action(left+searchWidth+4+i*rangeWidth, y+26, rangeWidth-1, 18,
                        msg(key.isEmpty() ? "range.all" : "range."+key), () -> select(series, key))
                        .selected(() -> key.equals(range)).flat();
            }
            int columns = w < 440 ? 4 : 6;
            int cell = (w-24)/columns;
            for (int i=0; i<=FxLibrary.SERIES.size(); i++) {
                String key = i == 0 ? "" : FxLibrary.SERIES.get(i-1);
                ui.action(left+i%columns*cell, y+48+i/columns*20, cell-2, 18,
                        msg(key.isEmpty() ? "series.all" : "series."+key), () -> select(key, range))
                        .selected(() -> key.equals(series));
            }
            firstRow += 20*(1+FxLibrary.SERIES.size()/columns)+1;
        }
        Component hint = msg(examples ? "ui.find_example" : "ui.search");
        box = ui.box(left, y+27, searchWidth, query, hint);
        box.setHint(hint);
        box.setMaxLength(96);
        box.setResponder(value -> { query = value; page = 0; problem = null; filterLibrary(); });
        entries.clear();
        int available = bottom - 21 - firstRow;
        int columns = !examples ? 1 : w >= 440 && available >= 148 ? 4 : 2;
        int rows = columns == 4 ? 2 : Math.max(1, available / (examples ? 40 : 21));
        int stride = (w-24)/columns;
        int step = examples ? available/rows : 21;
        for (int i = 0; i < rows*columns; i++) {
            int slot = i;
            entries.add(ui.action(left+i%columns*stride, firstRow+i/columns*step, stride-(examples ? 3 : 0),
                    step-2, "", () -> choose(matches.get(page*entries.size()+slot))));
        }
        earlier = ui.action(left, bottom, 23, 18, "<", () -> page(-1));
        later = ui.action(left+73, bottom, 23, 18, ">", () -> page(1));
        filterLibrary();
        if (mode==Mode.INSERT) {
            ui.action(x+w-174,bottom,162,18,append ? msg("arr.append") : msg("arr.insert",ui.formatTime(ui.tickAt())),
                    () -> { append = !append; ui.refresh(); }).selected(() -> append);
        } else {
            ui.action(left+100, bottom, Math.min(108, w-253), 18, msg("stage.title"), ui::rehearse)
                    .hint(msg("stage.help")).primary();
            ui.action(x+w-137,bottom,125,18,msg("ui.folder"),this::folder);
        }
    }

    private void shelf(boolean examples) {
        this.examples = examples;
        query = series = range = "";
        page = 0;
        problem = null;
        ui.refresh();
    }

    private void select(String series, String range) {
        this.series = series;
        this.range = range;
        page = 0;
        problem = null;
        filterLibrary();
    }

    private boolean matches(String id, String term) {
        var item = FxLibrary.builtin(id);
        if (!examples) return item == null && id.toLowerCase(Locale.ROOT).contains(term);
        if (item == null || !series.isEmpty() && !series.equals(item.series())
                || !range.isEmpty() && !range.equals(item.range())) return false;
        return term.isEmpty() || id.contains(term) || item.series().contains(term) || item.range().contains(term)
                || msg(item.titleKey()).getString().toLowerCase(Locale.ROOT).contains(term)
                || msg(item.seriesKey()).getString().toLowerCase(Locale.ROOT).contains(term)
                || msg(item.rangeKey()).getString().toLowerCase(Locale.ROOT).contains(term);
    }

    // Reuse a fixed page of widgets so typing never moves the caret or reopens files.
    private void filterLibrary() {
        String q = query.strip().toLowerCase(Locale.ROOT);
        matches = names.stream().filter(id -> matches(id, q)).toList();
        int visible = entries.size();
        pages = Math.max(1, (matches.size()+visible-1)/visible);
        page = Mth.clamp(page, 0, pages-1);
        earlier.active = page > 0;
        later.active = page+1 < pages;
        for (int row=0; row<visible; row++) {
            int i = page*visible+row;
            Action entry = entries.get(row);
            entry.active = entry.visible = i < matches.size();
            if (!entry.active) continue;
            String id = matches.get(i);
            var item = FxLibrary.builtin(id);
            if (item == null) {
                entry.setMessage(Component.literal(id));
                entry.dot(AQUA).hint(Component.literal(id));
            } else {
                var label = msg(item.titleKey()).append("  ·  ").append(msg(item.rangeKey()))
                        .append("  ·  ").append(msg("ui.layer_count", item.layers())).append("  ·  ").append(id);
                entry.setMessage(label);
                boolean exceeds = mode == Mode.INSERT && item.layers() + draft.project().layers().size() > FxTemplate.MAX_LAYERS;
                entry.project(item).dot(exceeds ? ORANGE : DOTS[FxLibrary.SERIES.indexOf(item.series()) % DOTS.length])
                        .hint(msg(item.seriesKey()).append("  /  ").append(msg(item.titleKey()))
                                .append("\n").append(msg("usage."+item.name())).append("\n" + id));
            }
        }
    }

    private void choose(String id) {
        FxLibrary.Entry entry = library.open(id);
        if (mode == Mode.INSERT) {
            int free = FxTemplate.MAX_LAYERS - draft.project().layers().size();
            int required = entry.document().project().layers().size();
            if (required > free) {
                problem = msg("ui.layer_space", free, required);
                return;
            }
            int at = append ? draft.project().duration() : ui.tickAt();
            draft.insert(entry.document(), at);
            ui.seek(at);
            ui.changed(true);
            close();
            ui.showArrangement();
            return;
        }
        ui.load(entry.document(), entry);
        close();
    }

    private void folder() {
        var path = com.viccolor.viccolor.platform.VicColorPaths.configDir().resolve("projects");
        try {
            java.nio.file.Files.createDirectories(path);
            Util.getPlatform().openFile(path.toFile());
        } catch (java.io.IOException e) { problem = msg("error.write"); }
    }

    private void navigation(int left, int bottom, int visible, int count) {
        pages = Math.max(1, (count+visible-1)/visible);
        page = Mth.clamp(page,0,pages-1);
        ui.action(left,bottom,23,18,"<",() -> page(-1)).active = page>0;
        ui.action(left+73,bottom,23,18,">",() -> page(1)).active = page+1<pages;
        ui.action(x+w-120,bottom,108,18,msg("ui.cancel"),this::close);
    }

    private void drafts(int left, int bottom) {
        int visible = Math.max(1,(h-78)/21);
        navigation(left,bottom,visible,backups.size());
        var date = java.time.format.DateTimeFormatter.ofPattern("MM-dd  HH:mm:ss").withZone(java.time.ZoneId.systemDefault());
        for (int i=page*visible; i<Math.min(backups.size(),(page+1)*visible); i++) {
            var item=backups.get(i);
            String name=date.format(java.time.Instant.ofEpochMilli(item.timestamp()));
            try {
                var backup=ui.recovery.read(item.file());
                String label=name+"    "+backup.doc().project().id()+"    "+ui.formatTime(backup.tick());
                ui.action(left,y+28+(i-page*visible)*21,w-24,19,label,() -> { ui.restore(backup); close(); })
                        .dot(AQUA).hint(msg("ui.restore_hint"));
            } catch (FxError invalid) {
                ui.action(left,y+28+(i-page*visible)*21,w-24,19,name+"   "+FxText.error(invalid).getString(),() -> {}).active=false;
            }
        }
    }

    private List<String> compare() {
        FxDocument before=draft.baseline(), after=draft.document();
        var result=new java.util.ArrayList<String>();
        var old=before.project().layers();
        var layers=after.project().layers();
        for(int i=0;i<layers.size();i++) {
            var l=layers.get(i);
            var o=old.stream().filter(b -> b.id().equals(l.id())).findFirst().orElse(null);
            String name=after.title(l.id());
            if(o==null) { result.add("+  "+name); continue; }
            if(old.indexOf(o)!=i) result.add(name+"   #"+(old.indexOf(o)+1)+" → #"+(i+1));
            if(!name.equals(before.title(l.id()))) result.add(before.title(l.id())+" → "+name);
            if(before.locked(l.id())!=after.locked(l.id())) result.add(name+"   "+msg(after.locked(l.id())?"arr.lock":"arr.unlock").getString());
            if(o.start()!=l.start() || !o.repeat().equals(l.repeat()))
                result.add(name+"   "+o.start()+"t ×"+o.repeat().plays()+" +"+o.repeat().gap()+"t → "+l.start()+"t ×"+l.repeat().plays()+" +"+l.repeat().gap()+"t");
            if(o.spec().template()!=l.spec().template()) result.add(name+"   "+o.spec().template().id()+" → "+l.spec().template().id());
            l.spec().values().forEach((k,v) -> {
                if (!v.equals(o.spec().get(k))) result.add(name+"   "+msg("param."+k).getString()+"   "+o.spec().get(k)+" → "+v);
            });
            for(var c:FxChannel.values()) {
                var a=o.curves().get(c.id()); var b=l.curves().get(c.id());
                if(!java.util.Objects.equals(a,b)) result.add(name+"   "+msg("track."+c.id()).getString()+"   "
                        +msg("keys.changed", a==null?0:a.keys().size(), b==null?0:b.keys().size()).getString());
            }
        }
        for(var l:old) if(layers.stream().noneMatch(it -> it.id().equals(l.id()))) result.add("−  "+before.title(l.id()));
        if(result.isEmpty()) result.add(msg("ui.same").getString());
        return List.copyOf(result);
    }

    private void go() {
        ui.seek(FxStudioScreen.parseTime(input,ui.seconds,0,draft.project().duration()));
        close();
    }

    void page(int delta) {
        if (mode == Mode.LIBRARY || mode == Mode.INSERT) {
            page += delta;
            problem = null;
            filterLibrary();
            return;
        }
        if (mode != Mode.DRAFTS && mode != Mode.COMPARE) return;
        page = Mth.clamp(page + delta, 0, pages - 1);
        problem = null;
        ui.refresh();
    }

    private void save() {
        try {
            draft.save(library, input, revision);
        } catch (FxError error) {
            if (!error.code().equals("exists")) throw error;
            revision = library.open(input).revision();
            mode = Mode.REPLACE;
            problem = null;
            ui.refresh();
            return;
        }
        ui.recovery.clear();
        if (quitAfterSave) { ui.exit(); return; }
        ui.changed(false);
        close();
        ui.notice(msg("ui.saved", input), AQUA);
    }

    void enter() {
        if (mode == Mode.SAVE) save();
        else if (mode == Mode.LAYERS) commitDelay();
        else if (mode == Mode.SEEK) go();
        else if ((mode == Mode.INSERT || mode == Mode.LIBRARY) && ui.getFocused() == box && matches.size()==1)
            choose(matches.get(0));
    }

    void draw(GuiGraphics g, int mx, int my) {
        var font = ui.typeface();
        g.fill(0, 0, ui.width, ui.height, 0xbb050911);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, EDGE);
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x, y, x + w, y + 1, AQUA);
        g.drawString(font, msg("dialog." + mode.name().toLowerCase(Locale.ROOT)), x + 12, y + 10, TEXT, false);
        if (box != null) fieldBackground(g, box, problem != null);
        switch (mode) {
            case LIBRARY, INSERT, DRAFTS, COMPARE -> {
                center(g, font, (page + 1) + "/" + pages, x + 60, y + h - 23, MUTED);
                if ((mode==Mode.LIBRARY || mode==Mode.INSERT) && matches.isEmpty())
                    g.drawString(font,msg(!examples && query.isBlank() ? "ui.empty_library" : "ui.no_result"),x+12,firstRow+6,MUTED,false);
                if (mode==Mode.DRAFTS && backups.isEmpty()) g.drawString(font,msg("ui.no_draft"),x+12,y+32,MUTED,false);
                if (mode==Mode.COMPARE) {
                    int visible=Math.max(1,(h-76)/14);
                    for(int i=page*visible;i<Math.min((page+1)*visible,comparison.size());i++) {
                        int yy=y+30+(i-page*visible)*14;
                        String text=comparison.get(i);
                        g.drawString(font,fit(font,text,w-24),x+12,yy,TEXT,false);
                        if (inside(mx,my,x+10,yy-1,w-20,12)) ui.tooltip(Component.literal(text));
                    }
                }
            }
            case GROUP -> {
                String count=msg("group.status",ui.arrange.selectedCount(),ui.formatTime(ui.tickAt())).getString();
                g.drawString(font,fit(font,count,w-152),x+120,y+10,AQUA,false);
                g.drawString(font,fit(font,msg("group.delay").getString(),92),x+124,y+133,MUTED,false);
                if (problem==null) g.drawString(font,fit(font,msg("group.tip").getString(),w-24),x+12,y+188,MUTED,false);
            }
            case TOOLS -> {
                g.drawString(font,fit(font,msg("ui.export_hint").getString(),w-24),x+12,y+105,MUTED,false);
                g.drawString(font,fit(font,msg("ui.file_info",draft.project().layers().size(),draft.project().duration(),
                        draft.project().peak()).getString(),w-24),x+12,y+120,AQUA,false);
                g.drawString(font, fit(font,draft.project().id()+"   "+pinned,w-24),x+12,y+135,MUTED,false);
            }
            case MOTIONS -> g.drawString(font,fit(font,msg("keys.motion_hint").getString(),w-24),x+12,y+121,MUTED,false);
            case SAVE -> g.drawString(font, msg("ui.project_id"), x + 12, y + 30, MUTED, false);
            case REPLACE -> {
                g.drawString(font, fit(font, input, w - 24), x + 12, y + 32, AQUA, false);
                g.drawString(font, msg("ui.confirm"), x + 12, y + 49, MUTED, false);
            }
            case QUIT -> g.drawString(font, msg("ui.unsaved"), x + 12, y + 35, MUTED, false);
            case LAYERS -> {
                String label = (draft.index() + 1) + "/" + draft.project().layers().size() + "   " + draft.layer().id();
                center(g, font, fit(font, label, w - 80), x + w / 2, y + 35, AQUA);
                g.drawString(font, msg("ui.delay"), x + 12, y + 59, MUTED, false);
                g.drawString(font, msg("ui.layer_info", draft.layer().spec().duration(), draft.layer().curves().size()),
                        x + 12, y + 109, MUTED, false);
            }
            default -> {}
        }
        if (problem != null) {
            int errorY = mode == Mode.GROUP ? y+188 : y+h-43;
            g.drawString(font, fit(font, problem.getString(), w - 24), x + 12, errorY, ERROR, false);
            if (my > errorY-4 && my < errorY+13) ui.tooltip(problem);
        }
    }
}
