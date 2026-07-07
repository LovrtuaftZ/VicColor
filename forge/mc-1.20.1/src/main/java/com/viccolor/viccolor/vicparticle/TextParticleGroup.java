package com.viccolor.viccolor.vicparticle;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.SimpleParticleType;

/** 由文字栅格点组成的粒子组：局部坐标固定，自转/公转/变色与 shape 一致。 */
public final class TextParticleGroup {

  private final List<TextParticle> particles;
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
  private final double[] posScratch = new double[3];

  public int groupT = 0;
  public float globalR = 1f;
  public float globalG = 1f;
  public float globalB = 1f;
  public float globalA = 1f;
  public float globalScaleMul = 1f;

  public TextParticleGroup(
          SimpleParticleType particleType,
          List<TextParticle> particles,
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
    this.particles = new ArrayList<>(particles);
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

    drawFeather = sampleRate > 1 ? 1d / (sampleRate - 1) : 1d;
    globalUnity = exprGlobalR.isUnityDefault()
        && exprGlobalG.isUnityDefault()
        && exprGlobalB.isUnityDefault()
        && exprGlobalA.isUnityDefault();
    globalScaleUnity = exprGlobalScale.isUnityDefault();
  }

  int liveParticleCount() {
    return particles.size();
  }

  boolean containsParticle(Particle particle) {
    for (TextParticle tp : particles) {
      if (tp.particle() == particle) {
        return true;
      }
    }
    return false;
  }

  void dispose() {
    for (TextParticle tp : particles) {
      VicParticleManager.releaseManagedParticle(tp.particle());
    }
    particles.clear();
  }

  public boolean tick() {
    particles.removeIf(tp -> !tp.particle().isAlive());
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

    for (TextParticle tp : particles) {
      Particle vanilla = tp.particle();
      if (!vanilla.isAlive()) {
        continue;
      }

      VicParticleAge.advance(vanilla);
      if (!vanilla.isAlive()) {
        continue;
      }

      bindings.sampleIndex = tp.sampleIndex;
      bindings.t_sample = tp.t_sample;
      bindings.pathProgress = tp.pathProgress;
      bindings.shapeX = tp.localX;
      bindings.shapeY = tp.localY;
      bindings.shapeZ = tp.localZ;

      VicParticleTransform.computeFinalWorldPosition(
          tp.localX,
          tp.localY,
          tp.localZ,
          transform,
          bindings.originX,
          bindings.originY,
          bindings.originZ,
          posScratch);

      VicParticlePosition.setWorldPosition(
          tp.particle(), posScratch[0], posScratch[1], posScratch[2]);

      double reveal =
          VicParticleShapeDraw.computeReveal(tp.pathProgress, drawP, drawDuration, drawFeather);
      if (drawActive && reveal <= 0d) {
        VicParticleColor.applyHidden(tp.particle());
        continue;
      }

      tp.spatialR = VicParticleExpressionUtil.evalColorChannel(exprSpatialR, bindings);
      tp.spatialG = VicParticleExpressionUtil.evalColorChannel(exprSpatialG, bindings);
      tp.spatialB = VicParticleExpressionUtil.evalColorChannel(exprSpatialB, bindings);
      tp.spatialA = VicParticleExpressionUtil.evalColorChannel(exprSpatialA, bindings);
      bindings.spatialR = tp.spatialR;
      bindings.spatialG = tp.spatialG;
      bindings.spatialB = tp.spatialB;
      bindings.spatialA = tp.spatialA;

      float colorR;
      float colorG;
      float colorB;
      float colorA;
      if (globalUnity) {
        colorR = tp.spatialR;
        colorG = tp.spatialG;
        colorB = tp.spatialB;
        colorA = tp.spatialA;
      } else {
        colorR = VicParticleColor.clamp01(tp.spatialR * globalR);
        colorG = VicParticleColor.clamp01(tp.spatialG * globalG);
        colorB = VicParticleColor.clamp01(tp.spatialB * globalB);
        colorA = VicParticleColor.clamp01(tp.spatialA * globalA);
      }

      float drawAlpha =
          drawActive ? VicParticleShapeDraw.modulateDrawAlpha(colorA, reveal) : colorA;
      VicParticleColor.apply(tp.particle(), colorR, colorG, colorB, drawAlpha);

      float spatialScale = VicParticleExpressionUtil.evalScaleChannel(exprSpatialScale, bindings);
      float particleScale = globalScaleUnity ? spatialScale : spatialScale * globalScaleMul;
      VicParticleSize.apply(tp.particle(), tp.baseQuadSize, particleScale);
    }

    if (VicParticleAge.usesVicMaxAge((int) bindings.maxAge) && groupT >= bindings.maxAge) {
      dispose();
      return false;
    }
    return true;
  }
}
