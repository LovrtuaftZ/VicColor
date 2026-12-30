// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Local editing session. Invalid input remains editable but cannot change the valid playback plan. */
final class FxDraft {
    private static final int HISTORY = 48;
    // All undo entries from one open document share its latest confirmed on-disk revision.
    private static final class Origin {
        FxDocument baseline;
        boolean recovered;
        FxLibrary.Entry saved;
        Origin(FxDocument doc, FxLibrary.Entry saved) { this.baseline = doc; this.saved = saved; }
    }

    private record State(FxDocument document, int layer, Origin origin) {}
    private final Deque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private final Map<String, String> inputs = new LinkedHashMap<>();
    private State state;
    private FxScene scene;
    private FxError error;
    private boolean resume;
    private String mergeKey;
    private final java.util.Set<String> hidden = new java.util.HashSet<>();
    private String solo;
    private long generation;

    FxDraft(FxDocument document, FxLibrary.Entry saved) {
        validateTargets(document);
        apply(new State(document, 0, new Origin(saved == null ? document : saved.document(), saved)), true);
    }

    FxProject project() { return state.document.project(); }
    FxDocument document() { return state.document; }
    FxLayer layer() { return project().layers().get(state.layer); }
    int index() { return state.layer; }
    FxTemplate template() { return layer().spec().template(); }
    String input(String key) {
        if (FxBurstReach.KEY.equals(key) && !inputs.containsKey(key)) return FxBurstReach.value(layer().spec());
        return inputs.get(key);
    }
    Map<String, String> invalidInputs() { return error == null ? Map.of() : Map.copyOf(inputs); }
    void recover(FxRecovery.Snapshot s) {
        recover(s.doc(), s.layer(), s.tick(), s.revision(), s.baseline());
        if (!s.input().isEmpty() && !locked()) {
            inputs.putAll(s.input());
            try {
                fromInputs();
                error = new FxError("draft", "incomplete");
            } catch (FxError invalid) { error = invalid; }
        }
    }
    String condition(String key) { return template().condition(key, inputs); }
    FxError error() { return error; }
    FxScene scene() { return scene; }
    FxClock clock() { return scene.clock; }
    boolean canUndo() { return !undo.isEmpty() || error != null; }
    boolean canRedo() { return !redo.isEmpty() && error == null; }
    boolean dirty() { return error != null || state.origin.recovered || !document().sameContent(state.origin.baseline); }
    long generation() { return generation; }
    FxDocument baseline() { return state.origin.baseline; }
    FxLibrary.Entry saved() { return state.origin.saved; }
    boolean locked() { return document().locked(layer().id()); }
    boolean hidden(String id) { return hidden.contains(id); }
    boolean solo(String id) { return id.equals(solo); }

    private void masks() {
        int mask = 0;
        for (int i = 0; i < project().layers().size(); i++) {
            String id = project().layers().get(i).id();
            if (solo == null ? !hidden.contains(id) : id.equals(solo)) mask |= 1 << i;
        }
        scene.visibility(mask);
    }

    void solo() { solo = solo(layer().id()) ? null : layer().id(); masks(); }
    void mute() {
        String id = layer().id();
        solo = null;
        if (!hidden.remove(id)) hidden.add(id);
        masks();
    }

    void lock() {
        check();
        commit(document().lock(layer().id(), !locked()), index(), null);
    }

    private void writable() {
        check();
        if (locked()) throw new FxError(layer().id(), "locked");
    }

    private void apply(State next, boolean restart) {
        double now = FxScene.localTime();
        FxProject project = next.document.project();
        if (!project.id().equals(next.origin.baseline.project().id())) {
            project = project.named(next.origin.baseline.project().id());
            next = new State(next.document.edit(project), next.layer, next.origin);
        }
        if (error != null && resume) clock().pause(now, false);
        FxClock clock;
        if (scene == null) {
            clock = new FxClock(project.duration(), now, 0, false);
            clock.loop(now, true);
        } else {
            clock = scene.clock;
            clock.resize(now, project.duration());
            if (restart) {
                clock.seek(now, 0);
                clock.pause(now, false);
            }
        }
        boolean world = scene != null && scene.inWorld;
        scene = new FxScene(project, clock, scene == null ? Vec3.ZERO : scene.anchor, true, scene);
        scene.inWorld = world;
        if (state == null || state.origin != next.origin) { hidden.clear(); solo = null; }
        if (solo != null && project.layers().stream().noneMatch(l -> l.id().equals(solo))) solo = null;
        hidden.removeIf(id -> scene.project.layers().stream().noneMatch(l -> l.id().equals(id)));
        state = next;
        generation++;
        masks();
        error = null;
        resume = false;
        if (restart || mergeKey == null) refresh();
    }

    private void refresh() {
        inputs.clear();
        inputs.putAll(layer().spec().values());
    }

    void endGesture() { mergeKey = null; }

    private void remember(String key) {
        if (key == null || !key.equals(mergeKey)) {
            undo.addLast(state);
            if (undo.size() > HISTORY) undo.removeFirst();
        }
        mergeKey = key;
        redo.clear();
    }

