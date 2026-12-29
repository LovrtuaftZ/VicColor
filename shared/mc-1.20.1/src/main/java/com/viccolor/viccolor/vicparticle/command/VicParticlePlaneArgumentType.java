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
