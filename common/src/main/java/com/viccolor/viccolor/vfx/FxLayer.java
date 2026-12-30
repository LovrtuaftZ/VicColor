// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.LinkedHashMap;
import java.util.Map;

public record FxLayer(String id, int start, FxSpec spec, Map<String, FxCurve> curves, FxRepeat repeat) {
    public FxLayer {
        if (id == null || !id.matches("[a-z][a-z0-9_-]{0,47}")) throw new FxError("id", "layer_id");
        int span = span(spec, repeat);
        if (spec.peak(repeat) > FxTemplate.MAX_POINTS)
            throw new FxError("copies", "budget", "" + FxTemplate.MAX_POINTS);
        if (span > FxTemplate.MAX_DURATION) throw new FxError("plays", "limit", FxParam.time(FxTemplate.MAX_DURATION));
        if (start < 0 || start > FxTemplate.MAX_DURATION - span) {
            throw new FxError("start", "limit", FxParam.time(FxTemplate.MAX_DURATION - span));
        }
        if (repeat.plays() > 1 && spec.template() == FxTemplate.TRAIL) throw new FxError("plays", "trail_once");
        curves = Map.copyOf(curves);
        for (var entry : curves.entrySet()) FxChannel.of(entry.getKey()).validate(spec, entry.getValue());
    }

    /** Original v1 constructor. Preserve its canonical projection, including published command hashes. */
    public FxLayer(String id, int start, FxSpec spec, Map<String, FxCurve> curves) {
        this(id, start, legacySpec(spec, curves), fold(spec, curves) ? Map.of() : curves, FxRepeat.ONCE);
    }
    private static boolean fold(FxSpec s, Map<String, FxCurve> curves) {
        return s.template() != FxTemplate.TRAIL && s.ticks("fade") == 0 && curves.size() == 1
                && curves.containsKey("opacity") && curves.get("opacity").linearFade(s.life()) > 0;
    }
    private static FxSpec legacySpec(FxSpec s, Map<String, FxCurve> curves) {
        if (!fold(s, curves)) return s;
        Map<String, String> values = new LinkedHashMap<>(s.parameters(false));
        values.put("fade", FxParam.time(curves.get("opacity").linearFade(s.life())));
        return FxSpec.of(s.template(), values, s.seed());
    }

    public boolean modern() {
        if (repeat.plays() != 1 || spec.modern() || fold(spec, curves)) return true;
        for (var entry : curves.entrySet()) {
            if (!entry.getKey().equals("width") && !entry.getKey().equals("opacity")) return true;
            for (var key : entry.getValue().keys()) if (key.ease() != FxCurve.Ease.LINEAR) return true;
        }
        return false;
    }

    // Repeat the authored clip independently at each spatial cue. Stagger shifts a whole
    // performance, never the gaps between its repeated notes.
    private static int span(FxSpec s, FxRepeat repeat) {
        return repeat.span(s.singleDuration()) + s.duration() - s.singleDuration();
    }
    public int interval() { return spec.singleDuration() + repeat.gap(); }
    public int span() { return span(spec, repeat); }
    public int peak() { return spec.peak(repeat); }
    public int end() { return start + span(); }
    public double localTime(double tick) {
        if (tick < start || tick >= end()) return -1;
        if (repeat.plays() == 1 || spec.copies() > 1) return tick - start;
        double time = (tick - start) % (spec.duration() + repeat.gap());
        return time < spec.duration() ? time : -1;
    }
    public FxLayer withSpec(FxSpec next) { return new FxLayer(id, start, next, curves, repeat); }
    public FxLayer at(int next) { return new FxLayer(id, next, spec, curves, repeat); }
    public FxLayer named(String name) { return new FxLayer(name, start, spec, curves, repeat); }
    public FxLayer withCurve(FxChannel name, FxCurve curve) {
        var next = new LinkedHashMap<>(curves);
        if (curve != null) next.put(name.id(), curve); else next.remove(name.id());
        return new FxLayer(id, start, spec, next, repeat);
    }

    /** Explicit stretch operation. Ordinary edits never move an author's keys behind their back. */
    public FxLayer stretch(int life) {
        if (life == spec.life()) return this;
        if (life < 1 || life > 2400) throw new FxError("life", "range", "1t", "2400t");
        var params = new LinkedHashMap<>(spec.parameters(false));
        params.put("life", life + "t");
        for (String key : new String[]{"reveal", "fade", "streak"}) {
            if (spec.ticks(key) == 0) continue;
            int value = (int) Math.round((double) spec.ticks(key) * life / spec.life());
            if (key.equals("reveal")) value = Math.min(value, life - 1);
            if (key.equals("streak")) value = Math.min(20, value);
            if (value == 0 && key.equals("reveal")) params.remove("direction");
            if (value == 0 && key.equals("streak")) params.remove("tail");
            params.put(key, value + "t");
        }
        FxSpec resized = FxSpec.of(spec.template(), params, spec.seed());
        var next = new LinkedHashMap<String, FxCurve>();
        curves.forEach((key, curve) -> {
            FxChannel c = FxChannel.of(key);
            next.put(key, curve.stretch(c.duration(spec), c.duration(resized)));
        });
        return new FxLayer(id, start, resized, next, repeat);
    }
}
