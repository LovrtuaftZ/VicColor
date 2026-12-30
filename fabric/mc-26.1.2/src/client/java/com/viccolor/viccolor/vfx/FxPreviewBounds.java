// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxChannel.*;

/**
 * Automatic studio framing. Evaluate a small, fixed number of oriented envelopes, never a
 * second animation or a vertex buffer. Camera choice follows the work, including local edits.
 */
final class FxPreviewBounds {
    private static final double EYE = 1.6;
    private final FxPose pose = new FxPose();
    private final double sin, cos;
    private double width, low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
    private double front, strikeTop, layerLow, support = Double.POSITIVE_INFINITY;
    private boolean launch;
    private double dx, dy, dz;
    final float pitch;

    FxPreviewBounds(FxProject project) {
        pitch = pitch(project);
        sin = Math.sin(pitch);
        cos = Math.cos(pitch);
        // The subject should not shrink to fit every distant speck or a single impact.
        // A narrow jet can itself be the subject, even when a pool sits underneath.
        double subject = 0;
        for (var layer : project.layers()) {
            FxSpec spec = layer.spec();
            if (layer.span()*3 >= project.duration() && spec.get("plane") != null && spec.get("radius") != null) {
                subject = Math.max(subject,spec.number("radius"));
            }
        }
        for (var layer : project.layers()) {
            FxSpec spec = layer.spec();
            if (subject > 0 && spec.copies() == 1) {
                if (layer.span()*3 < project.duration()) {
                    // A brief strike should fit in the world without shrinking the studio's floor view.
                    if (spec.template() == FxTemplate.BOLT && !"xz".equals(spec.get("plane"))) {
                        double t = .5 * spec.duration();
                        strikeTop = Math.max(strikeTop, at(layer, Y, t) + .5 * spec.number("reach") * at(layer, SCALE, t));
                    }
                    continue;
                }
                if (spec.template() == FxTemplate.BURST
                        && spec.number("radius")+spec.number("speed")*spec.life()*.035 < 1.7*subject) continue;
                if (spec.template() == FxTemplate.FOUNTAIN && (spec.number("angle") > 30
                        || spec.number("speed")*spec.life()*.05 < 1.35*subject)) continue;
            }
            measure(layer);
        }
        if (high < low) { high = .35; low = -.35; }
    }

    double center() { return (low+high)*.5; }

    double distance(double aspect) {
        double half = (high-low)*.5;
        double vertical = Math.hypot(half*cos,front*sin);
        double radius = Math.max(vertical, width/Math.max(1, aspect));
        return Math.max(1.1, 3.03*radius + .57*(front*cos + half*sin));
    }

    /** Local command coordinates start at the player's feet. A horizontal warning at eye level
     * collapses to a line at zero pitch. Keep its floor visible and let upright layers rise from it. */
    double worldHeight() {
        if (groundLaunch()) return Math.max(.12, .12 - support);
        double clearance = Math.max(.12, .08 - low);
        if (pitch > 0 && low < .4 && high > -.4) {
            if (high - low < .75 * width) return Math.max(.12, -.69 * low);
            if (width > .8 && low > -.45) return .12;
        }
        return Math.max(clearance, EYE - center());
    }

    private boolean groundLaunch() { return launch && high > EYE && support > -.45 && support < .4; }

    /** A level 70 degree view has a half-height of about 0.7 times the distance.
     * Allow room above the subject and below the nearest edge of a pool. */
    double worldDistance(double up) {
        double eye = EYE - up;
        double vertical = Math.max(high - eye, eye - (groundLaunch() ? support : low));
        double edge = front + 1.82 * Math.max(.45, eye);
        double strike = 1.56 * (strikeTop - eye);
        double body = Math.max(1.5 * width, 1.68 * vertical + .64 * front);
        return Math.max(Math.max(2, edge), Math.max(strike, body));
    }

    private static float pitch(FxProject project) {
        boolean horizontal = false, upright = false;
        double footprint = 0, profile = 0;
        for (var layer : project.layers()) {
            FxSpec s = layer.spec();
            if (s.copies() > 1 && ("ring".equals(s.get("layout")) || "spiral".equals(s.get("layout"))
                    || "grid".equals(s.get("layout")))) return .54f;
            if ("koi".equals(s.get("shape")) && "xz".equals(s.get("plane"))) return .99f;
            if ("jelly".equals(s.get("shape")) || (s.template() == FxTemplate.BOLT && s.number("reach") > 10)
                    || (s.template() == FxTemplate.FOUNTAIN && s.number("angle") < 20
                    && s.number("speed")*s.life()*.05 > 6)) upright = true;
            if (s.get("radius") == null || s.get("plane") == null) continue;
            if ("xz".equals(s.get("plane")) && !layer.curves().containsKey("pitch")) {
                horizontal = true;
                footprint = Math.max(footprint,s.number("radius"));
            } else profile = Math.max(profile,s.number("radius"));
        }
        if (!horizontal || upright || profile > footprint*1.1) return 0;
        return profile < .1 ? .58f : .35f;
    }

