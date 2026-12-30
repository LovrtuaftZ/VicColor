// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSimPool;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import com.viccolor.viccolor.vicparticle.gpu.VicParticleGpuSimEligibility;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuSingleGpuProfile;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;

/** 单个粒子：公式轨迹 + 公转 + 整体平移（GPU 实例，无原版 Particle）。 */
public final class SingleParticle {

    private VicGpuParticleInstance instance;
    private final VicParticleBindings bindings = new VicParticleBindings();
    private VicParticleCompiledFormula exprCurrentX;
    private VicParticleCompiledFormula exprCurrentY;
    private VicParticleCompiledFormula exprCurrentZ;
    private VicParticleCompiledFormula exprColorR;
    private VicParticleCompiledFormula exprColorG;
    private VicParticleCompiledFormula exprColorB;
    private VicParticleCompiledFormula exprColorA;
    private VicParticleCompiledFormula exprParticleScale;
    private float baseQuadSize;
    private final double[] posScratch = new double[3];

    private double orbitPivotX;
    private double orbitPivotY;
    private double orbitPivotZ;
    private double orbitRotX;
    private double orbitRotY;
    private double orbitRotZ;
    private double orbitRotSpeedX;
    private double orbitRotSpeedY;
    private double orbitRotSpeedZ;
    private double wholeOffsetX;
    private double wholeOffsetY;
    private double wholeOffsetZ;
    private double wholeVelX;
    private double wholeVelY;
    private double wholeVelZ;

    public float r = 1f;
    public float g = 1f;
    public float b = 1f;
    public float a = 1f;

    private int gpuSimSlot = -1;
    private int gpuProgramId;
    private boolean gpuExprMode;
    private long gpuSimStartTick;

    public SingleParticle() {}

    public void init(
            SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            double startX,
            double startY,
            double startZ,
            int maxAge,
            double speedScale,
            VicParticleSingleOrbitSpec orbitSpec,
            VicParticleCompiledFormula exprCurrentX,
            VicParticleCompiledFormula exprCurrentY,
            VicParticleCompiledFormula exprCurrentZ,
            VicParticleCompiledFormula exprColorR,
            VicParticleCompiledFormula exprColorG,
            VicParticleCompiledFormula exprColorB,
            VicParticleCompiledFormula exprColorA,
            VicParticleCompiledFormula exprParticleScale,
            boolean motionPresetLiteralGpu) {
        if (this.instance == null) {
            this.instance = VicParticleObjectPools.obtainGpu(particleType, maxAge);
        } else {
            this.instance.reinit(particleType, maxAge);
        }
        this.exprCurrentX = exprCurrentX;
        this.exprCurrentY = exprCurrentY;
        this.exprCurrentZ = exprCurrentZ;
        this.exprColorR = exprColorR;
        this.exprColorG = exprColorG;
        this.exprColorB = exprColorB;
        this.exprColorA = exprColorA;
        this.exprParticleScale = exprParticleScale;
        this.baseQuadSize =
                VicGpuParticleSpriteRegistry.baseQuadSize(Minecraft.getInstance(), particleType);

        double[] orbitPivot = orbitSpec.resolveOrbitPivot(0d, 0d, 0d);
        this.orbitPivotX = orbitPivot[0];
        this.orbitPivotY = orbitPivot[1];
        this.orbitPivotZ = orbitPivot[2];
        this.orbitRotX = orbitSpec.orbitRotX();
        this.orbitRotY = orbitSpec.orbitRotY();
        this.orbitRotZ = orbitSpec.orbitRotZ();
        this.orbitRotSpeedX = orbitSpec.orbitRotSpeedX();
        this.orbitRotSpeedY = orbitSpec.orbitRotSpeedY();
        this.orbitRotSpeedZ = orbitSpec.orbitRotSpeedZ();
        this.wholeOffsetX = orbitSpec.wholeOffsetX();
        this.wholeOffsetY = orbitSpec.wholeOffsetY();
        this.wholeOffsetZ = orbitSpec.wholeOffsetZ();
        this.wholeVelX = orbitSpec.wholeVelX();
        this.wholeVelY = orbitSpec.wholeVelY();
        this.wholeVelZ = orbitSpec.wholeVelZ();

        bindings.originX = originX;
        bindings.originY = originY;
        bindings.originZ = originZ;
        bindings.startX = startX;
        bindings.startY = startY;
        bindings.startZ = startZ;
        bindings.maxAge = maxAge;
        bindings.speedScale = speedScale;
        bindings.particleType = particleType.toString().hashCode();
        bindings.currentX = startX;
        bindings.currentY = startY;
        bindings.currentZ = startZ;
        bindings.localT = 0d;
        bindOrbitTo(bindings);

        instance.snapWorldPosition(startX, startY, startZ);
        float scale = VicParticleExpressionUtil.evalScaleChannel(exprParticleScale, bindings);
        bindings.particleScale = scale;
        instance.quadSize = baseQuadSize * scale;
        r = g = b = 1f;
        a = 1f;

        releaseGpuSim();
        Optional<VicGpuSingleGpuProfile> profile =
                VicParticleGpuSimEligibility.resolveProfile(
                        exprCurrentX,
                        exprCurrentY,
                        exprCurrentZ,
                        exprColorR,
                        exprColorG,
                        exprColorB,
                        exprColorA,
                        exprParticleScale,
                        motionPresetLiteralGpu);
        if (profile.isPresent()) {
            VicGpuSingleGpuProfile gpuProfile = profile.get();
            gpuProgramId = gpuProfile.programId();
            gpuExprMode = gpuProfile.exprMode();
            gpuSimSlot = VicGpuParticleSimPool.allocateAndWrite(this, gpuProfile);
            if (gpuSimSlot >= 0) {
                instance.gpuSimSlot = gpuSimSlot;
                gpuSimStartTick = VicParticleManager.worldTick();
            } else {
                gpuProgramId = 0;
                gpuExprMode = false;
            }
        }
    }

