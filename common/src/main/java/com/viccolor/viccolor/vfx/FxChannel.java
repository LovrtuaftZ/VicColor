// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Shared bounds, neutral value, domain and interpolation kind for the UI, codec and evaluator. */
public enum FxChannel {
    OPACITY(0, 1, 1), ALPHA(0, 1, 1), SCALE(0, 6, 1),
    SIZE(0, 6, 1), GLOW(0, 4, 1), TINT(0, 0xffffff, 0xffffff),
    X(-64, 64, 0), Y(-64, 64, 0), Z(-64, 64, 0),
    ROLL(-1440, 1440, 0), PITCH(-1440, 1440, 0), YAW(-1440, 1440, 0),
    WIDTH(0, 1, 1);

    public final double min, max, neutral;
    private final String id;

    FxChannel(double min, double max, double neutral) {
        this.min = min; this.max = max; this.neutral = neutral;
        id = name().toLowerCase(Locale.ROOT);
    }

    public String id() { return id; }

    public static FxChannel of(String text) {
        for (FxChannel c : values()) if (c.id.equals(text)) return c;
        throw new FxError(text, "unknown_field");
    }

    public boolean available(FxSpec spec) {
        if (this == WIDTH) return spec.template() == FxTemplate.TRAIL;
        if (this == GLOW) return !"rod".equals(spec.get("material"));
        return true;
    }
    public static List<FxChannel> forSpec(FxSpec spec) {
        return Arrays.stream(values()).filter(c -> c.available(spec)).toList();
    }

    public int duration(FxSpec s) {
        if (this == OPACITY || this == WIDTH) return s.template() == FxTemplate.TRAIL ? s.ticks("history") : s.life();
        return s.singleDuration();
    }

    public double parse(String raw) {
        if (this == TINT) {
            if (!raw.matches("#[0-9a-fA-F]{6}")) throw new FxError(id, "tint");
            return Integer.parseInt(raw.substring(1), 16);
        }
        return Double.parseDouble(FxParam.real(id, neutral, min, max, "").normalize(raw));
    }

    public String format(double value) {
        if (this == TINT) return String.format(Locale.ROOT, "#%06X", Math.round(value));
        return FxParam.number(Math.round(value * 1_000_000) / 1_000_000.0);
    }

    public void validate(FxSpec s, FxCurve curve) {
        if (!available(s)) throw new FxError(id, "unsupported", s.template().id());
        for (FxCurve.Key k : curve.keys()) {
            if (k.value() < min || k.value() > max) throw new FxError(id, "range", FxParam.number(min), FxParam.number(max));
            if (this == TINT && k.value() != (int) k.value()) throw new FxError(id, "tint");
        }
        if (curve.end() > duration(s)) throw new FxError("curves." + id, "limit", FxParam.time(duration(s)));
    }

    public double sample(FxCurve curve, double t) {
        return curve == null ? neutral : this == TINT ? curve.colorAt(t) : curve.at(t);
    }
}
