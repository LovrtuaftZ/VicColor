// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * World-space stage plans. Distances are blocks, cue onsets are simulation ticks. Every
 * cue expands into an ordinary, independently seekable project on the same server tick.
 * The audience never needs names, scripts or files to reconstruct the performance.
 */
public enum FxShow {
    ORACLE("oracle", 103,
        cue("solstice", 0, 51, 13),
        cue("roseglass", -45, 33, 6, 9), cue("roseglass", 45, 33, 6, 9),
        cue("verdict", 0, .4, -19, 32),
        cue("lunarium", -39, .4, -25, 22), cue("lunarium", 39, .4, -25, 22)),
    CELESTIAL("celestial", 249,
        cue("andromeda", 0, 161, 115),
        cue("dyson", -120, 66, 52, 11), cue("dyson", 120, 66, 52, 11),
        cue("pagoda", 0, 52, -4, 24),
        cue("lunarium", -55, .35, -41, 33), cue("lunarium", 55, .35, -41, 33)),
    FIESTA("fiesta", 105,
        cue("rainbow", 0, .5, 13),
        cue("fanfare", -39, .25, -19, 4), cue("fanfare", 39, .25, -19, 4),
        cue("lanterns", 0, .3, -20, 9),
        cue("roseglass", -63, 31, 20, 18), cue("roseglass", 63, 31, 20, 18),
        cue("encore", 0, 20, 17, 47)),
    METROPOLIS("metropolis", 196,
        cue("neoncity", -95, 41, 30), cue("neoncity", 95, 41, 30),
        cue("hypercube", 0, 48, -24, 8),
        cue("mobius", 0, 113, 33, 17),
        cue("fanfare", -64, .3, -52, 22), cue("fanfare", 64, .3, -52, 22));

    public record Placement(FxRequest request, Vec3 position, float yaw) {}
    private record Cue(String id, double x, double y, double z, int delay) {}
    private final String id;
    private final List<Cue> cues;
    private final double distance;

    FxShow(String id, double distance, Cue... cues) {
        this.id = id;
        this.distance = distance;
        this.cues = List.of(cues);
    }

    public String id() { return id; }
    public int size() { return cues.size(); }
    public String defaultTag() { return "show_" + id; }

    private static Cue cue(String name, double x, double y, double z) { return cue(name, x,y,z,0); }
    private static Cue cue(String name, double x, double y, double z, int delay) {
        return new Cue("studio:" + name, x,y,z,delay);
    }

    Vec3 front(Vec3 viewer, float yaw) { return offset(viewer, 0, 0, distance, yaw); }

    private static Vec3 offset(Vec3 origin, double x, double y, double z, float yaw) {
        double angle = Math.toRadians(yaw);
        double c = Math.cos(angle), s = Math.sin(angle);
        return origin.add(c*x - s*z, y, s*x + c*z);
    }

    List<Placement> arrange(FxLibrary library, Vec3 anchor, float yaw, String tag) {
        var result = new ArrayList<Placement>(cues.size());
        var expanded = new java.util.HashMap<String,FxRequest>();
        for (Cue cue : cues) {
            var request = expanded.computeIfAbsent(cue.id + "/" + cue.delay, key -> {
                var doc = library.open(cue.id).document();
                if (cue.delay != 0) {
                    var p = doc.project();
                    var layers = p.layers().stream().map(l -> l.at(l.start() + cue.delay)).toList();
                    doc = doc.edit(new FxProject(p.id(), p.seed(), layers));
                }
                return new FxRequest(doc.project(), tag, doc.canonical());
            });
            result.add(new Placement(request, offset(anchor, cue.x, cue.y, cue.z, yaw), yaw));
        }
        return List.copyOf(result);
    }
}
