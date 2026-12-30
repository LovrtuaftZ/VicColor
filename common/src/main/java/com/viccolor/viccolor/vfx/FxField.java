// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxPlan.TAU;

/**
 * Deterministic field parameters and software reference for the studio and fallback path.
 * A prefix of hashed indices is a representative sample regardless of the number of arms.
 * Keep coordinates, seed arithmetic and the order of the shape choices in sync with field.vsh.
 */
public final class FxField {
    public final int shape, arms, seed, stride, count;
    public final double radius, depth, turns, noise;
    public final String plane;
    private final int life, reveal, fade, primary, secondary, preview;
    private final double speed, rate, diameter;
    private final FxCurve opacity;
    private final FxAnimation animation;
    private final FxFrame envelope = new FxFrame(1);
    public final FxPose pose = envelope.pose;
    public double spin, flow, scale, size, alpha, gain;
    public int visible, color, accent;

    FxField(FxLayer layer) {
        FxSpec s = layer.spec();
        plane = s.get("plane");
        shape = s.template().fields().get("shape").choices().indexOf(s.get("shape"));
        arms = s.integer("arms");
        seed = s.seed();
        count = s.fieldPoints();
        stride = "half".equals(s.get("quality")) ? 2 : 1;
        preview = (s.peak() + stride - 1) / stride;
        life = s.life(); reveal = s.ticks("reveal"); fade = s.ticks("fade");
        radius = s.number("radius");
        depth = s.number("depth");
        turns = s.number("turns");
        noise = s.number("noise");
        speed = Math.toRadians(s.number("spin")) / 20;
        rate = Math.toRadians(s.number("flow")) / 20;
        diameter = s.number("size");
        primary = FxParam.argb(s.get("color"));
        secondary = FxParam.argb(s.get("accent"));
        opacity = layer.curves().get("opacity");
        animation = FxAnimation.compile(layer);
    }

    /** Time is local to one play of the layer, including any gap handled by FxLayer. */
    public boolean at(double t) {
        visible = 0;
        if (!(t >= 0 && t < life)) return false;
        double fadeFactor = fade == 0 || t <= life - fade ? 1 : (life - t) / fade;
        if (opacity != null) fadeFactor *= opacity.at(t);
        if (fadeFactor <= 0) return false;
        // One unit probe evaluates the very same transform, linear-light controls and keyframes
        // as all other layers. It is local storage and never becomes a rendered particle.
        envelope.clear();
        envelope.point(0, 0, 0, 0, 0, 0, 0, diameter, -1, fadeFactor);
        if (animation != null) animation.apply(envelope, t);
        if (envelope.count() == 0 || envelope.size[0] <= 0 || envelope.alpha[0] <= 0) return false;
        alpha = envelope.alpha[0]; size = envelope.size[0]; gain = envelope.gain;
        color = FxAnimation.tint(primary, envelope.color[0]);
        accent = FxAnimation.tint(secondary, envelope.color[0]);
        double x = pose.x(1,0,0) - pose.x(0,0,0), y = pose.y(1,0,0) - pose.y(0,0,0);
        double z = pose.z(1,0,0) - pose.z(0,0,0);
        scale = Math.sqrt(x*x + y*y + z*z);
        spin = t * speed; flow = t * rate;
        visible = reveal == 0 || t >= reveal ? count : (int) (count * (t / reveal));
        return visible > 0;
    }

    /** Includes the largest displacement over all modes and all allowed noise values. */
    public double bound(double distance, double pixel) {
        double x = pose.x(0,0,0), y = pose.y(0,0,0), z = pose.z(0,0,0);
        double body = scale * Math.hypot(2.2*radius, 1.5*depth);
        double r = Math.sqrt(x*x+y*y+z*z) + body;
        return r + 24 * Math.max(size, (Math.abs(distance) + r) * pixel) + .1;
    }

    static int hash(int x) {
        x ^= x >>> 16; x *= 0x7feb352d;
        x ^= x >>> 15; x *= 0x846ca68b;
        return x ^ (x >>> 16);
    }

    private static double unit(int h) { return (h >>> 8) * 0x1.0p-24; }

