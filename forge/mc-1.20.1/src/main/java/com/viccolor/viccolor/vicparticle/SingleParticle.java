package com.viccolor.viccolor.vicparticle;

import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.SimpleParticleType;

/** 单个粒子：公式轨迹 + 公转 + 整体平移。 */
public final class SingleParticle {

  private final Particle particle;
  private final VicParticleBindings bindings = new VicParticleBindings();
  private final VicParticleCompiledFormula exprCurrentX;
  private final VicParticleCompiledFormula exprCurrentY;
  private final VicParticleCompiledFormula exprCurrentZ;
  private final VicParticleCompiledFormula exprColorR;
  private final VicParticleCompiledFormula exprColorG;
  private final VicParticleCompiledFormula exprColorB;
  private final VicParticleCompiledFormula exprColorA;
  private final VicParticleCompiledFormula exprParticleScale;
  private final float baseQuadSize;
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

  public SingleParticle(
          SimpleParticleType particleType,
          Particle particle,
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
          VicParticleCompiledFormula exprParticleScale) {
    this.particle = particle;
    this.exprCurrentX = exprCurrentX;
    this.exprCurrentY = exprCurrentY;
    this.exprCurrentZ = exprCurrentZ;
    this.exprColorR = exprColorR;
    this.exprColorG = exprColorG;
    this.exprColorB = exprColorB;
    this.exprColorA = exprColorA;
    this.exprParticleScale = exprParticleScale;
    this.baseQuadSize = VicParticleSize.captureBaseQuadSize(particle);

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

    float scale = VicParticleExpressionUtil.evalScaleChannel(exprParticleScale, bindings);
    bindings.particleScale = scale;
    VicParticleSize.apply(particle, baseQuadSize, scale);
  }

  public Particle particle() {
    return particle;
  }

  public boolean tick() {
    if (!particle.isAlive()) {
      VicParticleManager.releaseManagedParticle(particle);
      return false;
    }

    VicParticleAge.advance(particle);
    if (!particle.isAlive()) {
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

    VicParticlePosition.setWorldPosition(
        particle, posScratch[0], posScratch[1], posScratch[2]);

    r = VicParticleExpressionUtil.evalColorChannel(exprColorR, bindings);
    g = VicParticleExpressionUtil.evalColorChannel(exprColorG, bindings);
    b = VicParticleExpressionUtil.evalColorChannel(exprColorB, bindings);
    a = VicParticleExpressionUtil.evalColorChannel(exprColorA, bindings);
    bindings.colorR = r;
    bindings.colorG = g;
    bindings.colorB = b;
    bindings.colorA = a;

    VicParticleColor.apply(particle, r, g, b, a);

    float scale = VicParticleExpressionUtil.evalScaleChannel(exprParticleScale, bindings);
    bindings.particleScale = scale;
    VicParticleSize.apply(particle, baseQuadSize, scale);

    if (VicParticleAge.usesVicMaxAge((int) bindings.maxAge) && bindings.localT >= bindings.maxAge) {
      VicParticleManager.releaseManagedParticle(particle);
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
