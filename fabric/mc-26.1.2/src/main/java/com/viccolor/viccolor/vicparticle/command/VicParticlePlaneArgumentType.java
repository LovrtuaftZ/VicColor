// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

/** {@code orbit circle} 专用：平面 {@code xy|xz|yz}。 */
public final class VicParticlePlaneArgumentType extends AbstractVicParticleStringEnumArgumentType {

    private static final VicParticlePlaneArgumentType INSTANCE = new VicParticlePlaneArgumentType();

    private VicParticlePlaneArgumentType() {
        super("commands.viccolor.vicparticle.plane_expected", "xy", "xz", "yz");
    }

    public static VicParticlePlaneArgumentType plane() {
        return INSTANCE;
    }
}
