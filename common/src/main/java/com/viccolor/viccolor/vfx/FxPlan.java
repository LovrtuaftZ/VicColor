// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.SplittableRandom;

/**
 * A compiled layer and its reusable sample buffer. Motion is analytic in simulation time.
 * Recompiling an appearance change borrows immutable geometry from the preceding plan.
 */
public final class FxPlan {
    static final double TAU = 2 * Math.PI;
    private final FxLayer layer;
    private FxFrame frame;
    private final FxTemplate template;
    private final int color, life, fade, reveal, rate, stride;
    private final int streak, segments, tailColor;
    private final boolean reverse;
    private final double radius, size, speed, gravity;
    private final FxCurve opacity;
    private final Samples geometry;
    private final TrailPath path;
    private final RiftMesh mesh;
    private final FxGeometry geometryFx;
    private final FxAnimation animation;
    private final FxFormation formation;
    private final FxPlan unit;
    private final FxSigil sigil;
    private final FxField field;
    private FxFrame idle;
    private double sampled = Double.NaN;
    private long revision;
    private final int duration, steadyAt;

    public FxPlan(FxLayer layer) { this(layer, null); }

    public FxPlan(FxLayer layer, FxPlan previous) {
        this.layer = layer;
        FxSpec s = layer.spec();
        template = s.template();
        color = FxParam.argb(s.get("color"));
        life = s.life();
        duration = s.copies() == 1 ? s.duration() : layer.span();
        fade = s.ticks("fade");
        streak = s.ticks("streak");
        segments = s.streakSegments();
        tailColor = streak == 0 ? color : FxParam.argb(s.get("tail"));
        reveal = s.ticks("reveal");
        rate = template == FxTemplate.FOUNTAIN ? s.integer("rate") : 0;
        stride = "half".equals(s.get("quality")) ? 2 : 1;
        reverse = "reverse".equals(s.get("direction"));
        speed = s.get("speed") == null ? 0 : s.number("speed");
        gravity = s.get("gravity") == null ? 0 : s.number("gravity");
        size = s.get("size") == null ? 0 : s.number("size");
        radius = s.get("radius") == null ? 0 : s.number("radius");
        boolean stationary = layer.curves().isEmpty() && s.number("pulse") == 0 && switch (template) {
            case RING -> true;
            case BURST -> speed == 0 && gravity == 0 && streak == 0;
            case SIGIL, WEAVE -> s.number("spin") == 0 && s.number("flow") == 0;
            default -> false;
        };
        // A staggered array settles only when the last copy finishes its reveal. The first
        // copy's fade ends that interval. Repeated arrays may overlap, so use the general path.
        steadyAt = stationary && (s.copies() == 1 || layer.repeat().plays() == 1)
                ? reveal + s.duration() - s.singleDuration() : -1;
        opacity = layer.curves().get("opacity");
        path = template == FxTemplate.TRAIL ? new TrailPath(layer) : null;
        formation = s.copies() > 1 ? new FxFormation(s) : null;
        unit = formation == null ? null : new FxPlan(FxFormation.unit(layer), previous == null ? null : previous.unit);
        sigil = formation == null && template == FxTemplate.SIGIL ? new FxSigil(s) : null;
        field = template == FxTemplate.FIELD ? new FxField(layer) : null;
        mesh = formation == null && template == FxTemplate.RIFT ? new RiftMesh(s) : null;
        geometryFx = formation != null ? null : switch (template) {
            case WEAVE, SILK, BOLT -> new FxGeometry(s);
            default -> null;
        };
        animation = formation == null && field == null ? FxAnimation.compile(layer) : null;
        Shape shape = formation == null ? Shape.of(s) : null;
        geometry = shape == null ? null : previous != null && previous.geometry != null
                && shape.equals(previous.geometry.shape) ? previous.geometry : new Samples(shape);
    }

    public FxLayer layer() { return layer; }
    public FxField field() { return field; }
    public TrailPath path() { return path; }
    public boolean sharesGeometry(FxPlan other) { return geometry != null && geometry == other.geometry; }

    /**
     * Editor-only handoff after copying the last frame to the render queue. The retired plan will
     * allocate fresh storage if sampled again. Never pool arrays globally or across active layers.
     */
    public FxPlan recompile(FxLayer replacement) {
        FxPlan next = new FxPlan(replacement, this);
        if (next.geometryFx != null) next.geometryFx.takeCache(geometryFx);
        int required = replacement.peak();
        if (frame != null && frame.size.length >= required && frame.size.length <= Math.max(required * 2, 256)) {
            next.frame = frame;
            frame = null;
            sampled = Double.NaN;
        }
        return next;
    }

    /** Tick is relative to the whole project, including the layer's delay. */
    public boolean steady(double tick) {
        return steadyAt >= 0 && steadyLocal(layer.localTime(tick));
    }

    private boolean steadyLocal(double t) {
        return steadyAt >= 0 && t >= steadyAt && t < life && t <= life - fade;
    }

