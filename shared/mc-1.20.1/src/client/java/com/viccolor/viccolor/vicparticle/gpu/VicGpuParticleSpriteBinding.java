// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import net.minecraft.client.particle.ParticleRenderType;

/**
 * 单个 {@link net.minecraft.core.particles.SimpleParticleType} 在 GPU 批渲染中使用的精灵绑定。
 * 包含图集 UV、基准 quad 尺寸，以及原版对应的 {@link ParticleRenderType}（决定图集与混合状态）。
 */
public record VicGpuParticleSpriteBinding(
        float u0,
        float u1,
        float v0,
        float v1,
        float baseQuadSize,
        ParticleRenderType renderType) {

    /** 与原版 {@link net.minecraft.core.particles.ParticleTypes#END_ROD} 探测值一致的保守默认。 */
    public static VicGpuParticleSpriteBinding defaultFallback() {
        return new VicGpuParticleSpriteBinding(
                0f,
                1f,
                0f,
                1f,
                VicGpuParticleInstance.DEFAULT_BASE_QUAD_SIZE,
                ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT);
    }

    /** 四角 UV，顺序与 {@link SingleQuadParticle#render} 一致。 */
    public float[] cornerUvs() {
        return new float[] {
            u1, v1,
            u1, v0,
            u0, v0,
            u0, v1
        };
    }
}