    private FxProject fromInputs() {
        if (template() == FxTemplate.BURST) FxBurstReach.resolve(inputs);
        Map<String, String> active = new LinkedHashMap<>();
        inputs.forEach((k, v) -> {
            if (!FxBurstReach.KEY.equals(k) && condition(k).isEmpty()) active.put(k, v);
        });
        FxSpec spec = FxSpec.of(template(), active, project().seed());
        if (template() == FxTemplate.TRAIL) validateTarget(spec.get("target"));
        return project().replace(index(), layer().withSpec(spec));
    }

    boolean edit(String key, String value) {
        if (locked() || !condition(key).isEmpty()) return false;
        if (FxBurstReach.KEY.equals(key) && template() != FxTemplate.BURST) return false;
        if ("radius".equals(key) || "speed".equals(key)) inputs.remove(FxBurstReach.KEY);
        inputs.put(key, value);
        generation++;
        try {
            FxProject project = fromInputs();
            if (!project.equals(project())) {
                remember(key);
                apply(new State(document().edit(project), index(), state.origin), false);
            } else if (error != null) {
                if (resume) clock().pause(FxScene.localTime(), false);
                error = null;
                resume = false;
            }
            return true;
        } catch (FxError invalid) {
            if (error == null) {
                resume = !clock().paused();
                clock().pause(FxScene.localTime(), true);
            }
            error = invalid;
            return false;
        }
    }

    private static void validateTargets(FxDocument document) {
        for (FxLayer layer : document.project().layers()) {
            if (layer.spec().template() == FxTemplate.TRAIL) validateTarget(layer.spec().get("target"));
        }
    }

    private static void validateTarget(String value) {
        try {
            StringReader reader = new StringReader(value);
            EntityArgument.entity().parse(reader);
            if (reader.canRead()) throw new FxError("target", "target");
        } catch (CommandSyntaxException e) { throw new FxError("target", "target"); }
    }

    void resetInvalid() {
        generation++;
        if (error != null && resume) clock().pause(FxScene.localTime(), false);
        error = null;
        resume = false;
        endGesture();
        refresh();
    }

    void undo() {
        if (error != null) { resetInvalid(); return; }
        if (undo.isEmpty()) return;
        redo.addLast(state);
        endGesture();
        apply(undo.removeLast(), false);
    }

    void redo() {
        if (!canRedo()) return;
        undo.addLast(state);
        endGesture();
        apply(redo.removeLast(), false);
    }

    void load(FxDocument document, FxLibrary.Entry saved) {
        check();
        validateTargets(document);
        remember(null);
        apply(new State(document, 0, new Origin(document, saved)), true);
    }

    void select(int index) {
        check();
        endGesture();
        state = new State(document(), Math.floorMod(index, project().layers().size()), state.origin);
        refresh();
    }

    void add(FxTemplate type) {
        check();
        var list = new ArrayList<>(project().layers());
        int n = 1;
        var ids = list.stream().map(FxLayer::id).toList();
        while (ids.contains(type.id() + n)) n++;
        list.add(new FxLayer(type.id() + n, 0, FxSpec.of(type, Map.of(), project().seed()), Map.of()));
        change(new FxProject(project().id(), project().seed(), list), list.size() - 1);
    }

    void remove() {
        writable();
        var list = new ArrayList<>(project().layers());
        if (list.size() == 1) return;
        list.remove(index());
        change(new FxProject(project().id(), project().seed(), list), Math.min(index(), list.size() - 1));
    }

    void move(int direction) {
        writable();
        var list = new ArrayList<>(project().layers());
        int destination = index() + direction;
        if (destination < 0 || destination >= list.size()) return;
        list.add(destination, list.remove(index()));
        change(new FxProject(project().id(), project().seed(), list), destination);
    }

    void delay(int ticks) {
        writable();
        change(project().replace(index(), layer().at(ticks)), index());
    }

    private void change(FxProject project, int index) {
        commit(document().edit(project), index, null);
    }

    private void commit(FxDocument next, int index, String gesture) {
        if (index == index() && document().sameContent(next)) return;
        remember(gesture);
        apply(new State(next, index, state.origin), false);
    }

    void replace(FxLayer layer, String gesture) {
        writable();
        FxProject next = project().replace(index(), layer);
        commit(document().edit(next), index(), gesture);
        refresh();
    }

    void duplicate() {
        check();
        String key = layer().id();
        String base = key.substring(0, Math.min(42, key.length()));
        var names = project().layers().stream().map(FxLayer::id).toList();
        int n = 2;
        while (names.contains(base + "_" + n)) n++;
        String copy = base + "_" + n;
        var layers = new ArrayList<>(project().layers());
        layers.add(index() + 1, layer().named(copy));
        FxDocument next = document().edit(new FxProject(project().id(), project().seed(), layers), key, copy);
        if (next.locked(copy)) next = next.lock(copy, false);
        String name = document().title(key);
        if (!name.equals(key) && name.length() <= 43) next = next.title(copy, name + " " + n);
        commit(next, index() + 1, null);
    }

