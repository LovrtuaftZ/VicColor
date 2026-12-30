// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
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
