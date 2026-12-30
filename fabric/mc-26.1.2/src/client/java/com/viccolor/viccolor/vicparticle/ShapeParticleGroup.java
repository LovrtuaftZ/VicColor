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
import java.util.Collections;
import java.util.List;
import net.minecraft.core.particles.SimpleParticleType;

/** 粒子组：采样 + 形状 + 自转/公转；groupT 驱动全局色（GPU 路径，由全局调度器并行 tick 组内粒子）。 */
public final class ShapeParticleGroup implements VicParticleTickGroup {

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
    /** Indexed by the original sample index, even when the live list is compacted. */
    private final double[] localXYZ;

    long cachedCoordinateBytes() {
        return localXYZ == null ? 0L : (long) localXYZ.length * Double.BYTES;
    }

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

        localXYZ = exprShapeX.isSampleInvariant()
                        && exprShapeY.isSampleInvariant()
                        && exprShapeZ.isSampleInvariant()
                        && VicParticleManager.canCacheShape(sampleRate)
                ? new double[3 * sampleRate]
                : null;
        // Initialize the visible frame through exactly the same path as later ticks, without aging.
        prepareFrame();
        for (int index = 0; index < particles.size(); index++) {
            particles.get(index).instance.lifetime = VicParticleAge.usesVicMaxAge(maxAge)
                    ? VicParticleAge.lifetimeFor(maxAge) : Integer.MAX_VALUE;
            tickParticleAt(index, currentFrame, currentDrawActive);
        }
        currentFrame = null;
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
        prepareFrame();
        return true;
    }

    private void prepareFrame() {
        double drawP = VicParticleShapeDraw.drawProgress(groupT, drawDuration);
        currentDrawActive = VicParticleShapeDraw.usesPathAnimation(drawDuration, fadeDuration);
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
        if (particles.isEmpty() || (VicParticleAge.usesVicMaxAge(maxAge) && groupT >= maxAge)) {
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

        if (frame.groupT != 0) {
            gpu.advanceAge();
            if (!gpu.isAlive()) {
                return;
            }
        }

        VicParticleBindings b = VicParticleTickContext.bindings();
        double[] posScratch = VicParticleTickContext.posScratch();
        frame.applyTo(b);

        b.sampleIndex = sp.sampleIndex;
        b.t_sample = sp.t_sample;
        b.pathProgress = sp.pathProgress;

        int offset = 3 * sp.sampleIndex;
        if (localXYZ != null && frame.groupT != 0) {
            b.shapeX = localXYZ[offset];
            b.shapeY = localXYZ[offset + 1];
            b.shapeZ = localXYZ[offset + 2];
        } else {
            b.shapeX = exprShapeX.evalMotion(b);
            b.shapeY = exprShapeY.evalMotion(b);
            b.shapeZ = exprShapeZ.evalMotion(b);
            if (localXYZ != null) {
                localXYZ[offset] = b.shapeX;
                localXYZ[offset + 1] = b.shapeY;
                localXYZ[offset + 2] = b.shapeZ;
            }
        }

        VicParticleTransform.computeFinalWorldPosition(
                b.shapeX,
                b.shapeY,
                b.shapeZ,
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
                VicParticleShapeDraw.combinedReveal(
                        sp.pathProgress,
                        frame.groupT,
                        frame.drawDuration,
                        frame.lifetime,
                        frame.fadeDuration,
                        frame.drawFeather);
        if (frame.groupT != 0 && drawActive && reveal <= 0d) {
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
