// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.mixin.ParticleAccessor;
import net.minecraft.client.particle.Particle;

/**
 * 托管粒子跳过了原版 {@link Particle#tick()}，须由 VicColor 自行推进 {@code age}，
 * 否则 {@link Particle#remove()} 后仍可能长期滞留在 {@link net.minecraft.client.particle.ParticleEngine} 队列中。
 */
public final class VicParticleAge {

    private VicParticleAge() {}

    public static boolean usesVicMaxAge(int maxAge) {
        return maxAge > 0;
    }

    public static int lifetimeFor(int maxAge) {
        return Math.max(maxAge + 20, 40);
    }

    /** 推进 age；若达到 lifetime 则 {@link Particle#remove()}。 */
    public static void advance(Particle particle) {
        ParticleAccessor accessor = (ParticleAccessor) particle;
        int age = accessor.viccolor$getAge() + 1;
        accessor.viccolor$setAge(age);
        if (age >= accessor.viccolor$getLifetime()) {
            particle.remove();
        }
    }
}
