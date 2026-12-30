// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;

/** 文字组内一个粒子：固定局部坐标 + 采样索引（供颜色公式使用）。 */
public final class TextParticle {

    private SimpleParticleType particleType;
    public VicGpuParticleInstance instance;
    public double localX;
    public double localY;
    public double localZ;
    public int sampleIndex;
    public double t_sample;
    public double pathProgress;
    public float baseQuadSize;

    public float spatialR = 1f;
    public float spatialG = 1f;
    public float spatialB = 1f;
    public float spatialA = 1f;

    public TextParticle(SimpleParticleType particleType) {
        this.particleType = particleType;
        this.instance = VicParticleObjectPools.obtainGpu(particleType, 0);
    }

    public void reinit(
            SimpleParticleType particleType,
            double localX,
            double localY,
            double localZ,
            int sampleIndex,
            double tSample,
            double pathProgress) {
        this.particleType = particleType;
        this.localX = localX;
        this.localY = localY;
        this.localZ = localZ;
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
