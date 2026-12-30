// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxPlan.TAU;

/** Analytic geometry. All marks live in the layer's local coordinate system. */
final class FxGeometry {
    static int capacity(FxSpec s) {
        int n = s.integer("count") + 1;
        return switch (s.template()) {
            case WEAVE -> s.integer("strands") * (n + s.integer("beads"));
            case SILK -> s.integer("lobes") * n * (FxSilk.SLICES * 2 + 3);
            case BOLT -> (1 + s.integer("forks")) * (n + 2);
            default -> throw new IllegalArgumentException("not procedural");
        };
    }

    // Euler circuit of Q4: every edge of the tesseract is traversed once, no false
    // connections. 4D rotation preserves vertices shared by four incident edges.
    private static final int[] Q4 = {0, 8, 10, 2, 6, 14, 10, 11, 3, 7, 15, 11, 9, 1, 5, 13, 9, 8, 12, 14, 15, 13, 12, 4, 6, 7, 5, 4, 0, 2, 3, 1, 0};
    private final FxSilk silk;
    private final FxOutline outline;
    private final String shape;
    private final int plane, segments, primary, accent, strands, lobes, twist, beads, seed;
    private final double r, h, width, size, spin, flow, bend, noise, refresh;
    private double u, v, w;
    private FxBoltNoise field;
    private final double[] sweep;
    private double sinDrift, sinTilt, cosTilt, sinAxis, cosAxis;

    void takeCache(FxGeometry previous) {
        if (previous != null && previous.field != null
                && silk == null && shape == null && seed == previous.seed
                && segments == previous.segments && strands == previous.strands) {
            field = previous.field;
            previous.field = null;
        }
    }

    FxGeometry(FxSpec spec) {
        shape = spec.get("shape");
        plane = switch (spec.get("plane")) { case "xz" -> 1; case "yz" -> 2; default -> 0; };
        boolean half = "half".equals(spec.get("quality"));
        segments = half ? (spec.integer("count") + 1) / 2 : spec.integer("count");
        primary = FxParam.argb(spec.get("color"));
        accent = FxParam.argb(spec.get("accent"));
        width = spec.number("width");
        seed = spec.seed();
        silk = spec.template() == FxTemplate.SILK ? new FxSilk(spec, segments, plane, primary, accent) : null;
        boolean bolt = spec.template() == FxTemplate.BOLT;
        r = bolt ? spec.number("reach") : spec.number("radius");
        h = bolt ? 0 : spec.number("depth");
        size = silk == null ? spec.number("size") : 0;
        strands = bolt ? spec.integer("forks") + 1 : silk == null ? spec.integer("strands") : 0;
        lobes = bolt ? 0 : spec.integer("lobes");
        twist = bolt || silk != null ? 0 : spec.integer("twist");
        outline = silk == null && !bolt ? FxOutline.make(shape, lobes, twist) : null;
        spin = bolt ? 0 : Math.toRadians(spec.number("spin")) * .05;
        flow = bolt ? 0 : Math.toRadians(spec.number("flow")) * .05;
        beads = bolt || silk != null ? 0 : spec.integer("beads");
        bend = bolt ? spec.number("bend") : 0;
        noise = bolt ? spec.number("noise") : 0;
        refresh = bolt ? spec.ticks("refresh") : 1;
        // Knot directions and rosette radii are identical across strands at a given station.
        sweep = strands > 1 && ("knot".equals(shape) || "rosette".equals(shape))
                ? new double[2 * (segments+1)] : null;
    }

    void write(FxFrame f, double tick, double alpha, double reveal) {
        if (alpha <= 0 || reveal <= 0) return;
        if (silk != null) silk.write(f, tick, alpha, reveal);
        else if (shape != null) weave(f, tick, alpha, reveal);
        else bolt(f, tick, alpha, reveal);
    }

