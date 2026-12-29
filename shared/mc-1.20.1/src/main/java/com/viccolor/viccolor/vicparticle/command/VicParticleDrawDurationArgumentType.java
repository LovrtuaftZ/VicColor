package com.viccolor.viccolor.vicparticle.command;

import java.util.List;

public final class VicParticleDrawDurationArgumentType extends AbstractVicParticleTimingIntegerArgumentType {

    private static final VicParticleDrawDurationArgumentType INSTANCE =
            new VicParticleDrawDurationArgumentType();

    private VicParticleDrawDurationArgumentType() {
        super(List.of("0", "20", "60", "-30"));
    }

    public static VicParticleDrawDurationArgumentType drawDuration() {
        return INSTANCE;
    }
}