    void insert(FxDocument source, int at) {
        check();
        validateTargets(source);
        FxDocument next = document().insert(source, at);
        next.saveText();
        commit(next, project().layers().size(), null);
    }

    void arrange(String title, int delay, int life, int plays, int gap) {
        writable();
        // Validate as one new clip, without passing through an invalid intermediate length.
        FxLayer neutral = new FxLayer(layer().id(), 0, layer().spec(), layer().curves(), FxRepeat.ONCE);
        FxLayer resized = neutral.stretch(life);
        FxLayer next = new FxLayer(neutral.id(), delay, resized.spec(), resized.curves(), new FxRepeat(plays, gap));
        FxDocument doc = document().edit(project().replace(index(), next));
        if (!title.equals(document().title(neutral.id()))) doc = doc.title(neutral.id(), title);
        commit(doc, index(), null);
    }

    void applyStyle(Map<String, String> preset) {
        writable();
        var parameters = new LinkedHashMap<>(layer().spec().values());
        parameters.putAll(preset);
        var active = new LinkedHashMap<String, String>();
        parameters.forEach((k, v) -> {
            if (template().fields().containsKey(k) && template().condition(k, parameters).isEmpty()) active.put(k, v);
        });
        FxSpec next = FxSpec.of(template(), active, layer().spec().seed());
        replace(layer().withSpec(next), null);
    }

    void batch(FxDocument base, java.util.Set<String> selection, FxOrchestration.Action action,
               int at, int gap, FxChannel channel, boolean dragging) {
        check();
        FxProject next = FxOrchestration.apply(base,selection,index(),action,at,gap,channel);
        commit(base.edit(next),index(),dragging ? "clip.block" : null);
    }

    void setCurve(FxChannel channel, FxCurve curve, boolean drag) {
        replace(layer().withCurve(channel, curve), drag ? layer().id() + ":" + channel.id() : null);
    }

    void expandFade() {
        writable();
        FxSpec s = layer().spec();
        int fade = s.ticks("fade");
        if (fade <= 0 || layer().curves().containsKey("opacity")) throw new FxError("fade", "condition", "fade>0");
        var keys = new ArrayList<FxCurve.Key>();
        keys.add(new FxCurve.Key(0, 1));
        if (fade < s.life()) keys.add(new FxCurve.Key(s.life() - fade, 1));
        keys.add(new FxCurve.Key(s.life(), 0));
        var args = new LinkedHashMap<>(s.parameters(false));
        args.put("fade", "0t");
        replace(layer().withSpec(FxSpec.of(template(), args, s.seed()))
                .withCurve(FxChannel.OPACITY, new FxCurve(keys)), null);
    }

    /** Recovered edits must be saved explicitly. A newer on-disk file is never silently replaced. */
    private void recover(FxDocument doc, int layer, int at, String revision, FxDocument baseline) {
        check();
        validateTargets(doc);
        var origin = new Origin(baseline, revision == null ? null : new FxLibrary.Entry(baseline, revision));
        origin.recovered = true;
        remember(null);
        apply(new State(doc, Mth.clamp(layer, 0, doc.project().layers().size() - 1), origin), true);
        double now = FxScene.localTime();
        clock().pause(now, true);
        clock().seek(now, at);
    }

    void check() { if (error != null) throw error; }

    void save(FxLibrary library, String id, String revision) {
        check();
        var saved = state.origin.saved;
        if (saved != null && saved.document().project().id().equals(id) && revision != null
                && !saved.revision().equals(revision)) throw new FxError(id, "changed");
        FxDocument next = document().edit(project().named(id));
        state.origin.saved = library.save(next, revision);
        state.origin.baseline = next;
        state.origin.recovered = false;
        endGesture();
        apply(new State(next, index(), state.origin), false);
    }

    String command(String placement) {
        check();
        String text = place(project().command(), placement);
        if (project().inline() && text.length() <= 256) return text;
        if (state.origin.saved != null && dirty() && !state.origin.recovered) {
            var spec = project().layers().get(0).spec();
            if (spec.copies() > 1) {
                var options = spec.parameters(true);
                options.keySet().retainAll(FxFormation.OPTIONS);
                var source = state.origin.saved.document();
                try {
                    if (FxRequest.named(source, options).sameContent(document())) {
                        var cmd = new StringBuilder("/particlevic play ").append(project().id())
                                .append(" hash=").append(source.digest(), 0, 12);
                        options.forEach((k, v) -> cmd.append(' ').append(k).append('=').append(v));
                        return place(cmd.toString(), placement);
                    }
                } catch (FxError notUniform) { /* Otherwise require an explicit save below. */ }
            }
        }
        if (state.origin.saved == null || dirty()) throw new FxError(project().id(), "save_first");
        return place("/particlevic play " + project().id() + " hash=" + document().digest().substring(0, 12), placement);
    }

    private String place(String command, String placement) {
        if (placement.isEmpty() || project().tracksTarget()) return command;
        int at = command.indexOf(' ', "/particlevic play ".length());
        if (at < 0) at = command.length();
        return command.substring(0, at) + " at " + placement + command.substring(at);
    }
}
