package com.viccolor.viccolor.vicparticle.command;

/** {@code orbit orbit} 等：旋转轴 {@code x|y|z}。 */
public final class VicParticleAxisArgumentType extends AbstractVicParticleStringEnumArgumentType {

    private static final VicParticleAxisArgumentType INSTANCE = new VicParticleAxisArgumentType();

    private VicParticleAxisArgumentType() {
        super("commands.viccolor.vicparticle.axis_expected", "y", "x", "z");
    }

    public static VicParticleAxisArgumentType axis() {
        return INSTANCE;
    }
}
