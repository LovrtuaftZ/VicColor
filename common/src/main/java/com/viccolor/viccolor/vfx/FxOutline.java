// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxPlan.TAU;

/** Closed paths in a unit disc. Both moving beads and partial strokes sample the same path. */
final class FxOutline {
    private final double[] xs, ys;

    static FxOutline make(String shape, int lobes, int twist) {
        return switch (shape) {
            case "chevron" -> new FxOutline(
                    new double[]{-1, 0, 1, 1, 0, -1},
                    new double[]{-.25, .66, -.25, -.65, .18, -.65});
            case "cross" -> {
                double t = Math.min(.72, .21 + .055 * twist);
                yield new FxOutline(
                        new double[]{-t, t, t, 1, 1, t, t, -t, -t, -1, -1, -t},
                        new double[]{1, 1, t, t, -t, -t, -1, -1, -t, -t, t, t});
            }
            case "heart", "crescent", "starpath" -> new FxOutline(shape, lobes, twist);
            default -> null;
        };
    }

    private FxOutline(double[] xs, double[] ys) {
        this.xs = xs;
        this.ys = ys;
    }

    private FxOutline(String shape, int lobes, int twist) {
        int length = "starpath".equals(shape) ? 2 * Math.max(3, lobes) : 512;
        xs = new double[length];
        ys = new double[length];
        for (int i = 0; i < length; i++) {
            double a = TAU * i / length;
            double s = Math.sin(a), c = Math.cos(a);
            switch (shape) {
                case "heart" -> {
                    xs[i] = s*s*s;
                    ys[i] = (13*c - 5*Math.cos(2*a) - 2*Math.cos(3*a) - Math.cos(4*a) + 2.5) / 16;
                }
                case "crescent" -> {
                    // Two arcs meet tangentially at the tips. Width grows with the twist control.
                    xs[i] = Math.abs(s) * (s >= 0 ? 1 : Math.max(-.6, .94 - .13*twist)) - .5;
                    ys[i] = c;
                }
                default -> {
                    double radius = (i & 1) == 0 ? 1 : Math.min(.9, .24 + .06*twist);
                    xs[i] = radius*s;
                    ys[i] = radius*c;
                }
            }
        }
    }

    double x(double t) { return sample(xs, t); }
    double y(double t) { return sample(ys, t); }

    private static double sample(double[] points, double t) {
        double p = t * points.length;
        int a = (int) p;
        if (a >= points.length) return points[0];
        int b = a + 1 == points.length ? 0 : a + 1;
        return points[a] + (points[b] - points[a]) * (p - a);
    }
}
