// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Canonical in-memory units are logical ticks, blocks, seconds and #RRGGBB[AA]. */
public record FxParam(String key, Kind kind, String initial, double min, double max,
                      String unit, List<String> choices) {
    public enum Kind { REAL, INT, TIME, COLOR, ENUM, TARGET }
    private static final Pattern DECIMAL = Pattern.compile("-?(?:[0-9]{1,12}(?:\\.[0-9]{1,6})?|\\.[0-9]{1,6})");
    private static final Pattern INTEGER = Pattern.compile("-?[0-9]{1,12}");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}(?:[0-9a-fA-F]{2})?");

    public FxParam {
        choices = List.copyOf(choices);
    }

    static FxParam real(String name, double value, double min, double max, String unit) {
        return new FxParam(name, Kind.REAL, number(value), min, max, unit, List.of());
    }

    static FxParam integer(String name, int value, int min, int max, String unit) {
        return new FxParam(name, Kind.INT, "" + value, min, max, unit, List.of());
    }

    static FxParam duration(String name, int ticks, int min, int max) {
        return new FxParam(name, Kind.TIME, time(ticks), min, max, "s/t", List.of());
    }

    static FxParam color(String name, String value) {
        return new FxParam(name, Kind.COLOR, value, 0, 0, "#RRGGBB[AA]", List.of());
    }

    static FxParam choice(String name, String... choices) {
        return new FxParam(name, Kind.ENUM, choices[0], 0, 0, "", List.of(choices));
    }

    static FxParam target() {
        return new FxParam("target", Kind.TARGET, "@s", 0, 0, "", List.of());
    }

    public boolean numeric() {
        return kind == Kind.REAL || kind == Kind.INT || kind == Kind.TIME;
    }

    public String normalize(String raw) {
        if (raw == null || raw.isBlank()) throw new FxError(key, "value");
        if (raw.length() > 256) throw new FxError(key, "length", "256");
        switch (kind) {
            case TARGET:
                if (raw.codePoints().anyMatch(Character::isISOControl) || !raw.equals(raw.strip())) {
                    throw new FxError(key, "target");
                }
                return raw;
            case ENUM:
                if (!choices.contains(raw)) throw new FxError(key, "choices", String.join(" | ", choices));
                return raw;
            case COLOR:
                if (!COLOR.matcher(raw).matches()) throw new FxError(key, "color");
                String hex = raw.toUpperCase(Locale.ROOT);
                return hex.length() == 9 && hex.endsWith("FF") ? hex.substring(0, 7) : hex;
            case TIME:
                return time(ticks(key, raw, (int) min, (int) max));
            default:
                if (!(kind == Kind.INT ? INTEGER : DECIMAL).matcher(raw).matches()) {
                    throw new FxError(key, kind == Kind.INT ? "integer" : "number");
                }
                double number = Double.parseDouble(raw);
                if (number < min || number > max) throw new FxError(key, "range", number(min), number(max));
                return number(number);
        }
    }

    public String hint() {
        if (kind == Kind.ENUM) return String.join(" | ", choices);
        if (!numeric()) return unit;
        String range = kind == Kind.TIME ? time((int) min) + "–" + time((int) max) : number(min) + "–" + number(max);
        return unit.isEmpty() ? range : range + " " + unit;
    }

    public static int ticks(String name, String raw, int min, int max) {
        if (raw == null || !(raw.endsWith("s") || raw.endsWith("t"))
                || !DECIMAL.matcher(raw.substring(0, raw.length() - 1)).matches()) {
            throw new FxError(name, "unit");
        }
        BigDecimal ticks = new BigDecimal(raw.substring(0, raw.length() - 1));
        if (raw.endsWith("s")) ticks = ticks.multiply(BigDecimal.valueOf(20));
        if (ticks.stripTrailingZeros().scale() > 0) {
            long nearest = ticks.setScale(0, RoundingMode.HALF_UP).longValue();
            throw new FxError(name, "fraction", Math.max(min, Math.min(nearest, max)) + "t");
        }
        if (ticks.longValue() < min || ticks.longValue() > max) {
            throw new FxError(name, "range", time(min), time(max));
        }
        return ticks.intValue();
    }

    public static String time(int tick) { return number(tick / 20.0) + "s"; }

    public static String number(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    public static int argb(String color) {
        int rgb = Integer.parseInt(color.substring(1, 7), 16);
        int alpha = color.length() == 9 ? Integer.parseInt(color.substring(7), 16) : 255;
        return (alpha << 24) | rgb;
    }
}
