// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.cpu.VicParticleGroupTickFrame;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleTickContext;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleTickGroup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuRenderBatch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.SimpleParticleType;

/** 由文字栅格点组成的粒子组：局部坐标固定，自转/公转/变色与 shape 一致（GPU 路径）。 */
public final class TextParticleGroup implements VicParticleTickGroup {

    private final ArrayList<TextParticle> particles;
    private final VicParticleBindings bindings = new VicParticleBindings();
    private final VicParticleGroupTransform transform;
    private final VicParticleCompiledFormula exprSpatialR;
    private final VicParticleCompiledFormula exprSpatialG;
    private final VicParticleCompiledFormula exprSpatialB;
    private final VicParticleCompiledFormula exprSpatialA;
    private final VicParticleCompiledFormula exprGlobalR;
    private final VicParticleCompiledFormula exprGlobalG;
    private final VicParticleCompiledFormula exprGlobalB;
    private final VicParticleCompiledFormula exprGlobalA;
    private final VicParticleCompiledFormula exprSpatialScale;
    private final VicParticleCompiledFormula exprGlobalScale;
    private final VicParticleCompiledFormula exprWholeOffsetX;
    private final VicParticleCompiledFormula exprWholeOffsetY;
    private final VicParticleCompiledFormula exprWholeOffsetZ;
    private final VicParticleCompiledFormula exprSelfRotX;
    private final VicParticleCompiledFormula exprSelfRotY;
    private final VicParticleCompiledFormula exprSelfRotZ;
    private final int drawDuration;
    private final double drawFeather;
    private final boolean globalUnity;
    private final boolean globalScaleUnity;
    private final int particleTypeHash;
    private final int maxAge;

    private VicParticleGroupTickFrame currentFrame;
    private boolean currentDrawActive;

    public int groupT = 0;
    public float globalR = 1f;
    public float globalG = 1f;
    public float globalB = 1f;
    public float globalA = 1f;
    public float globalScaleMul = 1f;

    public TextParticleGroup(
            SimpleParticleType particleType,
            ArrayList<TextParticle> particles,
            double originX,
            double originY,
            double originZ,
            int maxAge,
            double speedScale,
            int sampleRate,
            VicParticleGroupTransform transform,
            VicParticleCompiledFormula exprSpatialR,
            VicParticleCompiledFormula exprSpatialG,
            VicParticleCompiledFormula exprSpatialB,
            VicParticleCompiledFormula exprSpatialA,
            VicParticleCompiledFormula exprGlobalR,
            VicParticleCompiledFormula exprGlobalG,
            VicParticleCompiledFormula exprGlobalB,
            VicParticleCompiledFormula exprGlobalA,
            VicParticleCompiledFormula exprSpatialScale,
            VicParticleCompiledFormula exprGlobalScale,
            VicParticleCompiledFormula exprWholeOffsetX,
            VicParticleCompiledFormula exprWholeOffsetY,
            VicParticleCompiledFormula exprWholeOffsetZ,
            VicParticleCompiledFormula exprSelfRotX,
            VicParticleCompiledFormula exprSelfRotY,
            VicParticleCompiledFormula exprSelfRotZ,
            int drawDuration) {
        this.particles = particles;
        this.transform = transform;
        this.exprSpatialR = exprSpatialR;
        this.exprSpatialG = exprSpatialG;
        this.exprSpatialB = exprSpatialB;
        this.exprSpatialA = exprSpatialA;
        this.exprGlobalR = exprGlobalR;
        this.exprGlobalG = exprGlobalG;
        this.exprGlobalB = exprGlobalB;
        this.exprGlobalA = exprGlobalA;
        this.exprSpatialScale = exprSpatialScale;
        this.exprGlobalScale = exprGlobalScale;
        this.exprWholeOffsetX = exprWholeOffsetX;
        this.exprWholeOffsetY = exprWholeOffsetY;
        this.exprWholeOffsetZ = exprWholeOffsetZ;
        this.exprSelfRotX = exprSelfRotX;
        this.exprSelfRotY = exprSelfRotY;
        this.exprSelfRotZ = exprSelfRotZ;
        this.drawDuration = drawDuration;
        this.maxAge = maxAge;
        this.particleTypeHash = particleType.toString().hashCode();

        bindings.originX = originX;
        bindings.originY = originY;
        bindings.originZ = originZ;
        bindings.maxAge = maxAge;
        bindings.speedScale = speedScale;
        bindings.sampleRate = sampleRate;
        bindings.sampleStart = 0d;
        bindings.sampleEnd = Math.max(1, sampleRate - 1);
        bindings.sampleStep = sampleRate > 1 ? 1d : 0d;
        bindings.particleType = particleTypeHash;
        transform.bindTo(bindings);

        drawFeather = 1d / Math.max(1, sampleRate);
        globalUnity =
                exprGlobalR.isUnityDefault()
                        && exprGlobalG.isUnityDefault()
                        && exprGlobalB.isUnityDefault()
                        && exprGlobalA.isUnityDefault();
        globalScaleUnity = exprGlobalScale.isUnityDefault();

        // Initialize the visible frame through exactly the same path as later ticks, without aging.
        prepareFrame();
        for (int index = 0; index < particles.size(); index++) {
            particles.get(index).instance.lifetime = VicParticleAge.usesVicMaxAge(maxAge)
                    ? VicParticleAge.lifetimeFor(maxAge) : Integer.MAX_VALUE;
            tickParticleAt(index, currentFrame, currentDrawActive);
        }
        currentFrame = null;
    }