    public VicGpuParticleInstance instance() {
        return instance;
    }

    public boolean usesGpuSim() {
        return gpuSimSlot >= 0;
    }

    public int gpuSimSlot() {
        return gpuSimSlot;
    }

    public long gpuSimStartTick() {
        return gpuSimStartTick;
    }

    public int gpuProgramId() {
        return gpuProgramId;
    }

    public boolean gpuExprMode() {
        return gpuExprMode;
    }

    public void releaseGpuSim() {
        if (gpuSimSlot >= 0) {
            VicGpuParticleSimPool.release(gpuSimSlot);
            gpuSimSlot = -1;
        }
        gpuProgramId = 0;
        gpuExprMode = false;
        gpuSimStartTick = 0L;
        if (instance != null) {
            instance.gpuSimSlot = -1;
        }
    }

    public VicParticleBindings bindingsForGpu() {
        return bindings;
    }

    public VicParticleCompiledFormula motionFormulaXForGpu() {
        return exprCurrentX;
    }

    public VicParticleCompiledFormula motionFormulaYForGpu() {
        return exprCurrentY;
    }

    public VicParticleCompiledFormula motionFormulaZForGpu() {
        return exprCurrentZ;
    }

    public VicParticleCompiledFormula colorFormulaRForGpu() {
        return exprColorR;
    }

    public VicParticleCompiledFormula colorFormulaGForGpu() {
        return exprColorG;
    }

    public VicParticleCompiledFormula colorFormulaBForGpu() {
        return exprColorB;
    }

    public VicParticleCompiledFormula colorFormulaAForGpu() {
        return exprColorA;
    }

    public VicParticleCompiledFormula scaleFormulaForGpu() {
        return exprParticleScale;
    }

    public float baseQuadSizeForGpu() {
        return baseQuadSize;
    }

    public double orbitPivotXForGpu() {
        return orbitPivotX;
    }

    public double orbitPivotYForGpu() {
        return orbitPivotY;
    }

    public double orbitPivotZForGpu() {
        return orbitPivotZ;
    }

    public double orbitRotXForGpu() {
        return orbitRotX;
    }

    public double orbitRotYForGpu() {
        return orbitRotY;
    }

    public double orbitRotZForGpu() {
        return orbitRotZ;
    }

    public double orbitRotSpeedXForGpu() {
        return orbitRotSpeedX;
    }

    public double orbitRotSpeedYForGpu() {
        return orbitRotSpeedY;
    }