    private void weave(FxFrame f, double t, double alpha, double reveal) {
        double rotation = spin * t, drift = flow * t;
        sinDrift = Math.sin(drift);
        int end = Math.max(1, (int) Math.ceil(segments * reveal));
        for (int i = 0; i < strands; i++) {
            double offset = TAU * i / strands;
            if ("tesseract".equals(shape)) {
                sinAxis = Math.sin(rotation + offset); cosAxis = Math.cos(rotation + offset);
                sinTilt = Math.sin(drift); cosTilt = Math.cos(drift);
            } else if (outline != null || "skyline".equals(shape) || "arch".equals(shape)) {
                sinAxis = Math.sin(rotation);
                cosAxis = Math.cos(rotation);
            } else if ("orbit".equals(shape) || "lissajous".equals(shape)) {
                boolean orbit = "orbit".equals(shape);
                double axis = orbit ? rotation + .5 * offset : rotation;
                sinAxis = Math.sin(axis);
                cosAxis = Math.cos(axis);
                if (orbit) {
                    double tilt = .4 + .76 * Math.sin(offset + .37 * drift);
                    sinTilt = Math.sin(tilt);
                    cosTilt = Math.cos(tilt);
                }
            }
            for (int j = 0; j <= end; j++) {
                double x = Math.min(reveal, (double) j / segments);
                double phase = TAU * x;
                position(x, phase, rotation, drift, offset, sweep == null ? -1 : 2*j);
                double beat = .5 + .5 * Math.cos(phase * lobes - 2 * drift + offset);
                double tint = .5 + .5 * Math.sin(phase * twist - drift + offset);
                int rgb = FxFrame.mix(primary, accent, tint);
                if (beat > .87) rgb = FxFrame.mix(rgb, rgb | 0xffffff, 3 * (beat - .87));
                line(f, j > 0, width * (.45 + .65 * beat), rgb, alpha * (.45 + .55 * beat));
            }
            for (int j = 0; j < beads; j++) {
                double x = (j + .16 * i) / beads + drift / TAU * .37;
                x -= Math.floor(x);
                if (x > reveal) continue;
                double phase = TAU * x;
                position(x, phase, rotation, drift, offset, -1);
                int rgb = FxFrame.mix(primary, accent, .5 + .5 * Math.sin(phase * twist - drift + offset));
                double taper = shape.equals("helix") ? Math.min(1, Math.min(x, 1-x)*15) : 1;
                dot(f, i * beads + j, size * (.77 + .28 * Math.cos(j * 3.1 + drift)),
                        FxFrame.mix(rgb, rgb | 0xffffff, .46), alpha * taper);
            }
        }
    }

    private void position(double x, double a, double rot, double drift, double offset, int station) {
        if (outline != null) {
            double phase = drift + offset + a * twist;
            double scale = r * (1 + (strands == 1 ? 0 : .05 * Math.cos(phase)));
            double px = outline.x(x) * scale, py = outline.y(x) * scale;
            u = px * cosAxis - py * sinAxis;
            v = px * sinAxis + py * cosAxis;
            w = h * Math.sin(phase);
            return;
        }
        double b = a * lobes + offset + .27 * sinDrift;
        double radius, angle;
        switch (shape) {
            case "tesseract" -> {
                int edge = Math.min(31, (int) (x * 32));
                double part = x * 32 - edge;
                int from = Q4[edge], to = Q4[edge + 1];
                double px = axis(from, to, 1, part), py = axis(from, to, 2, part);
                double pz = axis(from, to, 4, part), pw = axis(from, to, 8, part);
                double dx = px*cosAxis - pw*sinAxis, dw = px*sinAxis + pw*cosAxis;
                double dy = py*cosTilt - pz*sinTilt, dz = py*sinTilt + pz*cosTilt;
                double perspective = 1.86 / (4.15 - dw);
                u = r * dx * perspective;
                v = r * dy * perspective;
                w = h * dz * perspective;
                return;
            }
            case "arch" -> {
                double t = Math.PI * x;
                double lane = strands == 1 ? 0 : Math.cos(offset);
                double px = -r * Math.cos(t);
                double py = r * (Math.sin(t) * (.91 + .013*lane) - .38
                        + .012*Math.sin(t)*Math.sin(b + drift));
                u = px*cosAxis - py*sinAxis;
                v = px*sinAxis + py*cosAxis;
                w = h * (.84*lane + .08*Math.sin(a*twist+drift));
                return;
            }
            case "spire" -> {
                double roof = Math.pow(.5 + .5*Math.cos(a*lobes + drift*.12), 3);
                double tier = (1 - x) * (.31 + .42*roof) + .04;
                double theta = a*twist + offset + rot;
                u = r * tier * Math.cos(theta);
                v = r * (2*x-1);
                w = h * tier * Math.sin(theta);
                return;
            }
            case "mobius" -> {
                double strip = strands == 1 ? 1 : (offset / TAU * strands) * 2 / (strands-1) - 1;
                double phase = a * twist * .5 + drift;
                radius = r * (.73 + .26*strip*Math.cos(phase));
                angle = a + rot;
                w = h * strip * Math.sin(phase);
            }
            case "skyline" -> {
                int tower = Math.min(lobes-1, (int) (x*lobes));
                double part = 4*(x*lobes - tower), k = part < 1 ? .12 : part < 2 ? .12+.76*(part-1)
                        : part < 3 ? .88 : .88+.24*(part-3);
                double envelope = Math.max(0, Math.min(1, Math.min(part,3-part)));
                double amp = .36 + .48*(.5 + .5*Math.sin(tower*19.73+8.2*offset+twist))
                        + .73*Math.pow(.5+.5*Math.sin(tower*4.62+drift+offset),3);
                double px = r * (2*(tower+k)/lobes-1), py = r * (amp*envelope-.67);
                u = px*cosAxis - py*sinAxis;
                v = px*sinAxis + py*cosAxis;
                w = strands == 1 ? 0 : h * (2*(offset/TAU*strands)/(strands-1)-1);
                return;
            }
            case "helix" -> {
                radius = r * (.72 + .23 * Math.sin(b + drift));
                angle = a * twist + rot + offset;
                w = h * (2*x - 1);
            }
            case "rosette" -> {
                angle = a + rot + offset / lobes;
                if (station >= 0 && offset != 0) radius = sweep[station];
                else {
                    radius = r * (.62 + .33 * Math.cos(lobes * a + .5 * sinDrift) + .09 * Math.cos(twist * a + drift));
                    if (station >= 0) sweep[station] = radius;
                }
                w = h * (.4 * Math.sin(twist * a + offset) + .42 * Math.sin(b));
            }
            case "orbit" -> {
                double p = r * Math.cos(a) * (1 + .1 * Math.sin(b));
                double sin = Math.sin(a);
                double q = r * sin * cosTilt;
                u = p * cosAxis - q * sinAxis;
                v = p * sinAxis + q * cosAxis;
                w = h * sin * sinTilt + .19*h*Math.sin(twist*a + offset);
                return;
            }
            case "lissajous" -> {
                double p = r * Math.sin(lobes * a + offset + drift * .17);
                double q = r * Math.cos(twist * a + offset * .5);
                u = p * cosAxis - q * sinAxis;
                v = p * sinAxis + q * cosAxis;
                w = h * Math.sin((lobes + twist) * a + offset);
                return;
            }
            default -> {
                radius = r * (.72 + .31 * Math.cos(b));
                angle = twist * a + rot;
                w = h * Math.sin(b);
                if (station >= 0) {
                    if (offset == 0) {
                        sweep[station] = Math.cos(angle);
                        sweep[station+1] = Math.sin(angle);
                    }
                    u = radius * sweep[station];
                    v = radius * sweep[station+1];
                    return;
                }
            }
        }
        u = radius * Math.cos(angle);
        v = radius * Math.sin(angle);
    }

