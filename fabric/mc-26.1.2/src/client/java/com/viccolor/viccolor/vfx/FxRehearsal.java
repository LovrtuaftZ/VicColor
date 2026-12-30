// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Private collection of the same cues the server would play. No world registration or packets. */
final class FxRehearsal {
    final FxShow show;
    final FxScene[] scenes;
    final List<String> parts;
    final int duration, fieldLayers;
    final boolean rods;

    FxRehearsal(FxShow show) { this(show, FxLibrary.local()); }

    FxRehearsal(FxShow show, FxLibrary library) {
        this.show = show;
        var cues = show.arrange(library, Vec3.ZERO, 0, show.defaultTag());
        var shared = new IdentityHashMap<FxProject, FxScene>();
        scenes = new FxScene[cues.size()];
        int ticks = 0, fields = 0;
        boolean endRods = false;
        for (int i = 0; i < cues.size(); i++) {
            var cue = cues.get(i);
            FxProject project = cue.request().project();
            // Each pair of identical side stages samples a single plan at the same playhead.
            var scene = new FxScene(project, new FxClock(project.duration(), 0, 0, true),
                    cue.position(), true, shared.get(project));
            shared.putIfAbsent(project, scene);
            scenes[i] = scene;
            ticks = Math.max(ticks, project.duration());
            endRods |= scene.hasRods;
            for (var layer : scene.layers) if (layer.plan.field() != null) fields++;
        }
        parts = cues.stream().map(c -> c.request().project().id()).distinct().toList();
        fieldLayers = fields;
        duration = ticks;
        rods = endRods;
    }

    String command() { return "/particlevic show " + show.id(); }
}
