// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.Map;
import java.util.Set;

/** Centered offsets in the project basis. Spacing is a neighbour distance, including on a ring.
 * Only one child plan is compiled. Appending a sample copies its data, never its mutable identity. */
public final class FxFormation {
    public static final Set<String> OPTIONS = Set.of("copies", "layout", "spacing", "stagger");
    private final double[] x, y, z;
    private final int stagger;

    public FxFormation(FxSpec spec) {
        int n = spec.copies();
        x = new double[n]; y = new double[n]; z = new double[n];
        stagger = spec.ticks("stagger");
        if (n == 1) return;
        double gap = spec.number("spacing");
        double half = (n - 1) * .5;
        int columns = (int) Math.ceil(Math.sqrt(n));
        int rows = (n + columns - 1) / columns;
        for (int i = 0; i < n; i++) {
            switch (spec.get("layout")) {
                case "line" -> x[i] = (i - half) * gap;
                case "column" -> y[i] = (i - half) * gap;
                case "wall", "grid" -> {
                    int row = i / columns;
                    int width = Math.min(columns, n - row * columns);
                    x[i] = (i % columns - .5 * (width - 1)) * gap;
                    if ("grid".equals(spec.get("layout"))) z[i] = (row - .5 * (rows - 1)) * gap;
                    else y[i] = (.5 * (rows - 1) - row) * gap;
                }
                case "spiral" -> {
                    double theta = i * Math.PI * (3 - Math.sqrt(5));
                    double r = gap * .62 * Math.sqrt(i);
                    x[i] = Math.cos(theta) * r;
                    z[i] = Math.sin(theta) * r;
                }
                default -> {
                    double theta = i * FxPlan.TAU / n;
                    double r = gap * .5 / Math.sin(Math.PI / n);
                    x[i] = Math.cos(theta) * r;
                    z[i] = Math.sin(theta) * r;
                }
            }
        }
    }

    public double x(int i) { return x[i]; }
    public double y(int i) { return y[i]; }
    public double z(int i) { return z[i]; }

    static FxLayer unit(FxLayer layer) {
        FxSpec s = layer.spec();
        Map<String, String> args = s.parameters(false);
        OPTIONS.forEach(args::remove);
        return new FxLayer(layer.id(), 0, FxSpec.of(s.template(), args, s.seed()), layer.curves(), layer.repeat());
    }

    void write(FxPlan unit, FxFrame out, double time) {
        int duration = unit.layer().span();
        int first = stagger == 0 ? 0 : Math.max(0, 1 + (int) Math.floor((time - duration) / stagger));
        int last = stagger == 0 ? x.length : Math.min(x.length, 1 + (int) (time / stagger));
        FxFrame sample = null;
        for (int i = first; i < last; i++) {
            if (sample == null || stagger != 0) sample = unit.sample(time - i * stagger);
            if (sample.count() > 0) out.append(sample, x[i], y[i], z[i], stagger == 0 ? 1 : x.length);
        }
    }
}
