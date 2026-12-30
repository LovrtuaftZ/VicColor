// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/** Validate the complete edit before publishing it as a single history entry. */
final class FxOrchestration {
    enum Action { MOVE, ALIGN, STAGGER, SERIES, MOTION, TRACK }
    private static final List<FxChannel> TRANSFORMS = List.of(FxChannel.X, FxChannel.Y, FxChannel.Z,
            FxChannel.ROLL, FxChannel.PITCH, FxChannel.YAW, FxChannel.SCALE);

    private FxOrchestration() {}

    static int first(FxProject p, Set<String> selection) {
        int tick = FxTemplate.MAX_DURATION;
        for (FxLayer l : p.layers()) if (selection.contains(l.id())) tick = Math.min(tick, l.start());
        if (tick == FxTemplate.MAX_DURATION) throw new FxError("layers","empty_selection");
        return tick;
    }

    static FxProject apply(FxDocument doc, Set<String> selection, int active, Action action,
                           int at, int delay, FxChannel channel) {
        FxProject p = doc.project();
        int first = first(p,selection);
        var layers = new ArrayList<>(p.layers());
        var source = layers.get(active);
        int next = at;
        boolean changesTarget = false;
        for (int i=0; i<layers.size(); i++) {
            FxLayer l = layers.get(i);
            if (!selection.contains(l.id())) continue;
            if ((action == Action.TRACK || action == Action.MOTION) && i == active) continue;
            if (doc.locked(l.id())) throw new FxError(l.id(),"locked");
            changesTarget = true;
            FxLayer edited = switch (action) {
                case MOVE -> l.at(at+l.start()-first);
                case ALIGN -> l.at(at);
                case STAGGER, SERIES -> l.at(next);
                case MOTION -> copy(source,l,TRANSFORMS);
                case TRACK -> copy(source,l,List.of(channel));
            };
            next = (action==Action.SERIES ? edited.end() : next) + delay;
            layers.set(i, edited);
        }
        if (!changesTarget) throw new FxError("layers","empty_selection");
        return new FxProject(p.id(),p.seed(),layers);
    }

    /** Copy only tracks that actually exist on the source. Remap particle age and clip clocks independently. */
    private static FxLayer copy(FxLayer source, FxLayer dest, List<FxChannel> channels) {
        var next = new LinkedHashMap<>(dest.curves());
        boolean exists = false;
        for (FxChannel c : channels) {
            FxCurve curve = source.curves().get(c.id());
            if (curve == null) continue;
            exists = true;
            if (!c.available(dest.spec())) throw new FxError(c.id(),"unsupported",dest.spec().template().id());
            next.put(c.id(),curve.stretch(c.duration(source.spec()),c.duration(dest.spec())));
        }
        if (!exists) throw new FxError(source.id(),"no_track");
        return new FxLayer(dest.id(),dest.start(),dest.spec(),next,dest.repeat());
    }
}
