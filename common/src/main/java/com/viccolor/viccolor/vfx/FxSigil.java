// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.SplittableRandom;

/** A vector engraving. Build strokes once and animate three concentric carriers. All line
 * breaks are explicit, including where the reveal wipes through a closed path. */
final class FxSigil {
    private static final double TAU = FxPlan.TAU;
    private final FxFrame ink;
    private final byte[] carrier;
    private final float[] onset;
    private final double[] cos = new double[3], sin = new double[3];
    private final double spin, flow, radius, size, width;
    private final int primary, accent, sides, detail;
    private final String plane;
    private int group;
    private double origin, span;

    static int capacity(FxSpec s) {
        // Seven full circles, ticks, a maximum of 12 strokes per rune and 60 samples per petal.
        return 8 * (segments(s) + 1) + 80 + 64 * s.integer("lobes") + 16 * s.integer("runes");
    }

    private static int segments(FxSpec s) { return "half".equals(s.get("quality")) ? 96 : 192; }

    FxSigil(FxSpec s) {
        ink = new FxFrame(s.peak());
        carrier = new byte[s.peak()];
        onset = new float[s.peak()];
        radius = s.number("radius"); width = s.number("width"); size = s.number("size");
        primary = FxParam.argb(s.get("color")); accent = FxParam.argb(s.get("accent"));
        plane = s.get("plane"); sides = s.integer("lobes"); detail = segments(s);
        spin = Math.toRadians(s.number("spin")) / 20;
        flow = Math.toRadians(s.number("flow")) / 20;
        build(s.get("shape"), s.integer("runes"), s.seed());
    }

    private void build(String shape, int runes, int seed) {
        // Rotating outer bezel and a separately driven calligraphic track.
        track(0, .03, .54);
        circle(1, 1.3, primary);
        circle(.975, .52, accent);
        circle(.813, .88, primary);
        track(1, .22, .72);
        SplittableRandom random = new SplittableRandom(seed);
        for (int i = 0; i < runes; i++) {
            double a = (i + .5) * TAU / runes;
            double t = (double) i / runes;
            // Keep glyphs separated even when the dial carries 96 of them.
            rune(random.nextInt(12), a, Math.min(.042, 1.6 / runes), t);
            polar(false, .959, a, .64, primary, t);
            polar(true, .969, a, .64, primary, t);
        }
        track(0, 0, .7);
        for (int i = 0; i < sides * 4; i++) {
            double a = TAU * i / (sides * 4);
            double t = (double) i / (sides * 4);
            polar(false, i % 4 == 0 ? .74 : .78, a, .8, accent, t);
            polar(true, .803, a, .8, primary, t);
            if (i % 4 == 0) jewel(.995, a, .9, primary, t);
        }
        track(2, .04, .67);
        switch (shape) {
            case "mandala" -> petals();
            case "eclipse" -> moons();
            case "covenant" -> covenant();
            default -> compass();
        }
        // A stationary optical centre, with a moving inner compass.
        track(1, 0, .34);
        circle(.199, 1, primary);
        circle(.166, .52, accent);
        for (int i = 0; i < sides; i++) {
            double a = TAU * i / sides;
            polar(false, .083, a, .7, primary, .1);
            polar(true, .155, a - Math.PI / sides, .85, primary, .3);
            polar(true, .083, a - TAU / sides, .7, accent, .5);
        }
        jewel(0, 0, 1.7, primary, 0);
    }

    private void compass() {
        circle(.52, .65, accent);
        for (int i = 0; i < sides; i++) {
            double a = i * TAU / sides;
            for (int dir = -1; dir <= 1; dir += 2) {
                double b = a + dir * Math.PI / sides;
                polar(false, .205, a, .48, primary, 0);
                polar(true, .38, b, .83, accent, .22);
                polar(true, .751, a, 1.24, primary, .62);
                polar(true, .298, a + dir * TAU / sides, .71, accent, 1);
            }
            jewel(.75, a, .97, primary, .61);
        }
    }

    private void covenant() {
        circle(.69, .56, accent);
        int jump = Math.max(1, (sides - 1) / 2);
        for (int i = 0; i < sides; i++) {
            double a = i * TAU / sides;
            for (int k = 0; k < 2; k++) {
                double b = a + k * Math.PI / sides;
                polar(false, .683, b, 1.1, primary, 0);
                polar(true, .683, b + jump * TAU / sides, 1.1, k == 0 ? primary : accent, .34);
            }
            double x = .69 * Math.cos(a), y = .69 * Math.sin(a);
            int n = detail / 8;
            for (int k = 0; k <= n; k++) {
                double b = TAU * k / n;
                stroke(k != 0, x + .077 * Math.cos(b), y + .077 * Math.sin(b), .8, primary, .48 + .5 * k / n);
            }
            jewel(.69, a, 1, accent, .51);
        }
    }