    public int liveParticleCount() {
        return particles.size();
    }

    public boolean isEmptyGroup() {
        return particles.isEmpty();
    }

    public void dispose() {
        releaseToPool();
    }

    public void releaseToPool() {
        VicParticleObjectPools.releaseTextGroupList(particles);
    }

    public void collectVisibleInstances(VicGpuRenderBatch batch) {
        if (!VicEffectLodGate.shouldDraw(
                bindings.originX,
                bindings.originY,
                bindings.originZ,
                VicGpuComputeConfig.effectLodBoundsRadius())) {
            return;
        }
        for (int i = 0, n = particles.size(); i < n; i++) {
            batch.add(particles.get(i).instance);
        }
    }

    /** 文本需每帧实时 facing/组变换，不进入 worker pack（与 legacy single 同类型混桶会丢失绘制）。 */
    public void collectCpuBillboardInstances(
            java.util.Map<net.minecraft.core.particles.SimpleParticleType, java.util.List<VicGpuParticleInstance>>
                    grouped) {}

    private void compactDeadParticles() {
        int write = 0;
        int n = particles.size();
        for (int read = 0; read < n; read++) {
            TextParticle tp = particles.get(read);
            if (tp.instance.isAlive()) {
                if (write != read) {
                    particles.set(write, tp);
                }
                write++;
            } else {
                VicParticleObjectPools.releaseText(tp);
            }
        }
        while (particles.size() > write) {
            particles.remove(particles.size() - 1);
        }
    }

    public boolean beginGroupTick() {
        compactDeadParticles();
        if (particles.isEmpty()) {
            currentFrame = null;
            return false;
        }
        if (!VicEffectLodGate.shouldSimulate(
                bindings.originX,
                bindings.originY,
                bindings.originZ,
                VicGpuComputeConfig.effectLodBoundsRadius())) {
            currentFrame = null;
            return false;
        }

        groupT++;
        prepareFrame();
        return true;
    }

    private void prepareFrame() {
        double drawP = VicParticleShapeDraw.drawProgress(groupT, drawDuration);
        currentDrawActive = drawDuration != 0;
        bindings.drawProgress = drawP;
        bindings.groupT = groupT;
        bindings.worldTick = VicParticleManager.worldTick();
        bindings.particleType = particleTypeHash;

        transform.updateMotion(
                bindings.speedScale,
                exprWholeOffsetX,
                exprWholeOffsetY,
                exprWholeOffsetZ,
                exprSelfRotX,
                exprSelfRotY,
                exprSelfRotZ,
                bindings,
                groupT == 0);
        transform.bindTo(bindings);

        globalR = VicParticleExpressionUtil.evalColorChannel(exprGlobalR, bindings);
        globalG = VicParticleExpressionUtil.evalColorChannel(exprGlobalG, bindings);
        globalB = VicParticleExpressionUtil.evalColorChannel(exprGlobalB, bindings);
        globalA = VicParticleExpressionUtil.evalColorChannel(exprGlobalA, bindings);
        bindings.globalR = globalR;
        bindings.globalG = globalG;
        bindings.globalB = globalB;
        bindings.globalA = globalA;

        globalScaleMul = VicParticleExpressionUtil.evalScaleChannel(exprGlobalScale, bindings);
        bindings.globalScale = globalScaleMul;

        currentFrame =
                VicParticleGroupTickFrame.capture(
                        transform,
                        bindings.originX,
                        bindings.originY,
                        bindings.originZ,
                        bindings,
                        groupT,
                        (long) bindings.worldTick,
                        particleTypeHash,
                        globalR,
                        globalG,
                        globalB,
                        globalA,
                        globalScaleMul,
                        globalUnity,
                        globalScaleUnity,
                        drawP,
                        currentDrawActive,
                        drawFeather,
                        drawDuration,
                        0,
                        maxAge);
    }

