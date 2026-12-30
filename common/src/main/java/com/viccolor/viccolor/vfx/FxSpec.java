// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Validated, position-independent values. Never read raw command text from the simulation. */
public final class FxSpec {
    private final FxTemplate template;
    private final Map<String, String> values;
    private final int life;
    private final int duration;
    private final int peak;
    private final int births;
    private final int copies, singleDuration, fieldPoints, unitPeak;

    public static FxSpec of(FxTemplate template, String options) {
        FxOptions tokens = FxOptions.read(options);
        try { return of(template, tokens.values(), FxTemplate.DEFAULT_SEED); }
        catch (FxError error) { throw tokens.locate(error); }
    }

    public static FxSpec of(FxTemplate template, Map<String, String> args, int defaultSeed) {
        Map<String, String> values = new LinkedHashMap<>();
        args.forEach((k, v) -> {
            if (!template.fields().containsKey(k)) throw FxOptions.unknown(k, v, template.fields().keySet());
        });
        for (FxParam field : template.fields().values()) {
            String key = field.key();
            String fallback = key.equals("seed") ? Integer.toString(defaultSeed) : field.initial();
            values.put(key, field.normalize(args.getOrDefault(key, fallback)));
        }
        for (String key : args.keySet()) {
            String condition = template.condition(key, values);
            if (!condition.isEmpty()) throw new FxError(key, "condition", condition);
        }
        return new FxSpec(template, Collections.unmodifiableMap(values));
    }

    private FxSpec(FxTemplate template, Map<String, String> values) {
        this.template = template;
        this.values = values;
        life = ticks("life");
        if (ticks("fade") > life) throw new FxError("fade", "limit", FxParam.time(life));
        if (ticks("streak") > life) throw new FxError("streak", "limit", FxParam.time(life));
        if (ticks("reveal") >= life && ticks("reveal") > 0) {
            throw new FxError("reveal", "limit", FxParam.time(life - 1));
        }
        int duration, births, peak;
        copies = values.containsKey("copies") ? integer("copies") : 1;
        fieldPoints = template == FxTemplate.FIELD
                ? ("half".equals(get("quality")) ? (integer("count") + 1) / 2 : integer("count")) : 0;
        switch (template) {
            case FIELD -> {
                duration = life;
                // The software fallback and studio have a separate hard limit. The GPU count
                // is charged independently on both sides, even for a currently hidden layer.
                births = peak = Math.min(integer("count"), FxTemplate.FIELD_PREVIEW);
            }
            case SIGIL -> {
                duration = life;
                births = peak = FxSigil.capacity(this);
            }
            case FOUNTAIN -> {
                int rate = integer("rate");
                births = rate * ticks("emit") / 20;
                if (births == 0) throw new FxError("emit", "empty", FxParam.time((20 + rate - 1) / rate));
                if (births > FxTemplate.MAX_BIRTHS) throw new FxError("emit", "births", "" + FxTemplate.MAX_BIRTHS);
                duration = birthTick(births - 1) + life;
                peak = Math.min(births, (rate * life + 19) / 20) * samplesPerSpark();
            }
            case TRAIL -> {
                duration = life + ticks("history");
                peak = TrailPath.capacity(ticks("history"), number("spacing"));
                births = peak;
            }
            case RIFT -> {
                duration = life;
                births = integer("count");
                peak = births + (integer("arms") * RiftMesh.STRANDS + RiftMesh.RINGS) * (RiftMesh.SEGMENTS + 1);
            }
            case WEAVE, SILK, BOLT -> {
                duration = life;
                births = peak = FxGeometry.capacity(this);
            }
            default -> {
                duration = life;
                births = integer("count");
                peak = births * samplesPerSpark();
            }
        }
        singleDuration = duration;
        this.duration = duration + (copies - 1) * ticks("stagger");
        if (this.duration > FxTemplate.MAX_DURATION) throw new FxError("stagger", "limit",
                FxParam.time((FxTemplate.MAX_DURATION - duration) / Math.max(1, copies - 1)));
        int stagger = ticks("stagger");
        int simultaneous = stagger == 0 ? copies : Math.min(copies, (duration + stagger - 1) / stagger);
        if (copies > 1 && (long) peak * simultaneous > FxTemplate.MAX_POINTS)
            throw new FxError("copies", "budget", "" + FxTemplate.MAX_POINTS);
        if ((long) births * copies > FxTemplate.MAX_BIRTHS)
            throw new FxError("copies", "births", "" + FxTemplate.MAX_BIRTHS);
        unitPeak = peak;
        this.peak = peak * simultaneous;
        this.births = births * copies;
        if (peak > FxTemplate.MAX_POINTS) {
            String key = template == FxTemplate.TRAIL ? "spacing" : template == FxTemplate.FOUNTAIN ? "rate" : "count";
            throw new FxError(key, "budget", "" + FxTemplate.MAX_POINTS);
        }
    }

