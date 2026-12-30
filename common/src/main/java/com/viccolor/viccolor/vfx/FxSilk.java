// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxPlan.TAU;

/**
 * Parametric, double-sided surface patches. Adjacent strips read the same cross-section
 * samples, so twisting or orbiting the camera never opens holes between them.
 */
final class FxSilk {
    static final int SLICES = 4;
    private final String shape;
    private final int n, plane, primary, accent, count;
    private final double r, h, width, bend, twist, spin, flow;
    private final double[] x, y, z;
    private final int[] colors;
    private final double[] alpha;
    private final int[] texture;
    private final double[] arch, profile, pulse;
    private double ca, sa, growth, opacity;

    FxSilk(FxSpec s, int n, int plane, int primary, int accent) {
        this.n = n;
        this.plane = plane;
        this.primary = primary;
        this.accent = accent;
        count = s.integer("lobes");
        r = s.number("radius");
        h = s.number("depth");
        width = s.number("width");
        bend = s.number("bend");
        twist = TAU * s.number("twist");
        spin = Math.toRadians(s.number("spin")) * .05;
        flow = Math.toRadians(s.number("flow")) * .05;
        shape = s.get("shape");
        int samples = (n + 1) * (SLICES + 1);
        x = new double[samples]; y = new double[samples]; z = new double[samples];
        colors = new int[samples]; alpha = new double[samples];
        texture = new int[n + 1];
        arch = new double[n + 1];
        profile = new double[n + 1];
        pulse = new double[n + 1];
        double exponent = switch (shape) { case "aurora" -> .44; case "wings" -> .7; default -> .74; };
        for (int i = 0; i <= n; i++) {
            double u = (double) i/n;
            texture[i] = (int) Math.round(u * 65535);
            arch[i] = Math.sin(Math.PI*u);
            profile[i] = Math.pow(arch[i],exponent);
        }
    }

    void write(FxFrame f, double t, double opacity, double reveal) {
        double phase = flow * t, rotation = spin * t;
        growth = reveal * reveal * (3 - 2 * reveal);
        this.opacity = opacity * growth;
        ca = Math.cos(rotation);
        sa = Math.sin(rotation);
        for (int arm = 0; arm < count; arm++) {
            double theta = TAU * arm / count;
            double wave = Math.sin(phase + theta * 2);
            double side = (arm & 1) == 0 ? 1 : -1;
            double p = (arm / 2 + .5) / ((count+1)/2);
            double tilt = 1.08 - p * 2.31;
            double cosTilt = Math.cos(tilt), sinTilt = Math.sin(tilt);
            double span = .9 + .25 * Math.cos(p*5.2) + .18 * Math.sin(7*p);
            // Each longitudinal station shares five transverse samples and three rim lines.
            // Evaluate the expensive shape functions at their actual rate, once per station.
            for (int i = 0; i <= n; i++) {
                double u = (double) i / n;
                double arch = this.arch[i];
                double strength = (.55 + .45 * arch) * (.88 + .12 * Math.cos(phase + u*9 + theta));
                pulse[i] = .73 + .24*Math.cos(phase*2 - u*13 + theta);
                switch (shape) {
                    case "koi" -> koi(i, arm, side, u, phase, strength);
                    case "jelly" -> jelly(i, arm, theta, u, phase, strength);
                    case "fan" -> fan(i, arm, u, phase, strength);
                    case "aurora" -> {
                        double lane = (arm + .5) / count - .5;
                        double a = r * (2*u - 1);
                        double shift = .76 * lane + .19 * Math.sin(7*u + theta*.4 + phase*.54)
                                + .09 * Math.cos(17*u + twist * u + phase);
                        double lift = bend * Math.cos(5*u + theta + phase*.7);
                        strength *= profile[i] * (.61 + .39 * Math.cos(47*u + phase*2 + theta));
                        for (int j=0; j<=SLICES; j++) {
                            double v = 2.0 * j / SLICES - 1;
                            double b = r * (shift + v*width*.03);
                            double d = h * (lift + v * width * (.73 + .22*wave) + .14*Math.sin(16*u - phase + v*twist));
                            double tint = .5 + .48*Math.sin(v*1.4 + u*4 + phase*.4 + theta*.33);
                            point(i,j,a,b,d,v*v,tint,strength);
                        }
                    }
                    case "wings" -> {
                        double extent = r * u * span;
                        double beat = .16 + .75 * Math.cos(phase) + .19*twist*u;
                        double cb = Math.cos(beat), sb = Math.sin(beat);
                        double tint = .5 - .5*Math.cos(3*u + 1.7*p);
                        // Fade the converging roots before overlapping feathers saturate the thorax.
                        strength *= Math.min(1, u*u*3.5);
                        for (int j=0; j<=SLICES; j++) {
                            double v = 2.0 * j / SLICES - 1, edge = v*v;
                            double feather = r * width * v * profile[i] * 2.05 / count;
                            double wing = extent * cosTilt - feather * sinTilt;
                            double a = side * wing * cb;
                            double b = extent * sinTilt + feather * cosTilt;
                            double d = h * (wing / r * sb + bend * arch * (.44 + .31 * edge));
                            point(i,j,a,b,d,edge,tint,strength);
                        }
                    }
                    case "dome" -> {
                        double latitude = u * Math.PI * .5;
                        double wobble = .14 * bend * Math.sin(phase + u*8 + theta);
                        double radius = r * Math.sin(latitude) * (1 + .08*wave*arch);
                        double top = Math.cos(latitude);
                        double tint = .5 - .5 * Math.cos(Math.PI*u + .33 * wave);
                        for (int j=0; j<=SLICES; j++) {
                            double v = 2.0 * j / SLICES - 1, edge = v*v;
                            double azimuth = theta + twist * u + v * Math.PI * width/count + wobble;
                            double d = h * (top + .19*bend*arch * (1 - edge) + .06 * wave);
                            point(i,j,radius*Math.cos(azimuth),radius*Math.sin(azimuth),d,edge,tint,strength);
                        }
                    }
                    case "tide" -> {
                        for (int j=0; j<=SLICES; j++) {
                            double v = 2.0 * j / SLICES - 1;
                            double lane = (arm + .5 + .5*v*width) / count;
                            double azimuth = u * TAU + twist*lane;
                            double radius = r * (.12 + .9*lane);
                            double d = h * (.41 * Math.sin(phase + 9*lane + 2*azimuth) + .36*bend*Math.cos(3*azimuth - phase));
                            double tint = .5 - .5*Math.cos(9*lane - phase + 3*azimuth);
                            point(i,j,radius*Math.cos(azimuth),radius*Math.sin(azimuth),d,v*v,tint,strength*.79);
                        }
                    }
                    default -> {
                        // Petal midrib bends upward, lips curl back and the tips taper to one vertex.
                        double azimuth = theta + twist * u * (.8 + .2 * wave);
                        double cos = Math.cos(azimuth), sin = Math.sin(azimuth);
                        double breadth = r * width * Math.sin(Math.PI/count) * 1.06 * profile[i] * (.48 + .73*u);
                        double length = r * (.035 + u * (.94 + .06*wave));
                        double lift = bend*arch + .63*u*u + .13 * wave * u;
                        double ripple = .16 * Math.cos(phase*1.5 + u*7);
                        double tint = .5 - .5 * Math.cos(Math.PI*u + .33 * wave);
                        strength *= .12 + .88 * u;
                        for (int j=0; j<=SLICES; j++) {
                            double v = 2.0 * j / SLICES - 1, edge = v*v;
                            double distance = length - .12*edge*breadth;
                            double a = distance * cos - v * breadth * sin;
                            double b = distance * sin + v * breadth * cos;
                            double d = h * (lift + .19 * arch * edge + ripple * (1-edge) * u);
                            point(i,j,a,b,d,edge,tint,strength);
                        }
                    }
                }
            }
            emit(f);
        }
    }

