// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.SplittableRandom;
import static com.viccolor.viccolor.vfx.FxPlan.TAU;

/** A luminous aperture with twisted filaments, inclined orbits and advected stellar dust. */
final class RiftMesh {
    static final int STRANDS = 4;
    static final int RINGS = 5;
    static final int SEGMENTS = 144;
    private final int arms, count, primary, accent, stride, plane;
    private final double radius, turns, spin, width, depth, size, phase, veil;
    private final double[] a, b, c, d;

    RiftMesh(FxSpec s) {
        arms = s.integer("arms");
        count = s.integer("count");
        primary = FxParam.argb(s.get("color"));
        accent = FxParam.argb(s.get("accent"));
        stride = "half".equals(s.get("quality")) ? 2 : 1;
        plane = switch (s.get("plane")) {
            case "xz" -> 1;
            case "yz" -> 2;
            default -> 0;
        };
        radius = s.number("radius");
        turns = TAU * s.number("turns");
        spin = Math.toRadians(s.number("spin"));
        width = s.number("width");
        depth = s.number("depth");
        veil = s.number("veil") * Math.max(primary >>> 24, accent >>> 24) / 255;
        size = s.number("size");
        SplittableRandom random = new SplittableRandom(s.seed());
        phase = random.nextDouble() * TAU;
        a = new double[count]; b = new double[count]; c = new double[count]; d = new double[count];
        for (int i = 0; i < count; i++) {
            a[i] = random.nextDouble();
            b[i] = random.nextDouble();
            c[i] = random.nextDouble();
            d[i] = random.nextDouble();
        }
    }

    void write(FxFrame frame, double tick, double opacity, double reveal) {
        if (reveal <= 0 || opacity <= 0) return;
        double time = tick * .05;
        double scale = reveal * reveal * (3 - 2 * reveal);
        double rotation = phase + time * spin;
        double pulse = Math.sin(time * 2.5);
        double r = radius * scale;
        double w = width * scale;
        int segments = SEGMENTS / stride;
        frame.veilRadius = (float) (r * 1.39);
        frame.veilDepth = (float) (-depth * scale * 1.02);
        frame.veilOpacity = (float) (veil * opacity * scale);

        // Main ribbons, two loose threads and a sharp moving ridge share the same local centerline.
        for (int arm = 0; arm < arms; arm++) {
            double offset = TAU * arm / arms;
            double local = rotation + offset;
            double beat = offset * 3 + time * 2;
            for (int strand = 0; strand < STRANDS; strand++) {
                double edge = switch (strand) { case 1 -> -.64; case 2 -> .81; case 3 -> .23; default -> 0; };
                double thickness = switch (strand) { case 1 -> .047; case 2 -> .034; case 3 -> .16; default -> 1; };
                for (int j = 0; j <= segments; j++) {
                    double t = (double) j / segments;
                    double ridge = Math.sin(t * Math.PI);
                    double wave = Math.sin(beat - t * 15 + strand * .32);
                    double angle = local + turns * (1 - t) * (1 - .37 * t) + .085 * wave * ridge;
                    double dist = r * (.318 + t * (.64 + .07 * Math.cos(beat)) + .024 * ridge * wave)
                            + w * ridge * edge * (.65 + .35 * Math.sin(t * 23 - beat));
                    double z = depth * scale * ((t - 1) * (.58 + .2 * wave) + .2 * Math.sin(t * 8 + beat) * ridge);
                    double thicknessHere = w * thickness * (.12 + .88 * ridge) * (1.1 + .26 * wave);
                    int color = FxFrame.mix(primary, accent, .5 - .5 * Math.cos(t * 4 + offset - time * .72));
                    if (strand == 3) color = bright(color, .52);
                    double light = (strand == 0 ? .29 : .88) * (.65 + .35 * Math.sin(t * 20 - time * 5 + offset));
                    strip(frame, j, angle, dist, z, thicknessHere, color, opacity * light * Math.min(1, 7 * (1 - t)));
                }
            }
        }

        // Aperture, lens caustic and two non-coplanar orbital paths.
        for (int ring = 0; ring < RINGS; ring++) {
            for (int j = 0; j <= segments; j++) {
                double theta = TAU * j / segments;
                double angle = theta + rotation * (ring < 3 ? .3 : -.42) + ring * 1.67;
                double ripple = Math.sin(theta * 6 + time * 2.4);
                double dist, z, line, brightness;
                if (ring < 3) {
                    dist = r * (.306 + ring * .024 + .005 * ripple + .009 * pulse);
                    z = depth * scale * (-.58 + .05 * Math.sin(3 * theta - time));
                    line = w * (ring == 0 ? .18 : ring == 1 ? .62 : .035);
                    brightness = ring == 0 ? .96 : ring == 1 ? .36 : .78;
                } else {
                    dist = r * (.89 + .11 * (ring - 3) + .17 * Math.cos(2 * theta + time * .6));
                    z = depth * scale * (.82 + .15 * (ring - 3)) * Math.sin(theta + time * .3);
                    line = w * (.048 + .022 * ripple);
                    brightness = .33 + .31 * Math.cos(theta * 3 - time * 2);
                }
                int tint = FxFrame.mix(primary, accent, .5 + .5 * Math.sin(angle * 2 - rotation));
                strip(frame, j, angle, dist, z, line, ring == 0 ? bright(tint, .62) : tint, brightness * opacity);
            }
        }
        for (int i = 0; i < count; i += stride) {
            double u = (a[i] + time * (.12 + .21 * c[i])) % 1;
            double envelope = Math.sin(u * Math.PI);
            double angle = rotation + turns * (1 - u) + Math.floor(b[i] * arms) * TAU / arms
                    + (d[i] - .5) * (1.6 + u * 2);
            double dist = r * (.31 + u * (.43 + c[i] * .68));
            double z = depth * scale * (.6 * (u - 1) + (b[i] - .5) * 1.35);
            double scintillation = .75 + .25 * Math.sin(i + time * (3 + 4 * c[i]));
            double pointSize = size * scale * (.23 + 1.12 * Math.pow(c[i], 4)) * scintillation;
            int tint = FxFrame.mix(primary, accent, b[i]);
            // Six large guide stars travel with the aperture and the two outer orbits.
            if (i < 6) {
                boolean inner = i < 3;
                angle = i * TAU / 3 + rotation * (inner ? 1 : -.56);
                dist = r * (inner ? .323 : .88 + .09 * Math.cos(angle * 2));
                z = depth * scale * (inner ? -.58 : .63 * Math.sin(angle));
                pointSize = size * scale * (inner ? 2.8 : 4.2) * scintillation;
                tint = bright(i % 2 == 0 ? primary : accent, .48);
                envelope = 1;
            }
            double x = Math.cos(angle) * dist, y = Math.sin(angle) * dist;
            double px = plane == 2 ? z : x, py = plane == 1 ? z : plane == 2 ? x : y, pz = plane == 0 ? z : y;
            frame.point(i, px, py, pz, px, py, pz, pointSize, tint, opacity * envelope);
        }
    }

    private void strip(FxFrame frame, int j, double angle, double dist, double z, double width,
                       int color, double alpha) {
        double x = Math.cos(angle) * dist, y = Math.sin(angle) * dist;
        frame.strip(j != 0, plane == 2 ? z : x, plane == 1 ? z : plane == 2 ? x : y,
                plane == 0 ? z : y, width, color, alpha);
    }

    private static int bright(int color, double t) { return FxFrame.mix(color, color | 0xffffff, t); }
}