    public double orbitRotSpeedZForGpu() {
        return orbitRotSpeedZ;
    }

    public double wholeOffsetXForGpu() {
        return wholeOffsetX;
    }

    public double wholeOffsetYForGpu() {
        return wholeOffsetY;
    }

    public double wholeOffsetZForGpu() {
        return wholeOffsetZ;
    }

    public double wholeVelXForGpu() {
        return wholeVelX;
    }

    public double wholeVelYForGpu() {
        return wholeVelY;
    }

    public double wholeVelZForGpu() {
        return wholeVelZ;
    }

    public boolean tick() {
        if (!instance.isAlive()) {
            return false;
        }

        if (usesGpuSim()) {
            return instance.isAlive();
        }

        instance.advanceAge();
        if (!instance.isAlive()) {
            return false;
        }

        bindings.worldTick = VicParticleManager.worldTick();
        bindings.localT = bindings.localT + 1d;

        wholeOffsetX += wholeVelX * bindings.speedScale;
        wholeOffsetY += wholeVelY * bindings.speedScale;
        wholeOffsetZ += wholeVelZ * bindings.speedScale;
        orbitRotX += orbitRotSpeedX;
        orbitRotY += orbitRotSpeedY;
        orbitRotZ += orbitRotSpeedZ;
        bindOrbitTo(bindings);

        double formulaX = VicParticleExpressionUtil.evalOrZero(exprCurrentX, bindings);
        double formulaY = VicParticleExpressionUtil.evalOrZero(exprCurrentY, bindings);
        double formulaZ = VicParticleExpressionUtil.evalOrZero(exprCurrentZ, bindings);

        double localX = formulaX - bindings.originX;
        double localY = formulaY - bindings.originY;
        double localZ = formulaZ - bindings.originZ;

        VicParticleTransform.computeSingleWorldPosition(
                localX,
                localY,
                localZ,
                orbitPivotX,
                orbitPivotY,
                orbitPivotZ,
                orbitRotX,
                orbitRotY,
                orbitRotZ,
                wholeOffsetX,
                wholeOffsetY,
                wholeOffsetZ,
                bindings.originX,
                bindings.originY,
                bindings.originZ,
                posScratch);

        bindings.currentX = posScratch[0];
        bindings.currentY = posScratch[1];
        bindings.currentZ = posScratch[2];

        instance.setWorldPosition(posScratch[0], posScratch[1], posScratch[2]);

        r = VicParticleExpressionUtil.evalColorChannel(exprColorR, bindings);
        g = VicParticleExpressionUtil.evalColorChannel(exprColorG, bindings);
        b = VicParticleExpressionUtil.evalColorChannel(exprColorB, bindings);
        a = VicParticleExpressionUtil.evalColorChannel(exprColorA, bindings);
        bindings.colorR = r;
        bindings.colorG = g;
        bindings.colorB = b;
        bindings.colorA = a;

        instance.applyColor(r, g, b, a);

        float scale = VicParticleExpressionUtil.evalScaleChannel(exprParticleScale, bindings);
        bindings.particleScale = scale;
        instance.quadSize = baseQuadSize * scale;

        if (VicParticleAge.usesVicMaxAge((int) bindings.maxAge) && bindings.localT >= bindings.maxAge) {
            instance.remove();
            return false;
        }
        return true;
    }

    private void bindOrbitTo(VicParticleBindings b) {
        b.orbitPivotX = orbitPivotX;
        b.orbitPivotY = orbitPivotY;
        b.orbitPivotZ = orbitPivotZ;
        b.orbitRotX = orbitRotX;
        b.orbitRotY = orbitRotY;
        b.orbitRotZ = orbitRotZ;
        b.orbitRotSpeedX = orbitRotSpeedX;
        b.orbitRotSpeedY = orbitRotSpeedY;
        b.orbitRotSpeedZ = orbitRotSpeedZ;
        b.wholeOffsetX = wholeOffsetX;
        b.wholeOffsetY = wholeOffsetY;
        b.wholeOffsetZ = wholeOffsetZ;
        b.wholeVelX = wholeVelX;
        b.wholeVelY = wholeVelY;
        b.wholeVelZ = wholeVelZ;
    }
}
