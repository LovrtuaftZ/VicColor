// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.HashMap;
import java.util.List;
import org.joml.Matrix3f;
import net.minecraft.util.Mth;

/** Camera-plane translation measured from the press, never from the last rounded key. */
final class FxTranslate {
    private static final FxChannel[] AXES = {FxChannel.X, FxChannel.Y, FxChannel.Z};
    private final FxLayer source;
    private final int local;
    private final double downX, downY;
    private final double[] right, up;
    private FxChannel main;

    FxTranslate(FxLayer layer, int time, double mouseX, double mouseY, Matrix3f m, double center,
                double distance, double focal) {
        source = layer;
        local = (int) layer.localTime(time);
        if (local < 0) throw new FxError(layer.id(), "off_clip");
        downX = mouseX;
        downY = mouseY;
        double depth = distance - m.m02*value(0) - m.m12*(value(1)-center) - m.m22*value(2);
        double scale = Math.max(.025, depth)/focal;
        // Transpose the orthogonal view basis to map screen motion into layer coordinates.
        right = new double[]{m.m00*scale, m.m10*scale, m.m20*scale};
        up = new double[]{m.m01*scale, m.m11*scale, m.m21*scale};
    }

    private double value(int axis) {
        FxChannel c = AXES[axis];
        return c.sample(source.curves().get(c.id()), local);
    }

    FxChannel main() { return main; }
    int tick() { return local; }

    FxLayer at(double x, double y, boolean snap) {
        var curves = new HashMap<>(source.curves());
        FxChannel changed = null;
        double biggest = 0;
        for (int i = 0; i < AXES.length; i++) {
            FxChannel c = AXES[i];
            double delta = (x-downX)*right[i] - (y-downY)*up[i];
            if (Math.abs(delta) < .0005) continue;
            double step = snap ? 4 : 1000;
            double point = Mth.clamp(Math.round((value(i)+delta)*step)/step, c.min, c.max);
            if (Math.abs(point-value(i)) < .000001) continue;
            FxCurve curve = curves.get(c.id());
            FxCurve.Ease ease = FxCurve.Ease.SMOOTH;
            if (curve != null) {
                int k = curve.lowerBound(local);
                if (k < curve.keys().size() && curve.keys().get(k).tick() == local) ease = curve.keys().get(k).ease();
            } else if (local > 0) {
                // The first move away from the start creates an actual motion from the origin.
                curve = new FxCurve(List.of(new FxCurve.Key(0, 0, ease)));
            }
            var key = new FxCurve.Key(local, point, ease);
            curves.put(c.id(), curve == null ? new FxCurve(List.of(key)) : curve.put(key));
            if (Math.abs(delta) > biggest) { biggest = Math.abs(delta); changed = c; }
        }
        FxLayer result = changed == null ? source : new FxLayer(source.id(), source.start(), source.spec(), curves, source.repeat());
        main = changed;
        return result;
    }
}