    public FxFrame sample(double tick) {
        double t = layer.localTime(tick);
        if (t < 0 || t >= duration) {
            if (idle == null) idle = new FxFrame(0);
            return idle;
        }
        if (frame == null) frame = new FxFrame(layer.peak());
        if (steadyLocal(t)) t = steadyAt;
        if (sampled == t && (path == null || revision == path.revision())) return frame;
        frame.clear();
        sampled = t;
        if (formation != null) {
            formation.write(unit, frame, t);
            return frame;
        }
        switch (template) {
            case SIGIL -> sigil.write(frame, t, alpha(t), reveal == 0 ? 1 : Math.min(1, t / reveal));
            case FIELD -> field.sample(frame, t);
            case RING -> ring(t);
            case BURST, FOUNTAIN -> ballistic(t);
            case TRAIL -> {
                path.sample(t, frame);
                revision = path.revision();
            }
            case RIFT -> mesh.write(frame, t, alpha(t), reveal == 0 ? 1 : Math.min(1, t / reveal));
            case WEAVE, SILK, BOLT -> geometryFx.write(frame, t, alpha(t), reveal == 0 ? 1 : Math.min(1, t / reveal));
        }
        if (animation != null) animation.apply(frame, t);
        return frame;
    }

    private void ring(double t) {
        int n = geometry.shape.count;
        int visible = t >= reveal ? n : 1 + (int) Math.floor((n - 1) * t / reveal);
        double alpha = alpha(t);
        for (int j = 0; j < visible; j += stride) {
            int i = reverse ? n - 1 - j : j;
            double x = radius * geometry.x[i], y = radius * geometry.y[i], z = radius * geometry.z[i];
            frame.point(i, x, y, z, x, y, z, size, color, alpha);
        }
    }

    private void ballistic(double t) {
        int n = geometry.shape.count;
        int first = rate == 0 ? 0 : Math.max(0, (int) Math.floor(t - life) * rate / 20);
        int end = rate == 0 ? n : Math.min(n, (int) Math.floor(t) * rate / 20);
        // Phase is tied to birth index, never to the changing number of living points.
        if (stride == 2) first += first & 1;
        for (int i = first; i < end; i += stride) {
            double age = t - (rate == 0 ? 0 : ((i + 1) * 20 + rate - 1) / rate);
            double seconds = age * .05, old = Math.max(0, age - 1) * .05;
            double r = radius + speed * seconds, oldR = radius + speed * old;
            double x = geometry.x[i], y = geometry.y[i], z = geometry.z[i];
            double opacity = alpha(age);
            if (streak > 0 && age > 0) streak(x, y, z, age, opacity);
            frame.point(i, x * r, y * r - .5 * gravity * seconds * seconds, z * r,
                    x * oldR, y * oldR - .5 * gravity * old * old, z * oldR, size, color, opacity);
        }
    }

    /** Reconstruct the actual ballistic arc. A seek costs the same as forward playback and needs no history. */
    private void streak(double x, double y, double z, double age, double opacity) {
        double span = Math.min(age, streak);
        double width = size * .36 * Math.min(1, span);
        for (int j = 0; j <= segments; j++) {
            double u = (double) j / segments;
            double t = (age - span * (1 - u)) * .05;
            double r = radius + speed * t;
            frame.strip(j > 0, x * r, y * r - .5 * gravity * t * t, z * r,
                    width * (.12 + .88 * u), FxFrame.mix(tailColor, color, u * u), opacity * u * .91);
        }
    }

    private double alpha(double age) {
        double value = fade == 0 || age <= life - fade ? 1 : (life - age) / fade;
        return opacity == null ? value : value * opacity.at(age);
    }

    private record Shape(FxTemplate type, int count, int seed, String plane, double angle) {
        static Shape of(FxSpec s) {
            return switch (s.template()) {
                case TRAIL, RIFT, WEAVE, SILK, BOLT, SIGIL, FIELD -> null;
                case RING -> new Shape(s.template(), s.births(), 0, s.get("plane"), 0);
                case BURST -> new Shape(s.template(), s.births(), s.seed(), "", 0);
                case FOUNTAIN -> new Shape(s.template(), s.births(), s.seed(), "", s.number("angle"));
            };
        }
    }

    private static final class Samples {
        final Shape shape;
        final double[] x, y, z;

        Samples(Shape shape) {
            this.shape = shape;
            int n = shape.count;
            x = new double[n]; y = new double[n]; z = new double[n];
            SplittableRandom random = new SplittableRandom(shape.seed);
            double phase = TAU * random.nextDouble();
            double golden = Math.PI * (3 - Math.sqrt(5));
            double extent = 1 - Math.cos(Math.toRadians(shape.angle));
            for (int i = 0; i < n; i++) {
                if (shape.type == FxTemplate.RING) {
                    double a = i * TAU / n;
                    double u = Math.cos(a), v = Math.sin(a);
                    switch (shape.plane) {
                        case "xz" -> { x[i] = u; z[i] = v; }
                        case "yz" -> { y[i] = u; z[i] = v; }
                        default -> { x[i] = u; y[i] = v; }
                    }
                } else {
                    boolean shell = shape.type == FxTemplate.BURST;
                    // Equal-area Fibonacci shell; solid-angle-uniform random cone for continuous emitters.
                    double h = shell ? 1 - (2.0 * i + 1) / n : 1 - extent * random.nextDouble();
                    double theta = shell ? phase + golden * i : TAU * random.nextDouble();
                    double r = Math.sqrt(Math.max(0, 1 - h*h));
                    x[i] = r * Math.cos(theta); y[i] = h; z[i] = r * Math.sin(theta);
                }
            }
        }
    }
}
