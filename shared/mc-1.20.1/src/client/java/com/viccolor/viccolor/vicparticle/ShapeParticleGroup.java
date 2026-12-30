// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.cpu.VicParticleGroupTickFrame;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleTickContext;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuRenderBatch;
import com.viccolor.viccolor.vicparticle.gpu.VicParticleRenderPack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.particles.SimpleParticleType;

/** 粒子组：采样 + 形状 + 自转/公转；groupT 驱动全局色（GPU 路径，由全局调度器并行 tick 组内粒子）。 */
public final class ShapeParticleGroup {

    private final SimpleParticleType particleType;
    private final ArrayList<ShapeParticle> particles;
    private final VicParticleBindings bindings = new VicParticleBindings();
    private final VicParticleGroupTransform transform;
    private final VicParticleCompiledFormula exprShapeX;
    private final VicParticleCompiledFormula exprShapeY;
    private final VicParticleCompiledFormula exprShapeZ;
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
    private final double originX;
    private final double originY;
    private final double originZ;
    private final int drawDuration;
    private final int fadeDuration;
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

    public ShapeParticleGroup(
            SimpleParticleType particleType,
            ArrayList<ShapeParticle> particles,
            double originX,
            double originY,
            double originZ,
            int maxAge,
            double speedScale,
            double sampleStart,
            double sampleEnd,
            int sampleRate,
            VicParticleGroupTransform transform,
            VicParticleCompiledFormula exprShapeX,
            VicParticleCompiledFormula exprShapeY,
            VicParticleCompiledFormula exprShapeZ,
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
            int drawDuration,
            int fadeDuration) {
        this.particleType = particleType;
        this.particles = particles;
        this.transform = transform;
        this.exprShapeX = exprShapeX;
        this.exprShapeY = exprShapeY;
        this.exprShapeZ = exprShapeZ;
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
        this.fadeDuration = fadeDuration;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.maxAge = maxAge;
        this.particleTypeHash = particleType.toString().hashCode();

        bindings.originX = originX;
        bindings.originY = originY;
        bindings.originZ = originZ;
        bindings.maxAge = maxAge;
        bindings.speedScale = speedScale;
        bindings.sampleStart = sampleStart;
        bindings.sampleEnd = sampleEnd;
        bindings.sampleRate = sampleRate;
        bindings.sampleStep = (sampleEnd - sampleStart) / sampleRate;
        bindings.particleType = particleTypeHash;
        transform.bindTo(bindings);

        drawFeather =
                VicParticleShapeDraw.normalizedFeather(sampleStart, sampleEnd, bindings.sampleStep);
        globalUnity =
                exprGlobalR.isUnityDefault()
                        && exprGlobalG.isUnityDefault()
                        && exprGlobalB.isUnityDefault()
                        && exprGlobalA.isUnityDefault();
        globalScaleUnity = exprGlobalScale.isUnityDefault();

        for (ShapeParticle sp : this.particles) {
            sp.instance.lifetime =
                    VicParticleAge.usesVicMaxAge(maxAge)
                            ? VicParticleAge.lifetimeFor(maxAge)
                            : Integer.MAX_VALUE;
        }
    }

    public List<ShapeParticle> particlesView() {
        return Collections.unmodifiableList(particles);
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
        VicParticleObjectPools.releaseShapeGroupList(particles);
    }

    public void collectVisibleInstances(VicGpuRenderBatch batch) {
        if (!VicEffectLodGate.shouldDraw(
                originX, originY, originZ, VicGpuComputeConfig.effectLodBoundsRadius())) {
            return;
        }
        for (int i = 0, n = particles.size(); i < n; i++) {
            batch.add(particles.get(i).instance);
        }
    }

    /** 公式形状需实时插值/组变换，不进入 worker pack（与 legacy single 同类型 legacy 路径会丢失 pack 绘制）。 */
    public void collectCpuBillboardInstances(
            java.util.Map<net.minecraft.core.particles.SimpleParticleType, java.util.List<VicGpuParticleInstance>>
                    grouped) {}

    private void compactDeadParticles() {
        int write = 0;
        int n = particles.size();
        for (int read = 0; read < n; read++) {
            ShapeParticle sp = particles.get(read);
            if (sp.instance.isAlive()) {
                if (write != read) {
                    particles.set(write, sp);
                }
                write++;
            } else {
                VicParticleObjectPools.releaseShape(sp);
            }
        }
        while (particles.size() > write) {
            particles.remove(particles.size() - 1);
        }
    }