    void sample(FxFrame out, double t) {
        if (!at(t)) return;
        out.gain = (float) gain;
        int n = (int) Math.ceil((double) preview * visible / count);
        double weight = Math.min(size * Math.min(3, Math.pow((double) count / preview, .26)),
                1.45 * radius * scale / Math.sqrt(preview));
        double sampleEnergy = Math.max(.12, Math.min(1, radius * scale / (weight * Math.sqrt(preview))));
        for (int j = 0; j < n; j++) {
            int id = j * stride;
            int h = hash(id ^ seed);
            double u = unit(h), v = unit(hash(h + 0x9e3779b9));
            double w = 2 * unit(hash(h + 0x632be5ab)) - 1;
            double arm = TAU * Math.floor(unit(hash(h + 0x85157af5)) * arms) / arms;
            double m = 2 * v - 1, a = 0, r = 0, d = 0, shade = 0;
            double x = 0, y = 0;
            switch (shape) {
                case 0 -> { // Spiral arms with a cool outer halo
                    r = .84 * Math.sqrt(u) + .16 * u*u;
                    a = arm + spin + TAU*turns*(1-r)*(1-r) + .28*Math.sin(flow + 5*r)
                            + noise*m*(.32 + 2.8*Math.abs(w));
                    d = w*(.82 - .63*r) + .14*Math.sin(a*2 + flow);
                    shade = r + .19*m;
                }
                case 1 -> { // Accretion disc
                    r = .265 + .735*u*u;
                    a = arm + spin + turns*TAU*u + flow*(1-.18*u) + m*noise*2;
                    d = .78*w*u + .21*Math.cos(a+flow);
                    shade = .25 + .75*u + .17*m;
                }
                case 2 -> { // Braided torus
                    a = TAU*u + spin;
                    double b = arm + turns*TAU*u + flow + noise*m;
                    r = .72 + .24*Math.cos(b) + .09*noise*w;
                    d = Math.sin(b) * .9 + noise*w*.11;
                    shade = .5 + .5*Math.sin(b + a);
                }
                case 3 -> { // Geodesic spirals
                    double lat = Math.PI*u;
                    a = arm + spin + TAU*turns*u + .28*Math.sin(flow + lat*4) + noise*m;
                    r = Math.sin(lat) * (.98 + noise*w*.07);
                    d = Math.cos(lat);
                    shade = .5 + .46*Math.cos(lat*3 + arm + flow*.28);
                }
                case 4 -> { // Vertical double / multiple helix
                    double b = arm + TAU*turns*u + flow + noise*w;
                    r = .58 + .23*Math.sin(10*u + flow) + .14*m*noise;
                    x = Math.cos(b)*r; y = 2*u-1;
                    d = Math.sin(b)*r; shade = u + .18*m;
                }
                case 5 -> { // Undulating curtain
                    double b = TAU*turns*u + flow + arm*.15;
                    x = 2*u-1; y = .32*Math.sin(b) + .72*v*v - .32 + .12*noise*w;
                    d = .54*Math.cos(b) + .39*Math.cos(arm);
                    shade = v + .15*w;
                }
                case 6 -> { // Looping magnetic flares
                    double b = TAU*turns*u + flow;
                    r = .50 + (.46 + .07*Math.sin(b))*Math.sin(Math.PI*u)*v + noise*w*.06;
                    a = arm + spin + (u-.5)*TAU/arms + .19*Math.sin(b) + .12*noise*m;
                    d = .8*w*Math.sin(Math.PI*u) + .15*Math.cos(b);
                    shade = .2 + 1.6*(r-.48) + .12*w;
                }
                default -> { // Spherical fireworks with travelling fronts
                    double age = (flow + arm) / TAU + .16*u;
                    age -= Math.floor(age);
                    r = (1 - (1-age)*(1-age)) * (.53+.47*v);
                    a = spin + arm + turns*.54*age + noise*m;
                    d = w*r;
                    r *= Math.sqrt(1-w*w);
                    shade = age;
                }
            }
            if (shape == 4 || shape == 5) {
                double c = Math.cos(spin), s = Math.sin(spin);
                double oldX = x;
                x = c*oldX-s*y; y = s*oldX+c*y;
            } else {
                x = r*Math.cos(a);
                y = r*Math.sin(a);
            }
            x *= radius; y *= radius; d *= depth;
            double px = plane.equals("yz") ? d : x;
            double py = plane.equals("yz") ? x : plane.equals("xz") ? d : y;
            double pz = plane.equals("xy") || plane.equals("view") ? d : y;
            double fx = pose.x(px,py,pz), fy = pose.y(px,py,pz), fz = pose.z(px,py,pz);
            double spark = v > .986 ? 2.25 : .65 + .56*v;
            double light = (.35 + .65*v) * (shape == 7 ? 1 - shade*shade : 1);
            if (shape == 0) light *= (.38 + .62*r)*Math.min(1,(1-r)*6);
            out.point(id, fx, fy, fz, fx, fy, fz, weight * spark, FxFrame.mix(color, accent, shade), alpha * light * sampleEnergy);
        }
    }
}
