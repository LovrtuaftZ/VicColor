// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** Mixin-facing hook: managed particles skip vanilla tick; {@link VicParticleManager} drives motion. */
public interface VicParticleAttach {

    void viccolor$setVicHandle(Object handle);

    Object viccolor$getVicHandle();
}
