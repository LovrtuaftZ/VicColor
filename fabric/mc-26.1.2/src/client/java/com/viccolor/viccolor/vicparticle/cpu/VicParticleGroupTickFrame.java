// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.vicparticle.VicParticleBindings;
import com.viccolor.viccolor.vicparticle.VicParticleGroupTransform;

/**
 * 组 tick 的只读帧快照：主线程完成 groupT / 全局色 / 变换后，工作线程仅读取此快照更新组内粒子。
 */
public final class VicParticleGroupTickFrame {

    public final VicParticleGroupTransform transform;
    public final double originX;
    public final double originY;
    public final double originZ;
    public final int groupT;
    public final long worldTick;
    public final int particleTypeHash;
    public final float globalR;
    public final float globalG;
    public final float globalB;
    public final float globalA;
    public final float globalScaleMul;
    public final boolean globalUnity;
    public final boolean globalScaleUnity;
    public final double drawP;
    public final boolean drawActive;
    public final double drawFeather;
    public final int drawDuration;
    public final int fadeDuration;
    public final int lifetime;
    public final double maxAge;
    public final double speedScale;
    public final double sampleStart;
    public final double sampleEnd;
    public final double sampleRate;
    public final double sampleStep;

    private VicParticleGroupTickFrame(
            VicParticleGroupTransform transform,
            double originX,
            double originY,
            double originZ,
            VicParticleBindings bindings,
            int groupT,
            long worldTick,
            int particleTypeHash,
            float globalR,
            float globalG,
            float globalB,
            float globalA,
            float globalScaleMul,
            boolean globalUnity,
            boolean globalScaleUnity,
            double drawP,
            boolean drawActive,
            double drawFeather,
            int drawDuration,
            int fadeDuration,
            int lifetime) {
        this.transform = transform;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.groupT = groupT;
        this.worldTick = worldTick;
        this.particleTypeHash = particleTypeHash;
        this.globalR = globalR;
        this.globalG = globalG;
        this.globalB = globalB;
        this.globalA = globalA;
        this.globalScaleMul = globalScaleMul;
        this.globalUnity = globalUnity;
        this.globalScaleUnity = globalScaleUnity;
        this.drawP = drawP;
        this.drawActive = drawActive;
        this.drawFeather = drawFeather;
        this.drawDuration = drawDuration;
        this.fadeDuration = fadeDuration;
        this.lifetime = lifetime;
        this.maxAge = bindings.maxAge;
        this.speedScale = bindings.speedScale;
        this.sampleStart = bindings.sampleStart;
        this.sampleEnd = bindings.sampleEnd;
        this.sampleRate = bindings.sampleRate;
        this.sampleStep = bindings.sampleStep;
    }

    public void applyTo(VicParticleBindings bindings) {
        // Scratch storage is shared by successive points on the same worker. No formula may
        // observe the previous point's partially computed position or color.
        bindings.shapeX = bindings.shapeY = bindings.shapeZ = 0d;
        bindings.spatialR = bindings.spatialG = bindings.spatialB = bindings.spatialA = 0d;
        bindings.spatialScale = bindings.particleScale = 0d;
        bindings.groupT = groupT;
        bindings.worldTick = worldTick;
        bindings.particleType = particleTypeHash;
        bindings.originX = originX;
        bindings.originY = originY;
        bindings.originZ = originZ;
        bindings.globalR = globalR;
        bindings.globalG = globalG;
        bindings.globalB = globalB;
        bindings.globalA = globalA;
        bindings.globalScale = globalScaleMul;
        bindings.drawProgress = drawP;
        bindings.maxAge = maxAge;
        bindings.speedScale = speedScale;
        bindings.sampleStart = sampleStart;
        bindings.sampleEnd = sampleEnd;
        bindings.sampleRate = sampleRate;
        bindings.sampleStep = sampleStep;
        transform.bindTo(bindings);
    }

    public static VicParticleGroupTickFrame capture(
            VicParticleGroupTransform transform,
            double originX,
            double originY,
            double originZ,
            VicParticleBindings bindings,
            int groupT,
            long worldTick,
            int particleTypeHash,
            float globalR,
            float globalG,
            float globalB,
            float globalA,
            float globalScaleMul,
            boolean globalUnity,
            boolean globalScaleUnity,
            double drawP,
            boolean drawActive,
            double drawFeather,
            int drawDuration,
            int fadeDuration,
            int lifetime) {
        return new VicParticleGroupTickFrame(
                transform,
                originX,
                originY,
                originZ,
                bindings,
                groupT,
                worldTick,
                particleTypeHash,
                globalR,
                globalG,
                globalB,
                globalA,
                globalScaleMul,
                globalUnity,
                globalScaleUnity,
                drawP,
                drawActive,
                drawFeather,
                drawDuration,
                fadeDuration,
                lifetime);
    }
}
