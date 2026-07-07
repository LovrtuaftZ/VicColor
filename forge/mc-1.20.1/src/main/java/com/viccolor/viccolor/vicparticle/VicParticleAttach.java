package com.viccolor.viccolor.vicparticle;

/** Mixin-facing hook: managed particles skip vanilla tick; {@link VicParticleManager} drives motion. */
public interface VicParticleAttach {

    void viccolor$setVicHandle(Object handle);

    Object viccolor$getVicHandle();
}
