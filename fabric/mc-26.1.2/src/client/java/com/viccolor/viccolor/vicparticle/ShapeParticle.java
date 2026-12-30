// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;

/** 组内一个采样点：固定 {@code t_sample} 与归一化路径进度 {@code pathProgress}。 */
public final class ShapeParticle {

    private SimpleParticleType particleType;
    public VicGpuParticleInstance instance;
    public int sampleIndex;
    public double t_sample;
    /** spawn 时由 {@code t_sample} 映射到 [0,1]，供路径绘制裁剪。 */
    public double pathProgress;
    public float baseQuadSize;

    public float spatialR = 1f;
    public float spatialG = 1f;
    public float spatialB = 1f;
    public float spatialA = 1f;

    public ShapeParticle(SimpleParticleType particleType) {
        this.particleType = particleType;
        this.instance = VicParticleObjectPools.obtainGpu(particleType, 0);
    }

    public void reinit(
            SimpleParticleType particleType, int sampleIndex, double tSample, double pathProgress) {
        this.particleType = particleType;
        this.sampleIndex = sampleIndex;
        this.t_sample = tSample;
        this.pathProgress = pathProgress;
        this.instance.reinit(particleType, 0);
        this.baseQuadSize =
                VicGpuParticleSpriteRegistry.baseQuadSize(Minecraft.getInstance(), particleType);
        spatialR = spatialG = spatialB = spatialA = 1f;
    }

    public SimpleParticleType particleType() {
        return particleType;
    }
}
