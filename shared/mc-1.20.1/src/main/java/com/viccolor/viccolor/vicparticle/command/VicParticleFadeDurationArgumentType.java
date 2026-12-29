package com.viccolor.viccolor.vicparticle.command;

import java.util.List;

public final class VicParticleFadeDurationArgumentType extends AbstractVicParticleTimingIntegerArgumentType {

    private static final VicParticleFadeDurationArgumentType INSTANCE =
            new VicParticleFadeDurationArgumentType();

    private VicParticleFadeDurationArgumentType() {
        super(List.of("0", "20", "30", "-20"));
    }

    public static VicParticleFadeDurationArgumentType fadeDuration() {
        return INSTANCE;
    }
}
