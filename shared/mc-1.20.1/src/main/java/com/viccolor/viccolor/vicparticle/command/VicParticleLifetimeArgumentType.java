package com.viccolor.viccolor.vicparticle.command;

import java.util.List;

public final class VicParticleLifetimeArgumentType extends AbstractVicParticleTimingIntegerArgumentType {

    private static final VicParticleLifetimeArgumentType INSTANCE = new VicParticleLifetimeArgumentType();

    private VicParticleLifetimeArgumentType() {
        super(List.of("60", "200", "80", "120"));
    }

    public static VicParticleLifetimeArgumentType lifetime() {
        return INSTANCE;
    }
}
