// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

/** {@code orbit orbit} 专用：旋转方向 {@code cw|ccw}。 */
public final class VicParticleSpinDirectionArgumentType extends AbstractVicParticleStringEnumArgumentType {

    private static final VicParticleSpinDirectionArgumentType INSTANCE =
            new VicParticleSpinDirectionArgumentType();

    private VicParticleSpinDirectionArgumentType() {
        super("commands.viccolor.vicparticle.spin_direction_expected", "cw", "ccw");
    }

    public static VicParticleSpinDirectionArgumentType spinDirection() {
        return INSTANCE;
    }
}