    private void petals() {
        circle(.63, .48, accent);
        for (int i = 0; i < sides; i++) {
            double a = i * TAU / sides;
            int n = detail / 8;
            for (int k = 0; k <= 2*n; k++) {
                double u = (double) k / (2*n), t = Math.sin(u * Math.PI);
                polar(k != 0, .18 + .58*t*t, a + 4.35 * Math.sin(TAU*u) / sides,
                        .48 + t*.65, FxFrame.mix(accent, primary, t*t), t*.96);
            }
            jewel(.762, a, 1, primary, .91);
        }
    }

    private void moons() {
        circle(.569, .72, primary);
        circle(.373, .61, accent);
        for (int i = 0; i < sides; i++) {
            double a = i * TAU / sides;
            int n = detail / 8;
            double cs = Math.cos(a), sn = Math.sin(a);
            for (int k = 0; k <= 2*n; k++) {
                double b = Math.PI * k / n;
                double r = .568 + (k < n ? .183 : -.084) * Math.sin(b);
                double v = Math.min(.27, 1.35 / sides) * Math.cos(b);
                stroke(k != 0, cs*r - sn*v, sn*r + cs*v, .93,
                        FxFrame.mix(primary, accent, .5 - .5 * Math.cos(b)), (double) k / (2*n));
            }
            jewel(.374, a, .87, primary, .55);
        }
    }

    // Pen paths across a 3 x 3 grid. Vertical strokes point radially outward.
    private static final String[] GLYPHS = {
            "17028", "03648", "04752", "15371", "0724", "15730",
            "04278", "7351", "04762", "13752", "04682", "64153"
    };

    private void rune(int id, double a, double w, double phase) {
        double cs = Math.cos(a), sn = Math.sin(a);
        String glyph = GLYPHS[id];
        for (int j = 0; j < glyph.length(); j++) {
            int cell = glyph.charAt(j) - '0';
            double r = .888 + (cell / 3 - 1) * .047;
            double v = (cell % 3 - 1) * w;
            stroke(j != 0, cs*r - sn*v, sn*r + cs*v, .74, id % 3 == 0 ? accent : primary, phase);
        }
    }

    private void track(int i, double start, double duration) { group = i; origin = start; span = duration; }
    private void circle(double r, double w, int color) {
        int n = r <= .4 ? detail/2 : detail;
        for (int i = 0; i <= n; i++)
            polar(i != 0, r, TAU * i / n, w, color, (double) i/n);
    }
    private void polar(boolean join, double r, double a, double w, int color, double t) {
        stroke(join, r * Math.cos(a), r * Math.sin(a), w, color, t);
    }
    private void stamp(double t) {
        int i = ink.count();
        carrier[i] = (byte) group;
        onset[i] = (float) (origin + t * span);
    }
    private void stroke(boolean join, double x, double y, double w, int color, double t) {
        stamp(t);
        ink.strip(join, x * radius, y * radius, 0, w * width, color, 1);
    }
    private void jewel(double r, double a, double factor, int color, double t) {
        stamp(t);
        double x = radius * r * Math.cos(a), y = radius * r * Math.sin(a);
        ink.point(ink.count(), x, y, 0, x, y, 0, size * factor, color, 1);
    }

    void write(FxFrame out, double time, double alpha, double reveal) {
        for (int j = 0; j < 3; j++) {
            double a = (j == 0 ? spin : j == 1 ? flow : spin - flow * .38) * time;
            cos[j] = Math.cos(a);
            sin[j] = Math.sin(a);
        }
        boolean last = false;
        boolean yz = plane.equals("yz"), xz = plane.equals("xz");
        for (int i = 0; i < ink.count(); i++) {
            if (onset[i] >= reveal) { last = false; continue; }
            int g = carrier[i];
            double u = ink.x[i] * cos[g] - ink.y[i] * sin[g];
            double v = ink.x[i] * sin[g] + ink.y[i] * cos[g];
            double x = yz ? 0 : u, y = yz ? u : xz ? 0 : v, z = xz || yz ? v : 0;
            double strength = alpha * Math.min(1, (reveal - onset[i]) * 18);
            if (ink.kind[i] == FxFrame.POINT) {
                out.point(i, x, y, z, x, y, z, ink.size[i], ink.color[i], strength);
            } else {
                out.strip(last && ink.kind[i] == FxFrame.LINE, x, y, z, ink.size[i], ink.color[i], strength);
            }
            last = true;
        }
    }
}