    // One travelling wave runs through the spine, the forked tail and the trailing fins.
    // Every pair of patches adds a detail. Even at two lobes the body remains closed.
    private void koi(int i, int arm, double side, double u, double phase, double strength) {
        int pair = arm / 2;
        double t = switch (pair) {
            case 0 -> .72*u;
            case 1 -> .69 + .37*u;
            case 2 -> .2 + .25*u;
            case 3 -> .42 + .29*u;
            case 4 -> .098 + .042*u;
            default -> .025 + (.27 + .056*(pair-5))*u;
        };
        double wave = 7.3*t - phase;
        double sway = bend * (.04 + .29*t*t) * Math.sin(wave);
        double lift = .14*Math.sin(wave - .8) + .12*twist*t*Math.cos(wave);
        double length = .92 - 1.83*t;
        double b = 0, d = 0, tint = 0;
        double flutter = Math.cos(phase*1.4 - 5*u);
        for (int j=0; j<=SLICES; j++) {
            double v = 2.0*j/SLICES - 1, edge = v*v;
            double a = length, weight = strength;
            switch (pair) {
                case 0 -> {
                    double latitude = Math.PI * .5 * v;
                    double girth = .29 * Math.sqrt(Math.max(0, 1 - (2*u-1)*(2*u-1)))
                            * (1.12 - .91*u) + .04*u;
                    b = girth * Math.sin(latitude);
                    d = side * girth * Math.cos(latitude) * 1.7;
                    // Soft patches of pigment move with the skin, not with the camera.
                    double patch = Math.sin(17*u + 2*v) + .53*Math.sin(27*u - 4*v);
                    tint = .08 + .88 * Math.max(0, Math.min(1, .5 + 1.8*patch));
                    weight *= 1.45;
                }
                case 1 -> {
                    double split = u*u*(1 - .19*edge);
                    a += .12*arch[i]*v + .16*split*edge;
                    b = side * (.024 + .31*u + .07*flutter*u + v*(.034 + .26*profile[i]*u));
                    d = (.37 + .12*v) * u * flutter + .25*profile[i]*v;
                    tint = .12 + .86*u;
                    weight *= 1 - .47*u;
                }
                case 2, 3 -> {
                    double front = pair == 2 ? 1 : .61;
                    a += v*.16*profile[i]*front;
                    b = side*front*(.14 + .31*u + .13*arch[i] + .046*flutter*u);
                    d = u*(.42*flutter + .25*v) - .15*arch[i];
                    tint = .22 + .74*u;
                    weight *= profile[i];
                }
                case 4 -> {
                    // Small contrasting eye spots.
                    b = side*(.151 + .026*v*profile[i]);
                    d = .245;
                    tint = 1;
                    weight *= 2;
                }
                default -> {
                    b = side * (.083 + (.47 + .034*pair)*u + .08*Math.sin(wave + pair)*u
                            + .012*profile[i]*v);
                    d = .33*u*Math.sin(wave + pair);
                    tint = .86;
                    weight *= (1 - u*u)*.78;
                }
            }
            point(i, j, r*a, r*(sway + b*width), h*(lift+d), edge, tint, weight);
        }
    }

