// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxChannel.*;

/** Layer envelopes are sampled once per frame, not once per particle. */
final class FxAnimation {
    private final FxCurve[] curves = new FxCurve[FxChannel.values().length];
    private final double pulse;
    private final boolean transform;

    static FxAnimation compile(FxLayer layer) {
        if (layer.spec().number("pulse") == 0 && layer.curves().keySet().stream()
                .allMatch(k -> k.equals("opacity") || k.equals("width"))) return null;
        return new FxAnimation(layer);
    }
    private FxAnimation(FxLayer layer) {
        layer.curves().forEach((name, curve) -> curves[FxChannel.of(name).ordinal()] = curve);
        pulse = layer.spec().number("pulse") * FxPlan.TAU / 20;
        transform = curves[X.ordinal()] != null || curves[Y.ordinal()] != null || curves[Z.ordinal()] != null
                || curves[SCALE.ordinal()] != null || curves[YAW.ordinal()] != null
                || curves[PITCH.ordinal()] != null || curves[ROLL.ordinal()] != null;
    }
    private double value(FxChannel c, double t) { return c.sample(curves[c.ordinal()], t); }

    static int tint(int color, int multiplier) {
        int r = ((color >> 16 & 255) * (multiplier >> 16 & 255) + 127) / 255;
        int g = ((color >> 8 & 255) * (multiplier >> 8 & 255) + 127) / 255;
        int b = ((color & 255) * (multiplier & 255) + 127) / 255;
        return color & 0xff000000 | r << 16 | g << 8 | b;
    }

    void apply(FxFrame f, double t) {
        double scale = value(SCALE, t);
        float weight = (float) (scale * value(SIZE, t));
        double wave = pulse == 0 ? 1 : .7 + .3 * Math.cos(pulse * t);
        float alpha = (float) (value(ALPHA, t) * wave);
        int tint = (int) value(TINT, t);
        f.gain = (float) (value(GLOW, t) * wave);
        f.coverage = (float) value(SIZE, t);
        f.veilOpacity *= alpha;
        if (scale == 0 || alpha == 0) { f.clear(); return; }
        if (transform) f.pose.set(scale, value(ROLL, t), value(PITCH, t), value(YAW, t),
                value(X, t), value(Y, t), value(Z, t));
        if (!transform && weight == 1 && alpha == 1 && tint == 0xffffff) return;
        for (int i = 0; i < f.count(); i++) {
            if (transform) {
                f.pose.transform(f.x, f.y, f.z, i);
                if (f.kind[i] == FxFrame.POINT) f.pose.transform(f.previousX, f.previousY, f.previousZ, i);
                else {
                    // Ribbons and surface edges have no per-vertex velocity.
                    f.previousX[i] = f.x[i]; f.previousY[i] = f.y[i]; f.previousZ[i] = f.z[i];
                }
            }
            if (f.kind[i] <= FxFrame.LINE) f.size[i] *= weight;
            f.alpha[i] *= alpha;
            if (tint != 0xffffff) f.color[i] = tint(f.color[i], tint);
        }
    }
}
