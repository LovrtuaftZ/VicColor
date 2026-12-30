// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxParam.*;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** The order is also the order of controls, suggestions and serialized parameters. */
public enum FxTemplate {
    RING("radius=2 plane=xz count=64 color=#FF0000 life=4s",
            real("radius", 2, .01, 128, "b"), choice("plane", "xz", "xy", "yz", "view"),
            integer("count", 64, 3, 16384, ""), color("color", "#74D9FF"),
            duration("life", 80, 1, 2400), duration("reveal", 0, 0, 2400),
            choice("direction", "forward", "reverse"), duration("fade", 0, 0, 2400),
            real("size", .12, .005, 4, "b"), choice("material", "light", "rod", "neon", "glass", "mist"),
            choice("texture", "orb", "star", "diamond", "flare", "corona", "hex", "petal", "spark"),
            real("glow", .65, 0, 4, "×"), choice("blend", "alpha", "add"), choice("quality", "full", "half")),

    BURST("at ~ ~1 ~ count=200 radius=1 speed=3 gravity=2 life=2s fade=0.3s color=#74D9FF seed=7",
            integer("count", 200, 1, 16384, ""), real("radius", 1, 0, 128, "b"),
            real("speed", 3, 0, 64, "b/s"), real("gravity", 2, -64, 64, "b/s²"),
            duration("life", 40, 1, 2400), duration("fade", 0, 0, 2400),
            color("color", "#74D9FF"), seedField(), real("size", .21, .005, 4, "b"),
            choice("material", "light", "rod", "neon", "glass", "mist"), choice("texture", "star", "orb", "diamond", "flare", "corona", "hex", "petal", "spark"),
            real("glow", .85, 0, 4, "×"), choice("blend", "alpha", "add"), choice("quality", "full", "half"),
            duration("streak", 0, 0, 20), color("tail", "#7852FF")),

    FOUNTAIN("rate=7 emit=3s life=2s",
            integer("rate", 36, 1, 4096, "/s"), duration("emit", 60, 1, 2400),
            duration("life", 40, 1, 2400), real("angle", 16, 0, 90, "°"),
            real("speed", 7, 0, 64, "b/s"), real("gravity", 8, -64, 64, "b/s²"),
            color("color", "#78F7E4"), duration("fade", 0, 0, 2400), seedField(),
            real("size", .16, .005, 4, "b"), choice("material", "light", "rod", "neon", "glass", "mist"),
            choice("texture", "diamond", "orb", "star", "flare", "corona", "hex", "petal", "spark"),
            real("glow", .8, 0, 4, "×"), choice("blend", "alpha", "add"), choice("quality", "full", "half"),
            duration("streak", 0, 0, 20), color("tail", "#1687FA")),

    TRAIL("target=@s history=0.6s width=0.15",
            target(), duration("history", 12, 2, 120), real("width", .15, .005, 4, "b"),
            real("spacing", .08, .02, 2, "b"), duration("life", 200, 1, 2400),
            color("color", "#55F5FC"), color("accent", "#935CFF"),
            real("taper", 1, 0, 4, "×"), real("opacity", 1, 0, 4, "×"),
            real("glow", .8, 0, 4, "×"), choice("blend", "alpha", "add")),

    RIFT("at ^ ^1.6 ^6 radius=2.6 arms=5 spin=52 color=#35E7FF accent=#B454FF glow=1.1 life=8s",
            real("radius", 2.6, .1, 64, "b"), integer("arms", 5, 1, 12, ""),
            real("spin", 52, -720, 720, "°/s"), real("turns", .86, -3, 3, ""),
            color("color", "#35E7FF"), color("accent", "#B454FF"),
            real("glow", 1.1, 0, 4, "×"), real("veil", .82, 0, 1, ""),
            real("depth", .9, 0, 32, "b"),
            real("width", .22, .005, 4, "b"), integer("count", 260, 1, 4096, ""),
            real("size", .13, .005, 4, "b"), choice("plane", "view", "xy", "yz", "xz"),
            duration("life", 160, 1, 2400), duration("reveal", 0, 0, 2400),
            duration("fade", 0, 0, 2400), seedField(),
            choice("texture", "star", "orb", "diamond", "flare", "corona", "hex", "petal", "spark"),
            choice("blend", "add", "alpha"), choice("quality", "full", "half")),

