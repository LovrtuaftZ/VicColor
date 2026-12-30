// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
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