    /** 组级串行准备：推进 groupT、变换与全局色，生成只读帧快照供并行粒子 tick 使用。 */
    public boolean beginGroupTick() {
        compactDeadParticles();
        if (particles.isEmpty()) {
            currentFrame = null;
            return false;
        }
        if (!VicEffectLodGate.shouldSimulate(
                originX, originY, originZ, VicGpuComputeConfig.effectLodBoundsRadius())) {
            currentFrame = null;
            return false;
        }

        groupT++;
        bindings.groupT = groupT;
        bindings.worldTick = VicParticleManager.worldTick();
        bindings.particleType = particleTypeHash;

        transform.tickMotion(
                bindings.speedScale,
                exprWholeOffsetX,
                exprWholeOffsetY,
                exprWholeOffsetZ,
                exprSelfRotX,
                exprSelfRotY,
                exprSelfRotZ,
                bindings);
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

        double drawP = VicParticleShapeDraw.drawProgress(groupT, drawDuration);
        currentDrawActive = VicParticleShapeDraw.usesPathAnimation(drawDuration, fadeDuration);
        bindings.drawProgress = drawP;

        currentFrame =
                VicParticleGroupTickFrame.capture(
                        transform,
                        originX,
                        originY,
                        originZ,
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
                        fadeDuration,
                        maxAge);
        return true;
    }

    /** 由 {@link com.viccolor.viccolor.vicparticle.cpu.VicParticleGlobalTickScheduler} 全局并行调用。 */
    public void tickGroupParticle(int index) {
        if (currentFrame == null) {
            return;
        }
        tickParticleAt(index, currentFrame, currentDrawActive);
    }

    /** 并行结束后主线程压实并判定组是否存活。 */
    public boolean endGroupTick() {
        currentFrame = null;
        compactDeadParticles();
        if (particles.isEmpty()) {
            return false;
        }
        if (VicParticleAge.usesVicMaxAge(maxAge) && groupT >= maxAge) {
            releaseToPool();
            return false;
        }
        return true;
    }

    private void tickParticleAt(int index, VicParticleGroupTickFrame frame, boolean drawActive) {
        ShapeParticle sp = particles.get(index);
        VicGpuParticleInstance gpu = sp.instance;
        if (!gpu.isAlive()) {
            return;
        }

        gpu.advanceAge();
        if (!gpu.isAlive()) {
            return;
        }

        VicParticleBindings b = VicParticleTickContext.bindings();
        double[] posScratch = VicParticleTickContext.posScratch();
        frame.applyTo(b);

        b.sampleIndex = sp.sampleIndex;
        b.t_sample = sp.t_sample;
        b.pathProgress = sp.pathProgress;

        b.shapeX = VicParticleExpressionUtil.evalOrZero(exprShapeX, b);
        b.shapeY = VicParticleExpressionUtil.evalOrZero(exprShapeY, b);
        b.shapeZ = VicParticleExpressionUtil.evalOrZero(exprShapeZ, b);

        VicParticleTransform.computeFinalWorldPosition(
                b.shapeX,
                b.shapeY,
                b.shapeZ,
                frame.transform,
                frame.originX,
                frame.originY,
                frame.originZ,
                posScratch);

        gpu.setWorldPosition(posScratch[0], posScratch[1], posScratch[2]);

        double reveal =
                VicParticleShapeDraw.combinedReveal(
                        sp.pathProgress,
                        frame.groupT,
                        frame.drawDuration,
                        frame.lifetime,
                        frame.fadeDuration,
                        frame.drawFeather);
        if (drawActive && reveal <= 0d) {
            gpu.hide();
            return;
        }

        sp.spatialR = VicParticleExpressionUtil.evalColorChannel(exprSpatialR, b);
        sp.spatialG = VicParticleExpressionUtil.evalColorChannel(exprSpatialG, b);
        sp.spatialB = VicParticleExpressionUtil.evalColorChannel(exprSpatialB, b);
        sp.spatialA = VicParticleExpressionUtil.evalColorChannel(exprSpatialA, b);
        b.spatialR = sp.spatialR;
        b.spatialG = sp.spatialG;
        b.spatialB = sp.spatialB;
        b.spatialA = sp.spatialA;

        float colorR;
        float colorG;
        float colorB;
        float colorA;
        if (frame.globalUnity) {
            colorR = sp.spatialR;
            colorG = sp.spatialG;
            colorB = sp.spatialB;
            colorA = sp.spatialA;
        } else {
            colorR = VicParticleColor.clamp01(sp.spatialR * frame.globalR);
            colorG = VicParticleColor.clamp01(sp.spatialG * frame.globalG);
            colorB = VicParticleColor.clamp01(sp.spatialB * frame.globalB);
            colorA = VicParticleColor.clamp01(sp.spatialA * frame.globalA);
        }

        float drawAlpha =
                drawActive ? VicParticleShapeDraw.modulateDrawAlpha(colorA, reveal) : colorA;
        gpu.applyColor(colorR, colorG, colorB, drawAlpha);

        float spatialScale = VicParticleExpressionUtil.evalScaleChannel(exprSpatialScale, b);
        float particleScale =
                frame.globalScaleUnity ? spatialScale : spatialScale * frame.globalScaleMul;
        gpu.quadSize = sp.baseQuadSize * particleScale;
    }
}