    WEAVE("at ^ ^3 ^9 shape=knot lobes=3 twist=2 color=#73FFEF accent=#A576FF life=8s",
            choice("shape", "knot", "helix", "rosette", "orbit", "lissajous", "heart", "starpath",
                    "chevron", "cross", "crescent", "tesseract", "arch", "spire", "mobius", "skyline"),
            real("radius", 2.3, .05, 64, "b"), real("depth", 1.1, 0, 32, "b"),
            integer("lobes", 3, 1, 18, ""), integer("twist", 2, 1, 12, ""),
            integer("strands", 3, 1, 16, ""), integer("count", 256, 24, 1024, ""),
            real("width", .07, .002, 4, "b"), real("spin", 23, -720, 720, "°/s"),
            real("flow", 45, -720, 720, "°/s"), integer("beads", 12, 0, 128, ""),
            real("size", .23, .005, 4, "b"), choice("plane", "xy", "xz", "yz", "view"),
            color("color", "#61F8FF"), color("accent", "#B078FF"),
            duration("life", 160, 1, 2400), duration("reveal", 0, 0, 2400), duration("fade", 0, 0, 2400),
            real("glow", 1.45, 0, 4, "×"), choice("texture", "star", "orb", "diamond", "flare", "corona", "hex", "petal", "spark"),
            choice("blend", "add", "alpha"), choice("quality", "full", "half")),

    SILK("at ^ ^2 ^10 shape=lotus lobes=9 color=#FF87BF accent=#FFF1B3 reveal=1s",
            choice("shape", "lotus", "aurora", "wings", "dome", "tide", "koi", "fan", "jelly"),
            real("radius", 2.85, .05, 64, "b"), real("depth", 1.45, .01, 32, "b"),
            integer("lobes", 8, 2, 24, ""), real("bend", .54, -2, 2, ""),
            real("twist", .18, -4, 4, ""), real("width", 1, .01, 4, "×"),
            real("spin", 14, -720, 720, "°/s"), real("flow", 75, -720, 720, "°/s"),
            integer("count", 64, 12, 240, ""), choice("plane", "xz", "xy", "yz", "view"),
            color("color", "#EB609DAD"), color("accent", "#FFC678"),
            duration("life", 160, 1, 2400), duration("reveal", 0, 0, 2400), duration("fade", 0, 0, 2400),
            real("glow", .95, 0, 4, "×"), choice("blend", "add", "alpha"), choice("quality", "full", "half")),

    BOLT("at ^ ^4 ^9 reach=5 forks=4 noise=0.36 color=#D9F4FF accent=#6678FF life=3s",
            real("reach", 4.8, .1, 64, "b"), real("bend", .3, -8, 8, "b"),
            real("noise", .38, 0, 4, "b"), integer("forks", 3, 0, 12, ""),
            integer("count", 64, 8, 256, ""), duration("refresh", 3, 1, 120), seedField(),
            real("width", .085, .005, 4, "b"), real("size", .46, .005, 4, "b"),
            choice("plane", "xy", "xz", "yz", "view"), color("color", "#D7FAFF"), color("accent", "#6857FF"),
            duration("life", 60, 1, 2400), duration("reveal", 0, 0, 2400), duration("fade", 0, 0, 2400),
            real("glow", 2, 0, 4, "×"), choice("texture", "flare", "star", "orb", "diamond", "corona", "hex", "petal", "spark"),
            choice("blend", "add", "alpha"), choice("quality", "full", "half")),

    SIGIL("at ^ ^6 ^12 shape=compass radius=5 plane=xy runes=36 lobes=6 life=12s reveal=1s",
            choice("shape", "compass", "eclipse", "mandala", "covenant"),
            real("radius", 4, .1, 256, "b"), integer("lobes", 6, 3, 16, ""),
            integer("runes", 36, 0, 96, ""), real("width", .035, .002, 4, "b"),
            real("size", .24, .005, 6, "b"), real("spin", 12, -720, 720, "°/s"),
            real("flow", -18, -720, 720, "°/s"), choice("plane", "xz", "xy", "yz", "view"),
            color("color", "#FFD390"), color("accent", "#FF789B"), seedField(),
            duration("life", 240, 1, 2400), duration("reveal", 0, 0, 2400), duration("fade", 0, 0, 2400),
            real("glow", 1.3, 0, 4, "×"), choice("texture", "star", "orb", "diamond", "flare", "corona", "hex", "petal", "spark"),
            choice("blend", "add", "alpha"), choice("quality", "full", "half")),

    FIELD("at ^ ^18 ^38 shape=galaxy radius=14 count=131072 plane=xy life=15s",
            choice("shape", "galaxy", "vortex", "torus", "shell", "helix", "curtain", "prominence", "bloom"),
            integer("count", 65536, 64, 1048576, ""), real("radius", 12, .1, 384, "b"),
            real("depth", 2, 0, 384, "b"), integer("arms", 5, 1, 64, ""),
            real("turns", 1.3, -8, 8, ""), real("noise", .14, 0, 2, "×"),
            real("spin", 8, -720, 720, "°/s"), real("flow", 24, -720, 720, "°/s"), seedField(),
            real("size", .09, .005, 4, "b"), choice("plane", "xy", "xz", "yz", "view"),
            color("color", "#FFF4CC"), color("accent", "#925DFF"),
            duration("life", 300, 1, 2400), duration("reveal", 0, 0, 2400), duration("fade", 0, 0, 2400),
            real("glow", 1, 0, 4, "×"), choice("quality", "full", "half"));