    private static double axis(int from, int to, int mask, double t) {
        double p = (from & mask) == 0 ? -1 : 1;
        return (from & mask) == (to & mask) ? p : p * (1-2*t);
    }

    private void bolt(FxFrame f, double t, double alpha, double reveal) {
        int branch = Math.max(3, segments / 3);
        int base = (segments+1) * 2;
        if (field == null) field = new FxBoltNoise(seed, base + (strands-1)*(branch+1)*3);
        int frame = (int) Math.floor(t / refresh);
        double mix = t / refresh - frame;
        mix = mix * mix * (3 - 2 * mix);
        for (int arm = 0; arm < strands; arm++) {
            boolean main = arm == 0;
            int root = main ? 0 : Math.max(1, Math.min(segments - 1, (int) ((.14 + .62 * arm / strands) * segments)));
            double origin = (double) root / segments;
            if (origin >= reveal) continue;
            ray(root, origin, frame, mix);
            double sx = u, sy = v, sz = w;
            double dx = (arm % 2 == 0 ? 1 : -1) * r * (.14 + .19 * Math.abs(field.random(arm, frame, 21)));
            double dz = field.random(arm, frame, 44) * r * .21;
            int count = main ? segments : branch;
            double progress = main ? reveal : Math.min(1, (reveal - origin) / .26);
            int stop = Math.max(1, (int) Math.ceil(count * progress));
            for (int i = 0; i <= stop; i++) {
                double grid = (double) i / count;
                boolean tip = progress < grid;
                double x = tip ? progress : grid;
                if (main) ray(tip ? -1 : i, x, frame, mix);
                else {
                    int slot = base + ((arm-1)*(branch+1)+i)*3;
                    double a = Math.sin(x * Math.PI) * .58 * noise;
                    u = sx + dx * x + a * field.sample(tip ? -1 : slot, x, frame, mix, arm * 10);
                    v = sy - x * r * .23 + a * field.sample(tip ? -1 : slot+1, x, frame, mix, arm * 10 + 1);
                    w = sz + dz * x + a * field.sample(tip ? -1 : slot+2, x, frame, mix, arm * 10 + 2);
                }
                double weight = main ? .85 + .19 * Math.sin(x * 37 - t) : .56 * (1 - x);
                int rgb = FxFrame.mix(primary, accent, main ? .17 + .12 * Math.sin(x*11+t) : .26 + .74 * x);
                line(f, i > 0, width * weight, rgb, alpha * (main ? 1 : 1 - x));
            }
            if (main) dot(f, 0, size * 1.5, primary, alpha);
            u = sx; v = sy; w = sz;
            dot(f, arm + 1, size * (main ? 1 : .52), primary, alpha);
        }
    }

    private void ray(int index, double x, int frame, double mix) {
        double profile = Math.sin(Math.PI*x);
        u = profile * (bend + noise * field.sample(index < 0 ? -1 : 2*index, x, frame, mix, 0));
        v = r * (.5 - x);
        w = profile * noise * field.sample(index < 0 ? -1 : 2*index+1, x, frame, mix, 1);
    }

    private void line(FxFrame f, boolean join, double size, int rgb, double alpha) {
        f.strip(join, plane == 2 ? w : u, plane == 1 ? w : plane == 2 ? u : v,
                plane == 0 ? w : v, size, rgb, alpha);
    }
    private void dot(FxFrame f, int i, double size, int rgb, double alpha) {
        double x = plane == 2 ? w : u, y = plane == 1 ? w : plane == 2 ? u : v, z = plane == 0 ? w : v;
        f.point(i, x, y, z, x, y, z, size, rgb, alpha);
    }
}
