// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Same compiled layers for a private preview and for a received server snapshot. */
public final class FxScene {
    public static final class Layer {
        public final FxPlan plan;
        public final boolean rod, add, facing;
        public final int tile, surface, aura;
        public final float spread;
        public final float glow, density;
        private final boolean local;
        private Layer first;
        private long pass = Long.MIN_VALUE;
        private double at;
        private FxFrame sampled;
        private double rehearsed = Double.NaN;

        Layer(FxLayer definition, FxPlan previous, boolean local) {
            this.local = local;
            plan = local && previous != null ? previous.recompile(definition) : new FxPlan(definition, previous);
            FxSpec spec = definition.spec();
            rod = "rod".equals(spec.get("material"));
            add = spec.template() == FxTemplate.FIELD || (!rod && "add".equals(spec.get("blend")));
            facing = "view".equals(spec.get("plane")) || "view".equals(spec.get("space"));
            glow = rod ? 0 : (float) spec.number("glow");
            // Prevent a subpixel-spaced ring from adding hundreds of coincident halos.
            // The logical point count and the alpha-composited core are unchanged.
            density = spec.template() == FxTemplate.RING && !rod
                    ? (float) Math.min(1, 2 * Math.PI * spec.number("radius")
                            * ("half".equals(spec.get("quality")) ? 2 : 1)
                            / (spec.integer("count") * spec.number("size"))) : 1;
            surface = FxAtlas.material(spec.get("material"));
            tile = 8 * surface + FxAtlas.texture(spec.get("texture"));
            spread = (float) spec.number("spread");
            aura = FxParam.argb(spec.get("aura"));
        }

        // Only identical immutable projects participate. The leading frame is read-only until
        // all meshes in this pass have been drained. A different time always uses its own plan.
        FxFrame worldSample(double tick, long serial) {
            if (first != null && first.pass == serial && first.at == tick) return first.sampled;
            at = tick;
            pass = serial;
            return sampled = sample(tick);
        }

        float margin(FxFrame frame) {
            if (rod || glow == 0) return 1;
            return Math.max(1, spread * (3.9f + Math.min(6, glow * frame.gain)));
        }

        public FxFrame sample(double tick) {
            if (local && plan.path() != null && rehearsed != tick) {
                var layer = plan.layer();
                plan.path().rehearse(Math.max(0, tick - layer.start()), layer.spec().life());
                rehearsed = tick;
            }
            return plan.sample(tick);
        }
    }

    public final FxProject project;
    public final List<Layer> layers;
    public final FxClock clock;
    public final boolean local;
    public final boolean hasRods;
    public final boolean hasLight;
    public Vec3 anchor;
    public boolean inWorld = true;
    private int visible = -1;

    int visibility() { return visible; }
    void visibility(int mask) { if (local) visible = mask; }
    boolean shown(int index) { return (visible & (1 << index)) != 0; }
    // V4 only, immutable after the initial snapshot has been installed.
    float yaw;
    String definition;
    long lastBase;

    void shareSamples(FxScene first) {
        for (int i = 0; i < layers.size(); i++) {
            Layer layer = layers.get(i);
            layer.first = !local && first != null && first.project == project && layer.plan.path() == null
                    ? first.layers.get(i) : null;
        }
    }

    public FxScene(FxProject project, FxClock clock, Vec3 anchor, boolean local, FxScene previous) {
        this.project = project;
        this.clock = clock;
        this.anchor = anchor;
        this.local = local;
        List<Layer> result = new ArrayList<>();
        boolean rod = false, light = false;
        for (FxLayer definition : project.layers()) {
            Layer before = null;
            if (previous != null) {
                for (Layer candidate : previous.layers) {
                    if (candidate.plan.layer().id().equals(definition.id())) { before = candidate; break; }
                }
            }
            Layer layer = before != null && before.local == local && before.plan.layer().equals(definition)
                    ? before : new Layer(definition, before == null ? null : before.plan, local);
            result.add(layer);
            if (layer.rod) rod = true; else light = true;
        }
        layers = List.copyOf(result);
        hasRods = rod;
        hasLight = light;
    }

    public static double localTime() { return System.nanoTime() / 50_000_000.0; }
    public double time(double worldTick) { return clock.at(local ? localTime() : worldTick); }

    void sync(FxPayload packet) {
        if (packet.base() < lastBase || packet.age() > clock.duration()) return;
        lastBase = packet.base();
        if (packet.kind() != FxPayload.Kind.TRAIL) {
            for (Layer layer : layers) if (layer.plan.path() != null) layer.plan.path().clear();
        }
        for (var sample : packet.marks()) {
            if (sample.layer() < 0 || sample.layer() >= layers.size()) throw new FxError("layer", "target");
            FxPlan plan = layers.get(sample.layer()).plan;
            if (plan.path() == null || sample.tick() > plan.layer().spec().life()) throw new FxError("layer", "target");
            plan.path().checkpoint(sample.tick(), sample.x(), sample.y(), sample.z(), sample.phase());
        }
        clock.pause(packet.base(), packet.paused());
        clock.seek(packet.base(), packet.age());
    }
}
