// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.mixin.ParticleAccessor;
import net.minecraft.client.particle.Particle;

/** 将 colorR/G/B/A（0~1）写入原版粒子通道，兼容 end_rod 等着色粒子。 */
public final class VicParticleColor {

    private VicParticleColor() {}

    public static float clamp01(double value) {
        if (value < 0d) {
            return 0f;
        }
        if (value > 1d) {
            return 1f;
        }
        return (float) value;
    }

    public static void apply(Particle particle, float colorR, float colorG, float colorB, float colorA) {
        ParticleAccessor accessor = (ParticleAccessor) particle;
        accessor.viccolor$setRCol(colorR);
        accessor.viccolor$setGCol(colorG);
        accessor.viccolor$setBCol(colorB);
        accessor.viccolor$setAlpha(colorA);
    }

    /** 绘制裁剪：仅隐藏，跳过 RGB 写入。 */
    public static void applyHidden(Particle particle) {
        ParticleAccessor accessor = (ParticleAccessor) particle;
        accessor.viccolor$setAlpha(0f);
    }
}
