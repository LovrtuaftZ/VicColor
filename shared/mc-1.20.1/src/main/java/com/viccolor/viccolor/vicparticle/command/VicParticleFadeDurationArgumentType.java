// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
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