    private void jelly(int i, int arm, double theta, double u, double phase, double strength) {
        int bell = (count+1)/2;
        double breath = Math.cos(phase);
        if (arm < bell) {
            double arc = 1.81*u;
            double radius = r*(1 + .13*breath)*Math.sin(arc);
            for (int j=0; j<=SLICES; j++) {
                double v = 2.0*j/SLICES - 1;
                double angle = TAU * arm/bell + v*Math.PI/bell + twist*u*.09;
                double pleat = 1 + .055*Math.cos(Math.PI*v)*u;
                double lift = r*(.82 - .11*breath)*Math.cos(arc) + .08*r*u*u*Math.cos(Math.PI*2*v);
                point(i,j,radius*pleat*Math.cos(angle),radius*pleat*Math.sin(angle),lift,
                        v*v,u*u,strength * (.39 + .79*u));
            }
        } else {
            double azimuth = TAU*(arm-bell)/(count-bell);
            double wave = 8*u - phase + theta;
            double lane = .69 + .16*Math.cos(azimuth*3);
            double reach = .8 + .19*Math.sin(azimuth*5 + .7);
            double radius = r * (lane*(1 + .13*breath) + .23*u*bend*Math.sin(wave));
            double lift = -h * u * reach - .09*r;
            double angle = azimuth + twist*u + .27*bend*u*Math.cos(wave*.91);
            for (int j=0; j<=SLICES; j++) {
                double v = 2.0*j/SLICES - 1;
                double a = angle + v*.125*width*(1 - .91*u);
                point(i,j,radius*Math.cos(a) + .29*r*u*Math.sin(wave),
                        radius*Math.sin(a) + .14*r*u*Math.cos(wave),lift,v*v,1-u,
                        strength*(1 - .84*u));
            }
        }
    }

    private void fan(int i, int arm, double u, double phase, double strength) {
        double spread = Math.min(2.94, 1.24*width) * (.87 + .13*Math.cos(phase));
        double pleat = (arm & 1) == 0 ? 1 : -1;
        for (int j=0; j<=SLICES; j++) {
            double v = 2.0*j/SLICES - 1;
            double lane = (arm + .5 + .5*v)/count;
            double angle = (2*lane-1)*spread;
            double distance = r*(.08 + .92*u);
            double height = h*(pleat*v*.18*u + .42*bend*arch[i] + .18*u*Math.sin(twist*lane + phase));
            double tint = .5 - .48*Math.cos(u*6 + 1.3*Math.sin(lane*14 + phase*.36));
            point(i,j,distance*Math.sin(angle),distance*Math.cos(angle)-.43*r,height,
                    v*v,tint,strength * (u < .33 ? .15 : 1));
        }
    }

    private void point(int i,int j,double a,double b,double d,double edge,double tint,double strength) {
        int k = j * (n+1) + i;
        double px = growth*(a*ca - b*sa), py = growth*(a*sa + b*ca), pz = growth*d;
        x[k] = plane == 2 ? pz : px;
        y[k] = plane == 1 ? pz : plane == 2 ? px : py;
        z[k] = plane == 0 ? pz : py;
        colors[k] = FxFrame.mix(primary, accent, .12*edge + .88*tint);
        alpha[k] = opacity * strength;
    }

    private void emit(FxFrame f) {
        for (int j = 0; j < SLICES; j++) {
            for (int i = 0; i <= n; i++) {
                for (int side = j; side <= j + 1; side++) {
                    int k = side*(n+1) + i;
                    f.edge(i > 0 && side == j + 1, x[k], y[k], z[k], (double) side/SLICES,
                            colors[k], .64*alpha[k]);
                    f.index[f.count()-1] = texture[i];
                }
            }
        }
        for (int j = 0; j <= SLICES; j += SLICES/2) {
            boolean mid = j == SLICES/2;
            for (int i = 0; i <= n; i++) {
                int k = j*(n+1) + i;
                double size = growth * r * (mid ? .008 : .012) * pulse[i];
                int rgb = FxFrame.mix(colors[k], colors[k] | 0xffffff, mid ? .22 : .45);
                f.strip(i > 0, x[k], y[k], z[k], size, rgb, alpha[k]*(mid ? .46 : .84));
            }
        }
    }
}