    // At most two ticks per arc segment, plus the separate head sprite.
    int streakSegments() { return (ticks("streak") + 1) / 2; }
    private int samplesPerSpark() {
        int segments = streakSegments();
        return segments == 0 ? 1 : segments + 2;
    }

    public FxTemplate template() { return template; }

    public int copies() { return copies; }
    int peak(FxRepeat repeat) {
        return copies == 1 || repeat.plays() == 1 ? peak : Math.min(unitPeak * copies, peak * repeat.plays());
    }
    public int singleDuration() { return singleDuration; }
    public int fieldPoints() { return fieldPoints; }
    public boolean requiresV4() {
        if (copies > 1 || template == FxTemplate.FIELD || template == FxTemplate.SIGIL) return true;
        return template == FxTemplate.WEAVE && switch (get("shape")) {
            case "tesseract", "arch", "spire", "mobius", "skyline" -> true;
            default -> false;
        };
    }

    /** Only the new silhouettes need the third decoder. Neutral project edits stay portable. */
    public boolean requiresV3() {
        String shape = get("shape");
        return shape != null && switch (shape) {
            case "heart", "starpath", "chevron", "cross", "crescent", "koi", "fan", "jelly" -> true;
            default -> false;
        };
    }

    /** New controls at neutral settings do not invalidate a v1 project digest. */
    public boolean modern() {
        if (requiresV4()) return true;
        if ("view".equals(get("space"))) return true;
        if (template == FxTemplate.WEAVE || template == FxTemplate.SILK || template == FxTemplate.BOLT) return true;
        String surface = get("material"), image = get("texture");
        if (!surface.equals("rod") && !surface.equals("light")) return true;
        if (image != null && !image.equals("star") && !image.equals("orb")
                && !image.equals("diamond") && !image.equals("flare")) return true;
        return !get("spread").equals("1") || !get("pulse").equals("0") || !get("aura").equals("#FFFFFF");
    }

    public boolean extraDefault(String key, String value) {
        return switch (key) {
            case "copies", "layout", "stagger", "spacing" -> template != FxTemplate.TRAIL
                    && template.fields().get(key).initial().equals(value);
            case "spread", "pulse", "aura", "space" -> template.fields().get(key).initial().equals(value);
            case "material" -> (template == FxTemplate.TRAIL || template == FxTemplate.RIFT) && value.equals("light");
            default -> false;
        };
    }
    public Map<String, String> values() { return values; }
    public String get(String key) { return values.get(key); }
    public int integer(String key) { return Integer.parseInt(values.get(key)); }
    public double number(String key) { return Double.parseDouble(values.get(key)); }
    public int ticks(String key) {
        String raw = values.get(key);
        return raw == null ? 0 : FxParam.ticks(key, raw, 0, FxTemplate.MAX_DURATION);
    }

    public int seed() { return values.containsKey("seed") ? integer("seed") : FxTemplate.DEFAULT_SEED; }
    public int life() { return life; }
    public int duration() { return duration; }
    public int peak() { return peak; }
    public int births() { return births; }
    public int birthTick(int index) {
        if (template != FxTemplate.FOUNTAIN) return 0;
        int rate = integer("rate");
        return ((index + 1) * 20 + rate - 1) / rate;
    }

    public Map<String, String> parameters(boolean compact) {
        Map<String, String> result = new LinkedHashMap<>();
        values.forEach((k, v) -> {
            if (template.condition(k, values).isEmpty()
                    && (!compact || !v.equals(template.fields().get(k).initial()))) result.put(k, v);
        });
        return result;
    }

    public String command() {
        StringBuilder text = new StringBuilder("/particlevic play ").append(template.id());
        parameters(true).forEach((key, value) -> text.append(' ').append(key).append('=').append(FxOptions.quote(value)));
        return text.toString();
    }

    @Override public int hashCode() { return 31 * template.hashCode() + values.hashCode(); }
    @Override public boolean equals(Object o) {
        return o instanceof FxSpec other && other.template == template && other.values.equals(values);
    }
}
