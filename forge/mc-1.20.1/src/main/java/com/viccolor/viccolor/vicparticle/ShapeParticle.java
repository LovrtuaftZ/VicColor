package com.viccolor.viccolor.vicparticle;

import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.SimpleParticleType;

/** 组内一个采样点：固定 {@code t_sample} 与归一化路径进度 {@code pathProgress}。 */
public final class ShapeParticle {

    private final SimpleParticleType particleType;
    private final Particle particle;
    public final int sampleIndex;
    public final double t_sample;
    /** spawn 时由 {@code t_sample} 映射到 [0,1]，供路径绘制裁剪。 */
    public final double pathProgress;
    public final float baseQuadSize;

    public float spatialR = 1f;
    public float spatialG = 1f;
    public float spatialB = 1f;
    public float spatialA = 1f;

    public ShapeParticle(
            SimpleParticleType particleType,
            Particle particle,
            int sampleIndex,
            double t_sample,
            double pathProgress) {
        this.particleType = particleType;
        this.particle = particle;
        this.sampleIndex = sampleIndex;
        this.t_sample = t_sample;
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
