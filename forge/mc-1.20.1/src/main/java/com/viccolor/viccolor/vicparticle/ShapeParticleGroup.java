package com.viccolor.viccolor.vicparticle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.SimpleParticleType;

/** 粒子组：采样 + 形状 + 自转/公转；groupT 驱动全局色。 */
public final class ShapeParticleGroup {

  private final SimpleParticleType particleType;
  private final List<ShapeParticle> particles;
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
  private final double drawFeather;
  private final boolean globalUnity;
  private final boolean globalScaleUnity;
  private final int particleTypeHash;
  private final double[] posScratch = new double[3];

  public int groupT = 0;
  public float globalR = 1f;
  public float globalG = 1f;
  public float globalB = 1f;
  public float globalA = 1f;
  public float globalScaleMul = 1f;

  public ShapeParticleGroup(
          SimpleParticleType particleType,
          List<ShapeParticle> particles,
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
          int drawDuration) {
    this.particleType = particleType;
    this.particles = new ArrayList<>(particles);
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
    this.originX = originX;
    this.originY = originY;
    this.originZ = originZ;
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
    globalUnity = exprGlobalR.isUnityDefault()
        && exprGlobalG.isUnityDefault()
        && exprGlobalB.isUnityDefault()
        && exprGlobalA.isUnityDefault();
    globalScaleUnity = exprGlobalScale.isUnityDefault();
  }

  public List<ShapeParticle> particlesView() {
    return Collections.unmodifiableList(particles);
  }

  int liveParticleCount() {
    return particles.size();
  }

  boolean containsParticle(Particle particle) {
    for (ShapeParticle sp : particles) {
      if (sp.particle() == particle) {
        return true;
      }
    }
    return false;
  }

  void dispose() {
    for (ShapeParticle sp : particles) {
      VicParticleManager.releaseManagedParticle(sp.particle());
    }
    particles.clear();
  }

  public boolean tick() {
    particles.removeIf(sp -> !sp.particle().isAlive());
    if (particles.isEmpty()) {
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
    boolean drawActive = drawDuration > 0;
    bindings.drawProgress = drawP;

    for (ShapeParticle sp : particles) {
      Particle vanilla = sp.particle();
      if (!vanilla.isAlive()) {
        continue;
      }

      VicParticleAge.advance(vanilla);
      if (!vanilla.isAlive()) {
        continue;
      }

      bindings.sampleIndex = sp.sampleIndex;
      bindings.t_sample = sp.t_sample;
      bindings.pathProgress = sp.pathProgress;

      bindings.shapeX = VicParticleExpressionUtil.evalOrZero(exprShapeX, bindings);
      bindings.shapeY = VicParticleExpressionUtil.evalOrZero(exprShapeY, bindings);
      bindings.shapeZ = VicParticleExpressionUtil.evalOrZero(exprShapeZ, bindings);

      VicParticleTransform.computeFinalWorldPosition(
          bindings.shapeX,
          bindings.shapeY,
          bindings.shapeZ,
          transform,
          originX,
          originY,
          originZ,
          posScratch);

      VicParticlePosition.setWorldPosition(
          sp.particle(), posScratch[0], posScratch[1], posScratch[2]);

      double reveal =
          VicParticleShapeDraw.computeReveal(sp.pathProgress, drawP, drawDuration, drawFeather);
      if (drawActive && reveal <= 0d) {
        VicParticleColor.applyHidden(sp.particle());
        continue;
      }

      sp.spatialR = VicParticleExpressionUtil.evalColorChannel(exprSpatialR, bindings);
      sp.spatialG = VicParticleExpressionUtil.evalColorChannel(exprSpatialG, bindings);
      sp.spatialB = VicParticleExpressionUtil.evalColorChannel(exprSpatialB, bindings);
      sp.spatialA = VicParticleExpressionUtil.evalColorChannel(exprSpatialA, bindings);
      bindings.spatialR = sp.spatialR;
      bindings.spatialG = sp.spatialG;
      bindings.spatialB = sp.spatialB;
      bindings.spatialA = sp.spatialA;

      float colorR;
      float colorG;
      float colorB;
      float colorA;
      if (globalUnity) {
        colorR = sp.spatialR;
        colorG = sp.spatialG;
        colorB = sp.spatialB;
        colorA = sp.spatialA;
      } else {
        colorR = VicParticleColor.clamp01(sp.spatialR * globalR);
        colorG = VicParticleColor.clamp01(sp.spatialG * globalG);
        colorB = VicParticleColor.clamp01(sp.spatialB * globalB);
        colorA = VicParticleColor.clamp01(sp.spatialA * globalA);
      }

      bindings.colorR = colorR;
      bindings.colorG = colorG;
      bindings.colorB = colorB;
      bindings.colorA = colorA;

      float drawAlpha =
          drawActive ? VicParticleShapeDraw.modulateDrawAlpha(colorA, reveal) : colorA;
      VicParticleColor.apply(sp.particle(), colorR, colorG, colorB, drawAlpha);

      float spatialScale = VicParticleExpressionUtil.evalScaleChannel(exprSpatialScale, bindings);
      bindings.spatialScale = spatialScale;
      float particleScale = globalScaleUnity ? spatialScale : spatialScale * globalScaleMul;
      bindings.particleScale = particleScale;
      VicParticleSize.apply(sp.particle(), sp.baseQuadSize, particleScale);
    }

    if (VicParticleAge.usesVicMaxAge((int) bindings.maxAge) && groupT >= bindings.maxAge) {
      for (ShapeParticle sp : particles) {
        VicParticleManager.releaseManagedParticle(sp.particle());
      }
      particles.clear();
      return false;
    }
    return true;
  }
}
