// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/**
 * Bounded checkpoints, one per logic tick. Distance phase survives eviction and network catch-up.
 * Positions are local to the instance, even for a moving entity.
 */
public final class TrailPath {
    public static final double CUT = 8;
    private final int history;
    private final double spacing, width, taper, opacity;
    private final int head, tail;
    private final FxCurve alphaCurve, widthCurve;
    private final int[] tick;
    private final double[] x, y, z, phase;
    private int first, count;
    private long revision;

    public TrailPath(FxLayer layer) {
        FxSpec s = layer.spec();
        if (s.template() != FxTemplate.TRAIL) throw new IllegalArgumentException("trail");
        history = s.ticks("history");
        spacing = s.number("spacing");
        width = s.number("width");
        taper = s.number("taper");
        opacity = s.number("opacity");
        head = FxParam.argb(s.get("color"));
        tail = FxParam.argb(s.get("accent"));
        alphaCurve = layer.curves().get("opacity");
        widthCurve = layer.curves().get("width");
        int size = history + 2;
        tick = new int[size];
        x = new double[size]; y = new double[size]; z = new double[size]; phase = new double[size];
    }

    public void clear() { first = count = 0; revision++; }
    public long revision() { return revision; }
    public int count() { return count; }
    private int slot(int index) { return (first + index) % tick.length; }
    public int tick(int i) { return tick[slot(i)]; }
    public double x(int i) { return x[slot(i)]; }
    public double y(int i) { return y[slot(i)]; }
    public double z(int i) { return z[slot(i)]; }
    public double phase(int i) { return phase[slot(i)]; }

    public void record(int at, double px, double py, double pz) {
        double next = 0;
        if (count != 0) {
            int last = slot(count - 1);
            if (at <= tick[last]) return;
            double length = length(px - x[last], py - y[last], pz - z[last]);
            if (at == tick[last] + 1 && length <= CUT) next = (phase[last] + length) % spacing;
        }
        checkpoint(at, px, py, pz, next);
    }

    public void checkpoint(int at, double px, double py, double pz, double residual) {
        if (at < 0 || at > FxTemplate.MAX_DURATION || (count > 0 && at <= tick(count - 1))
                || !Double.isFinite(px + py + pz + residual) || residual < 0 || residual >= spacing
                || Math.max(Math.max(Math.abs(px), Math.abs(py)), Math.abs(pz)) > 65_000_000) {
            throw new FxError("target", "target");
        }
        if (count == tick.length) {
            first = (first + 1) % tick.length;
            count--;
        }
        int i = slot(count++);
        tick[i] = at;
        x[i] = px; y[i] = py; z[i] = pz; phase[i] = residual;
        revision++;
    }

    public static int capacity(int history, double spacing) {
        return (history + 1) * (2 + (int) Math.ceil(CUT / spacing));
    }

    void sample(double at, FxFrame frame) {
        boolean connected = false;
        for (int j = 1; j < count; j++) {
            int a = slot(j - 1), b = slot(j);
            if (tick[a] >= at) break;
            if (tick[b] <= at - history) continue;
            double dx = x[b] - x[a], dy = y[b] - y[a], dz = z[b] - z[a];
            double length = length(dx, dy, dz);
            if (tick[b] != tick[a] + 1 || length > CUT) {
                connected = false;
                continue;
            }
            if (length < 1e-8) continue; // No births while stationary.
            double end = Math.min(1, at - tick[a]);
            double start = Math.max(0, at - history - tick[a]);
            if (!connected) {
                emit(frame, false, a, dx, dy, dz, start, at - tick[a] - start);
                connected = true;
            }
            for (double d = spacing - phase[a]; d < length * end - 1e-8; d += spacing) {
                double f = d / length;
                if (f > start + 1e-8) emit(frame, true, a, dx, dy, dz, f, at - tick[a] - f);
            }
            // Preserve turning points, even if two consecutive ticks cover less than one spacing.
            emit(frame, true, a, dx, dy, dz, end, at - tick[a] - end);
        }
    }

    private void emit(FxFrame frame, boolean join, int a, double dx, double dy, double dz, double f, double age) {
        double remaining = Math.max(0, 1 - age / history);
        double w = Math.pow(remaining, taper) * (widthCurve == null ? 1 : widthCurve.at(age));
        double alpha = Math.pow(remaining, opacity) * (alphaCurve == null ? 1 : alphaCurve.at(age));
        frame.strip(join, x[a] + dx * f, y[a] + dy * f, z[a] + dz * f,
                width * w, FxFrame.mix(tail, head, remaining), alpha);
    }

    private static double length(double x, double y, double z) { return Math.sqrt(x*x + y*y + z*z); }

    /** Seekable editor rehearsal. It moves, turns, holds, then jumps without touching any real entity. */
    public void rehearse(double at, int life) {
        clear();
        int end = Math.min((int) Math.ceil(at), life);
        for (int i = Math.max(0, (end - history - 1) / 100 * 100); i <= end; i++) {
            int part = i % 100;
            double a = Math.min(part, 76) * (2 * Math.PI / 76);
            double x = (i / 100 % 2 == 0 ? -2.12 : 2.12) * Math.cos(a);
            double y = 1.04 * Math.sin(2 * a);
            double z = .78 * Math.sin(a);
            // Skip an entry at the cut to prevent a link even for this small, framed preview.
            if (part == 99) continue;
            record(i, x, y, z);
        }
    }
}
