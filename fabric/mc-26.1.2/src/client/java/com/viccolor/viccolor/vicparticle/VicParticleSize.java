// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.mixin.SingleQuadParticleAccessor;
import net.minecraft.client.particle.Particle;

/** 托管粒子显示尺寸：在 spawn 时记录的基准 {@code quadSize} 上乘以公式倍率。 */
public final class VicParticleSize {

    private static final float MIN_MULTIPLIER = 0.001f;
    private static final float MAX_MULTIPLIER = 256f;

    private VicParticleSize() {}

    public static float captureBaseQuadSize(Particle particle) {
        if (particle instanceof SingleQuadParticleAccessor accessor) {
            return accessor.viccolor$getQuadSize();
        }
        return 1f;
    }

    public static void apply(Particle particle, float baseQuadSize, float scaleMultiplier) {
        if (!(particle instanceof SingleQuadParticleAccessor accessor)) {
            return;
        }
        float mult = scaleMultiplier;
        if (Float.isNaN(mult) || Float.isInfinite(mult)) {
            mult = 1f;
        }
        mult = Math.max(MIN_MULTIPLIER, Math.min(MAX_MULTIPLIER, mult));
        float base = baseQuadSize;
        if (base <= 0f || Float.isNaN(base) || Float.isInfinite(base)) {
            base = 1f;
        }
        accessor.viccolor$setQuadSize(base * mult);
    }
}
