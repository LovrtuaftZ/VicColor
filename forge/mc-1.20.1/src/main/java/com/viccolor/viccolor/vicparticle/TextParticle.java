package com.viccolor.viccolor.vicparticle;

import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.SimpleParticleType;

/** 文字组内一个粒子：固定局部坐标 + 采样索引（供颜色公式使用）。 */
public final class TextParticle {

    private final SimpleParticleType particleType;
    private final Particle particle;
    public final double localX;
    public final double localY;
    public final double localZ;
    public final int sampleIndex;
    public final double t_sample;
    public final double pathProgress;
    public final float baseQuadSize;

    public float spatialR = 1f;
    public float spatialG = 1f;
    public float spatialB = 1f;
    public float spatialA = 1f;

    public TextParticle(
            SimpleParticleType particleType,
            Particle particle,
            double localX,
            double localY,
            double localZ,
            int sampleIndex,
            double tSample,
            double pathProgress) {
        this.particleType = particleType;
        this.particle = particle;
        this.localX = localX;
        this.localY = localY;
        this.localZ = localZ;
        this.sampleIndex = sampleIndex;
        this.t_sample = tSample;
        this.pathProgress = pathProgress;
        this.baseQuadSize = VicParticleSize.captureBaseQuadSize(particle);
    }

    public Particle particle() {
        return particle;
    }

    public SimpleParticleType particleType() {
        return particleType;
    }
}
