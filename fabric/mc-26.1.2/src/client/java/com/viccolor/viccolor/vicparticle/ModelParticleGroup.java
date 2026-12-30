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
import net.minecraft.core.particles.SimpleParticleType;

/** 3D 模型/点云粒子组：颜色来自文件顶点色，仅受 {@code brightness} 与逐点绘制进度影响。 */
public final class ModelParticleGroup implements VicParticleTickGroup {

    private final ArrayList<ModelParticle> particles;
    private final VicParticleBindings bindings = new VicParticleBindings();
    private final VicParticleGroupTransform transform;
    private final VicParticleCompiledFormula exprSpatialScale;
    private final VicParticleCompiledFormula exprGlobalScale;
    private final VicParticleCompiledFormula exprWholeOffsetX;
    private final VicParticleCompiledFormula exprWholeOffsetY;
    private final VicParticleCompiledFormula exprWholeOffsetZ;
    private final VicParticleCompiledFormula exprSelfRotX;
    private final VicParticleCompiledFormula exprSelfRotY;
    private final VicParticleCompiledFormula exprSelfRotZ;
    private final int drawDuration;
    private final float brightness;
    private final double drawFeather;
    private final boolean globalScaleUnity;
    private final int particleTypeHash;
    private final int maxAge;

    private VicParticleGroupTickFrame currentFrame;
    private boolean currentDrawActive;

    public int groupT = 0;
    public float globalScaleMul = 1f;

    public ModelParticleGroup(
            SimpleParticleType particleType,
            ArrayList<ModelParticle> particles,
            double originX,
            double originY,
            double originZ,
            int maxAge,
            double speedScale,
            int sampleRate,
            VicParticleGroupTransform transform,
            VicParticleCompiledFormula exprSpatialScale,
            VicParticleCompiledFormula exprGlobalScale,
            VicParticleCompiledFormula exprWholeOffsetX,
            VicParticleCompiledFormula exprWholeOffsetY,
            VicParticleCompiledFormula exprWholeOffsetZ,
            VicParticleCompiledFormula exprSelfRotX,
            VicParticleCompiledFormula exprSelfRotY,
            VicParticleCompiledFormula exprSelfRotZ,
            int drawDuration,
            double brightness) {
        this.particles = particles;
        this.transform = transform;
        this.exprSpatialScale = exprSpatialScale;
        this.exprGlobalScale = exprGlobalScale;
        this.exprWholeOffsetX = exprWholeOffsetX;
        this.exprWholeOffsetY = exprWholeOffsetY;
        this.exprWholeOffsetZ = exprWholeOffsetZ;
        this.exprSelfRotX = exprSelfRotX;
        this.exprSelfRotY = exprSelfRotY;
        this.exprSelfRotZ = exprSelfRotZ;
        this.drawDuration = drawDuration;
        this.brightness = (float) (brightness > 0d ? brightness : 0d);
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

    public double originX() {
        return bindings.originX;
    }

    public double originY() {
        return bindings.originY;
    }

    public double originZ() {
        return bindings.originZ;
    }

    public boolean isEmptyGroup() {
        return particles.isEmpty();
    }

    public void dispose() {
        releaseToPool();
    }

    public void releaseToPool() {
        VicParticleObjectPools.releaseModelGroupList(particles);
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

    /** 点云/模型组需实时插值 + 半透明排序，不进入 worker pack。 */
    public void collectCpuBillboardInstances(
            java.util.Map<net.minecraft.core.particles.SimpleParticleType, java.util.List<VicGpuParticleInstance>>
                    grouped) {}

    private void compactDeadParticles() {
        int write = 0;
        int n = particles.size();
        for (int read = 0; read < n; read++) {
            ModelParticle mp = particles.get(read);
            if (mp.instance.isAlive()) {
                if (write != read) {
                    particles.set(write, mp);
                }
                write++;
            } else {
                VicParticleObjectPools.releaseModel(mp);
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

        bindings.globalR = 1f;
        bindings.globalG = 1f;
        bindings.globalB = 1f;
        bindings.globalA = 1f;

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
                        1f,
                        1f,
                        1f,
                        1f,
                        globalScaleMul,
                        true,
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
        ModelParticle mp = particles.get(index);
        VicGpuParticleInstance gpu = mp.instance;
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

        b.sampleIndex = mp.sampleIndex;
        b.t_sample = mp.t_sample;
        b.pathProgress = mp.pathProgress;
        b.shapeX = mp.localX;
        b.shapeY = mp.localY;
        b.shapeZ = mp.localZ;

        VicParticleTransform.computeFinalWorldPosition(
                mp.localX,
                mp.localY,
                mp.localZ,
                frame.transform,
                frame.originX,
                frame.originY,
                frame.originZ,
                posScratch);

        if (frame.groupT == 0 || gpu.snapRender) {
            gpu.snapWorldPosition(posScratch[0], posScratch[1], posScratch[2]);
        } else {
            gpu.setWorldPosition(posScratch[0], posScratch[1], posScratch[2]);
        }

        double reveal =
                VicParticleShapeDraw.startReveal(
                        mp.pathProgress * (1d - frame.drawFeather),
                        frame.groupT, frame.drawDuration, frame.drawFeather);
        if (frame.groupT != 0 && drawActive && reveal <= 0d) {
            gpu.hide();
            return;
        }

        float colorR = VicParticleColor.clamp01(mp.vertexR * brightness);
        float colorG = VicParticleColor.clamp01(mp.vertexG * brightness);
        float colorB = VicParticleColor.clamp01(mp.vertexB * brightness);
        float colorA = VicParticleColor.clamp01(mp.vertexA);

        float drawAlpha =
                drawActive ? VicParticleShapeDraw.modulateDrawAlpha(colorA, reveal) : colorA;
        gpu.applyColor(colorR, colorG, colorB, drawAlpha);

        float spatialScale = VicParticleExpressionUtil.evalScaleChannel(exprSpatialScale, b);
        float particleScale =
                frame.globalScaleUnity ? spatialScale : spatialScale * frame.globalScaleMul;
        gpu.quadSize = mp.baseQuadSize * particleScale;
    }
}