    public static final int DEFAULT_SEED = 7;
    public static final int MAX_DURATION = 7200;
    public static final int MAX_POINTS = 32768;
    public static final int MAX_FIELD = 1 << 20;
    public static final int FIELD_PREVIEW = 4096;
    public static final int MAX_LAYERS = 12;
    public static final int MAX_BIRTHS = 65536;
    private final Map<String, FxParam> fields;
    private final String example;

    FxTemplate(String example, FxParam... fields) {
        Map<String, FxParam> params = new LinkedHashMap<>();
        for (FxParam field : fields) {
            if (params.put(field.key(), field) != null) throw new IllegalStateException(field.key());
        }
        params.putIfAbsent("material", choice("material", "light", "neon", "glass", "mist"));
        params.put("spread", real("spread", 1, .2, 4, "×"));
        params.put("aura", color("aura", "#FFFFFF"));
        params.put("pulse", real("pulse", 0, 0, 8, "Hz"));
        // An entity's trail follows world history. Every other layer can live in a shared camera basis.
        if (!params.containsKey("target")) params.put("space", choice("space", "world", "view"));
        if (!params.containsKey("target") && !name().equals("FIELD")) {
            params.put("copies", integer("copies", 1, 1, 256, ""));
            params.put("layout", choice("layout", "ring", "line", "grid", "wall", "spiral", "column"));
            params.put("spacing", real("spacing", 4, .05, 64, "b"));
            params.put("stagger", duration("stagger", 0, 0, 600));
        }
        this.fields = Collections.unmodifiableMap(params);
        this.example = example;
    }

    private static FxParam seedField() {
        return integer("seed", DEFAULT_SEED, Integer.MIN_VALUE, Integer.MAX_VALUE, "");
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String example() { return "/particlevic play " + id() + " " + example; }
    public Map<String, FxParam> fields() { return fields; }

    public static FxTemplate named(String id) {
        for (FxTemplate template : values()) {
            if (template.id().equals(id) || ("viccolor:" + template.id()).equals(id)) return template;
        }
        return null;
    }

    /** An empty result means editable. Otherwise return the condition the author needs to change. */
    public String condition(String key, Map<String, String> values) {
        if (this != TRAIL && (key.equals("layout") || key.equals("spacing") || key.equals("stagger"))
                && "1".equals(values.getOrDefault("copies", "1"))) return "copies>1";
        if (this == RIFT && key.equals("copies") && !zero(values.getOrDefault("veil", ".82"))) return "veil=0";
        if (this == SIGIL && key.equals("seed") && zero(values.get("runes"))) return "runes>0";
        if (key.equals("space") && "view".equals(values.get("plane"))) return "plane≠view";
        if (key.equals("direction") && !enabled(values.get("reveal"))) return "reveal>0t";
        boolean trace = key.equals("streak") || key.equals("tail");
        boolean halo = key.equals("spread") || key.equals("aura");
        if (this == WEAVE && ("size".equals(key) || "texture".equals(key)) && zero(values.get("beads"))) return "beads>0";
        if ("rod".equals(values.get("material"))
                && (key.equals("glow") || key.equals("blend") || key.equals("texture") || halo
                        || key.equals("pulse") || trace)) return "material≠rod";
        if (halo && zero(values.get("glow"))) return "glow>0";
        if (trace && zero(values.get("speed")) && zero(values.get("gravity"))) return "speed>0 / gravity≠0";
        if (key.equals("tail") && !enabled(values.get("streak"))) return "streak>0t";
        if (this == BURST && key.equals("seed") && zero(values.get("speed")) && zero(values.get("radius"))) return "radius>0 / speed>0";
        if (this == FOUNTAIN && (key.equals("angle") || key.equals("seed")) && zero(values.get("speed"))) return "speed>0";
        if (this == FOUNTAIN && key.equals("seed") && zero(values.get("angle"))) return "angle>0";
        return "";
    }

    private static boolean enabled(String time) {
        try {
            return ticks("reveal", time, 0, 2400) > 0;
        } catch (FxError invalid) {
            return false;
        }
    }

    private static boolean zero(String value) {
        try { return value != null && Double.parseDouble(value) == 0; }
        catch (NumberFormatException ignored) { return false; }
    }
}