    private void measure(FxLayer layer) {
        FxSpec s = layer.spec();
        layerLow = Double.POSITIVE_INFINITY;
        double origin = Double.POSITIVE_INFINITY;
        dx = dy = dz = 0;
        if (s.copies() > 1) {
            FxFormation a = new FxFormation(s);
            for (int j = 0; j < s.copies(); j++) {
                dx = Math.max(dx, Math.abs(a.x(j)));
                dy = Math.max(dy, Math.abs(a.y(j)));
                dz = Math.max(dz, Math.abs(a.z(j)));
            }
        }
        for (int i=1; i<10; i++) {
            double t = s.singleDuration() * (.1*i);
            if (at(layer, ALPHA, t) < .18) continue;
            double scale = at(layer, SCALE, t);
            pose.set(scale, at(layer, ROLL, t), at(layer, PITCH, t), at(layer, YAW, t),
                    at(layer, X, t), at(layer, Y, t), at(layer, Z, t));
            origin = Math.min(origin, pose.y(0,0,0));
            switch (s.template()) {
                case TRAIL -> box(0,2.5,2.5,2.5);
                case BURST -> {
                    double age = .05 * Math.min(s.life()*.65,t);
                    double r = s.number("radius") + age*s.number("speed") + .5*s.number("size");
                    box(-.5*age*age*s.number("gravity"),r,r,r);
                }
                case FOUNTAIN -> {
                    double a = Math.toRadians(s.number("angle"));
                    for (int k=0; k<=4; k++) {
                        double age = .05 * Math.min(s.life()*.9,t) * k/4;
                        double reach = s.number("speed")*age;
                        double r = .5*s.number("size") + .87*reach*Math.sin(a);
                        double spread = .5*reach*(1-Math.cos(a));
                        box(reach-spread-.5*s.number("gravity")*age*age,r,spread,r);
                    }
                }
                case BOLT -> planar(s,Math.abs(s.number("bend"))+s.number("noise")*1.8,
                        .52*s.number("reach"),s.number("noise"));
                case SIGIL -> planar(s, s.number("radius"), s.number("radius"), s.number("size"));
                case FIELD -> {
                    double r = s.number("radius"), d = s.number("depth");
                    planar(s, r, r, d);
                }
                case RING, WEAVE, SILK, RIFT -> {
                    double r = s.number("radius");
                    double depth = s.template()==FxTemplate.RING ? .5*s.number("size") : s.number("depth");
                    String shape = s.get("shape");
                    if ("jelly".equals(shape) && "xz".equals(s.get("plane"))) {
                        box(.5*(r-depth),r,.5*(r+depth),r);
                    } else if ("dome".equals(shape) && "xz".equals(s.get("plane"))) {
                        box(.5*depth,r,.55*depth,r);
                    } else if ("aurora".equals(shape)) {
                        planar(s,r,.65*r,depth*(Math.abs(s.number("bend"))+s.number("width")));
                    } else if ("helix".equals(shape) && "yz".equals(s.get("plane"))) {
                        box(0,depth,r,r);
                    } else planar(s,r,r,depth);
                }
            }
        }
        // A fountain or firework launches from its source. Falling spray can pass below
        // the ground without lifting the pool or the launch site several blocks into the air.
        low = Math.min(low, layerLow);
        boolean jet = s.template() == FxTemplate.FOUNTAIN;
        if (jet && s.number("angle") <= 30 && origin >= -.4 && origin < .4) launch = true;
        support = Math.min(support, jet || s.template() == FxTemplate.BURST ? origin : layerLow);
    }

    private static double at(FxLayer l, FxChannel c, double t) {
        return c.sample(l.curves().get(c.id()), t);
    }

    private void planar(FxSpec s, double a, double b, double d) {
        switch (s.get("plane")) {
            case "xz" -> box(0,a,d,b);
            case "yz" -> box(0,d,a,b);
            default -> box(0,a,b,d);
        }
    }

    /** Bound an ellipsoid after the layer transform. Rotating a ring keeps its radius constant. */
    private void box(double center, double x, double y, double z) {
        double cx = pose.x(0,center,0), cy = pose.y(0,center,0), cz = pose.z(0,center,0);
        double rx = length(pose.x(x,center,0)-cx,pose.x(0,center+y,0)-cx,pose.x(0,center,z)-cx);
        double ry = length(pose.y(x,center,0)-cy,pose.y(0,center+y,0)-cy,pose.y(0,center,z)-cy);
        double rz = length(pose.z(x,center,0)-cz,pose.z(0,center+y,0)-cz,pose.z(0,center,z)-cz);
        width = Math.max(width,Math.abs(cx)+rx+dx);
        layerLow = Math.min(layerLow,cy-ry-dy);
        high = Math.max(high,cy+ry+dy);
        front = Math.max(front,Math.abs(cz)+rz+dz);
    }

    private static double length(double x, double y, double z) { return Math.sqrt(x*x + y*y + z*z); }
}
