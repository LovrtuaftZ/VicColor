// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Keys use layer-local ticks, except particle and trail-sample age channels. Easing belongs to the outgoing leg. */
public record FxCurve(List<Key> keys) {
    public enum Ease {
        LINEAR, SMOOTH, IN, OUT, HOLD, SINE;

        public String id() { return name().toLowerCase(Locale.ROOT); }
        public static Ease parse(String text) {
            for (Ease e : values()) if (e.id().equals(text)) return e;
            throw new FxError("ease", "choices", "linear | smooth | in | out | hold | sine");
        }

        public double apply(double u) {
            return switch (this) {
                case LINEAR -> u;
                case SMOOTH -> u * u * (3 - 2 * u);
                case IN -> u * u;
                case OUT -> u * (2 - u);
                case HOLD -> 0;
                case SINE -> .5 - .5 * Math.cos(Math.PI * u);
            };
        }
    }

    public record Key(int tick, double value, Ease ease) {
        public Key(int tick, double value) { this(tick, value, Ease.LINEAR); }
        public Key {
            if (tick < 0 || tick > FxTemplate.MAX_DURATION || !Double.isFinite(value)
                    || Math.abs(value) > 0xffffff || ease == null) throw new FxError("curves", "curve");
            // Pointer edits must remain representable in the same grammar as a typed number.
            value = Math.round(value * 1_000_000) / 1_000_000.0;
        }
    }

    public FxCurve {
        keys = List.copyOf(keys);
        if (keys.isEmpty() || keys.size() > 64) throw new FxError("curves", "range", "1", "64");
        int previous = -1;
        for (Key key : keys) {
            if (key.tick <= previous) throw new FxError("curves", "order");
            previous = key.tick;
        }
    }

    public int end() { return keys.get(keys.size() - 1).tick; }

    /** First key at or after the time. Exact arrivals always resolve to that key, including holds. */
    public int lowerBound(double tick) {
        int lo = 0, hi = keys.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (keys.get(mid).tick < tick) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    public double at(double tick) { return interpolate(tick, false); }
    public int colorAt(double tick) { return (int) interpolate(tick, true); }

    private double interpolate(double tick, boolean color) {
        if (tick <= keys.get(0).tick) return keys.get(0).value;
        if (tick >= end()) return keys.get(keys.size() - 1).value;
        int i = lowerBound(tick);
        Key right = keys.get(i);
        if (tick == right.tick) return right.value;
        Key left = keys.get(i - 1);
        double u = left.ease.apply((tick - left.tick) / (right.tick - left.tick));
        return color ? FxFrame.mix((int) left.value, (int) right.value, u)
                : left.value + (right.value - left.value) * u;
    }

    public FxCurve put(Key key) {
        int index = lowerBound(key.tick);
        var next = new ArrayList<>(keys);
        if (index < keys.size() && keys.get(index).tick == key.tick) next.set(index, key);
        else next.add(index, key);
        return new FxCurve(next);
    }

    public FxCurve move(int index, Key key) {
        var copy = new ArrayList<>(keys);
        copy.set(index, key);
        return new FxCurve(copy);
    }

    /** Resolve rounding collisions by reserving ticks for each remaining key. Never drop a key. */
    public FxCurve stretch(int from, int to) {
        if (from == to) return this;
        if (to < keys.size() - 1) throw new FxError("curves", "short_clip", "" + (keys.size() - 1));
        List<Key> result = new ArrayList<>();
        int next = 0;
        for (Key k : keys) {
            int reserved = keys.size() - 1 - result.size();
            int tick = Math.max(next, Math.min(to - reserved, (int) Math.round((double) k.tick * to / from)));
            result.add(new Key(tick, k.value, k.ease));
            next = tick + 1;
        }
        return new FxCurve(result);
    }

    public int linearFade(int life) {
        if (keys.size() < 2 || keys.size() > 3 || end() != life || keys.get(0).tick != 0
                || keys.get(0).value != 1 || keys.get(keys.size() - 1).value != 0) return 0;
        for (Key key : keys) if (key.ease != Ease.LINEAR) return 0;
        Key from = keys.get(keys.size() - 2);
        return from.value == 1 ? life - from.tick : 0;
    }
}
