// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** A project is atomic. Layers are validated and budgeted together before a plan can be instantiated. */
public record FxProject(String id, int seed, List<FxLayer> layers) {
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_-]{0,31}:[a-z][a-z0-9_-]{0,47}");
    private static final Pattern DEVICE = Pattern.compile("con|prn|aux|nul|com[0-9]|lpt[0-9]");

    public FxProject {
        checkId(id);
        layers = List.copyOf(layers);
        if (layers.isEmpty() || layers.size() > FxTemplate.MAX_LAYERS) {
            throw new FxError("layers", "range", "1", "" + FxTemplate.MAX_LAYERS);
        }
        Set<String> names = new HashSet<>();
        int total = 0;
        int births = 0;
        for (FxLayer layer : layers) {
            if (!names.add(layer.id())) throw new FxError(layer.id(), "duplicate");
            total += layer.peak();
            births += layer.spec().births() * layer.repeat().plays();
            if (total > FxTemplate.MAX_POINTS) throw new FxError(layer.id(), "budget", "" + FxTemplate.MAX_POINTS);
            if (births > FxTemplate.MAX_BIRTHS) throw new FxError(layer.id(), "births", "" + FxTemplate.MAX_BIRTHS);
        }
        if (maxFields(layers) > FxTemplate.MAX_FIELD)
            throw new FxError("count", "field_budget", "" + FxTemplate.MAX_FIELD);
    }

    public static void checkId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw new FxError("id", "id");
        for (String part : id.split(":")) {
            if (DEVICE.matcher(part).matches()) throw new FxError("id", "id");
        }
    }

    public static FxProject single(FxSpec spec) {
        return new FxProject("local:" + spec.template().id(), spec.seed(),
                List.of(new FxLayer("main", 0, spec, Map.of())));
    }

    public FxProject replace(int layer, FxLayer next) {
        List<FxLayer> changed = new ArrayList<>(layers);
        changed.set(layer, next);
        boolean changedSeed = layers.size() == 1 && next.spec().get("seed") != null
                && next.spec().seed() != layers.get(layer).spec().seed();
        return new FxProject(id, changedSeed ? next.spec().seed() : seed, changed);
    }

    public FxProject named(String id) { return new FxProject(id, seed, layers); }

    public int duration() {
        int ticks = 0;
        for (FxLayer layer : layers) ticks = Math.max(ticks, layer.end());
        return ticks;
    }

    public int peak() {
        int points = 0;
        for (FxLayer layer : layers) points += layer.peak();
        return points;
    }

    public int fieldPoints() { return maxFields(layers); }

    /** [start,end) overlap. The maximum can occur only at a start, including a repeated
     * clip's later starts. Reserve that maximum across seeks, late joins and pauses. */
    private static int maxFields(List<FxLayer> layers) {
        int count = 0, fields = 0;
        for (FxLayer layer : layers) {
            if (layer.spec().fieldPoints() == 0) continue;
            count += layer.spec().fieldPoints();
            fields++;
        }
        if (fields < 2) return count;
        int peak = 0;
        for (FxLayer layer : layers) {
            if (layer.spec().fieldPoints() == 0) continue;
            for (int i = 0; i < layer.repeat().plays(); i++) {
                int tick = layer.start() + i * layer.interval();
                int active = 0;
                for (FxLayer other : layers) if (other.spec().fieldPoints() != 0 && other.localTime(tick) >= 0)
                    active += other.spec().fieldPoints();
                peak = Math.max(peak, active);
            }
        }
        return peak;
    }

    public boolean tracksTarget() {
        for (FxLayer layer : layers) if (layer.spec().template() == FxTemplate.TRAIL) return true;
        return false;
    }

    public boolean inline() {
        return layers.size() == 1 && layers.get(0).start() == 0 && layers.get(0).curves().isEmpty()
                && layers.get(0).repeat().plays() == 1;
    }

    public int formatVersion() {
        int version = 1;
        for (FxLayer layer : layers) {
            if (layer.spec().requiresV4()) return 4;
            if (layer.spec().requiresV3()) version = 3;
            else if (layer.modern()) version = Math.max(version, 2);
        }
        return version;
    }

    public boolean modern() { return formatVersion() > 1; }

    public String command() {
        return inline() ? layers.get(0).spec().command() : "/particlevic play " + id;
    }
}