    public void tickGroupParticle(int index) {
        if (currentFrame == null) {
            return;
        }
        tickParticleAt(index, currentFrame, currentDrawActive);
    }

    public boolean endGroupTick() {
        currentFrame = null;
        compactDeadParticles();
        if (particles.isEmpty() || (VicParticleAge.usesVicMaxAge(maxAge) && groupT >= maxAge)) {
            releaseToPool();
            return false;
        }
        return true;
    }

    private void tickParticleAt(int index, VicParticleGroupTickFrame frame, boolean drawActive) {
        TextParticle tp = particles.get(index);
        VicGpuParticleInstance gpu = tp.instance;
        if (!gpu.isAlive()) {
            return;
        }

        if (frame.groupT != 0) {
            gpu.advanceAge();
            if (!gpu.isAlive()) {
                return;
            }
        }

        VicParticleBindings b = VicParticleTickContext.bindings();
        double[] posScratch = VicParticleTickContext.posScratch();
        frame.applyTo(b);

        b.sampleIndex = tp.sampleIndex;
        b.t_sample = tp.t_sample;
        b.pathProgress = tp.pathProgress;
        b.shapeX = tp.localX;
        b.shapeY = tp.localY;
        b.shapeZ = tp.localZ;

        VicParticleTransform.computeTextFinalWorldPosition(
                tp.localX,
                tp.localY,
                tp.localZ,
                frame.transform,
                frame.originX,
                frame.originY,
                frame.originZ,
                posScratch);

        if (frame.groupT == 0) {
            gpu.snapWorldPosition(posScratch[0], posScratch[1], posScratch[2]);
        } else {
            gpu.setWorldPosition(posScratch[0], posScratch[1], posScratch[2]);
        }

        double reveal =
                VicParticleShapeDraw.startReveal(
                        tp.pathProgress * (1d - frame.drawFeather),
                        frame.groupT, frame.drawDuration, frame.drawFeather);
        if (frame.groupT != 0 && drawActive && reveal <= 0d) {
            gpu.hide();
            return;
        }

        tp.spatialR = VicParticleExpressionUtil.evalColorChannel(exprSpatialR, b);
        tp.spatialG = VicParticleExpressionUtil.evalColorChannel(exprSpatialG, b);
        tp.spatialB = VicParticleExpressionUtil.evalColorChannel(exprSpatialB, b);
        tp.spatialA = VicParticleExpressionUtil.evalColorChannel(exprSpatialA, b);
        b.spatialR = tp.spatialR;
        b.spatialG = tp.spatialG;
        b.spatialB = tp.spatialB;
        b.spatialA = tp.spatialA;

        float colorR;
        float colorG;
        float colorB;
        float colorA;
        if (frame.globalUnity) {
            colorR = tp.spatialR;
            colorG = tp.spatialG;
            colorB = tp.spatialB;
            colorA = tp.spatialA;
        } else {
            colorR = VicParticleColor.clamp01(tp.spatialR * frame.globalR);
            colorG = VicParticleColor.clamp01(tp.spatialG * frame.globalG);
            colorB = VicParticleColor.clamp01(tp.spatialB * frame.globalB);
            colorA = VicParticleColor.clamp01(tp.spatialA * frame.globalA);
        }

        float drawAlpha =
                drawActive ? VicParticleShapeDraw.modulateDrawAlpha(colorA, reveal) : colorA;
        gpu.applyColor(colorR, colorG, colorB, drawAlpha);

        float spatialScale = VicParticleExpressionUtil.evalScaleChannel(exprSpatialScale, b);
        float particleScale =
                frame.globalScaleUnity ? spatialScale : spatialScale * frame.globalScaleMul;
        gpu.quadSize = tp.baseQuadSize * particleScale;
    }
}
