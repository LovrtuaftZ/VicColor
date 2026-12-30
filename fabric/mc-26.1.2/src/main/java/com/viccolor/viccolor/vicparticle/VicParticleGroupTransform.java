// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** 自转 + 公转 + 平移的组级变换参数（运行时角度每 tick 累加）。 */
public final class VicParticleGroupTransform {

  public double selfPivotX;
  public double selfPivotY;
  public double selfPivotZ;
  public double selfRotX;
  public double selfRotY;
  public double selfRotZ;
  public double selfRotSpeedX;
  public double selfRotSpeedY;
  public double selfRotSpeedZ;

  public double orbitPivotX;
  public double orbitPivotY;
  public double orbitPivotZ;
  public double orbitRotX;
  public double orbitRotY;
  public double orbitRotZ;
  public double orbitRotSpeedX;
  public double orbitRotSpeedY;
  public double orbitRotSpeedZ;

  public double wholeScale;
  public double wholeOffsetX;
  public double wholeOffsetY;
  public double wholeOffsetZ;
  public double wholeVelX;
  public double wholeVelY;
  public double wholeVelZ;

  /** 文本平面 yaw（弧度，绕世界 Y）。 */
  public double baseFacingYaw;
  /** 文本平面 tilt（弧度）：绕 yaw 后的局部 X 轴，横向穿过文字，非世界 X 轴。 */
  public double baseFacingPitch;
  /** 已废弃：始终为 {@code null}，保留字段以兼容旧网络包格式。 */
  public java.util.UUID facingEntityId;

  public double wholeOffsetBaseX;
  public double wholeOffsetBaseY;
  public double wholeOffsetBaseZ;
  private double wholeOffsetAnimX;
  private double wholeOffsetAnimY;
  private double wholeOffsetAnimZ;

  public double selfRotBaseX;
  public double selfRotBaseY;
  public double selfRotBaseZ;

  public void initOffsetBases() {
    wholeOffsetBaseX = wholeOffsetX;
    wholeOffsetBaseY = wholeOffsetY;
    wholeOffsetBaseZ = wholeOffsetZ;
    wholeOffsetAnimX = 0d;
    wholeOffsetAnimY = 0d;
    wholeOffsetAnimZ = 0d;
    selfRotBaseX = selfRotX;
    selfRotBaseY = selfRotY;
    selfRotBaseZ = selfRotZ;
  }

  public void tickMotion(
          double speedScale,
          VicParticleCompiledFormula exprWholeOffsetX,
          VicParticleCompiledFormula exprWholeOffsetY,
          VicParticleCompiledFormula exprWholeOffsetZ,
          VicParticleCompiledFormula exprSelfRotX,
          VicParticleCompiledFormula exprSelfRotY,
          VicParticleCompiledFormula exprSelfRotZ,
          VicParticleBindings bindings) {
    updateMotion(speedScale, exprWholeOffsetX, exprWholeOffsetY, exprWholeOffsetZ,
            exprSelfRotX, exprSelfRotY, exprSelfRotZ, bindings, false);
  }

  public void updateMotion(
          double speedScale,
          VicParticleCompiledFormula exprWholeOffsetX,
          VicParticleCompiledFormula exprWholeOffsetY,
          VicParticleCompiledFormula exprWholeOffsetZ,
          VicParticleCompiledFormula exprSelfRotX,
          VicParticleCompiledFormula exprSelfRotY,
          VicParticleCompiledFormula exprSelfRotZ,
          VicParticleBindings bindings,
          boolean initial) {
    if (initial) {
      // Evaluate offsets at t=0, without advancing velocity, spin or orbital phase.
      if (exprWholeOffsetX.usesMotionFormula()) wholeOffsetX = wholeOffsetBaseX + exprWholeOffsetX.evalMotion(bindings);
      if (exprWholeOffsetY.usesMotionFormula()) wholeOffsetY = wholeOffsetBaseY + exprWholeOffsetY.evalMotion(bindings);
      if (exprWholeOffsetZ.usesMotionFormula()) wholeOffsetZ = wholeOffsetBaseZ + exprWholeOffsetZ.evalMotion(bindings);
      if (exprSelfRotX.usesMotionFormula()) selfRotX = selfRotBaseX + exprSelfRotX.evalMotion(bindings);
      if (exprSelfRotY.usesMotionFormula()) selfRotY = selfRotBaseY + exprSelfRotY.evalMotion(bindings);
      if (exprSelfRotZ.usesMotionFormula()) selfRotZ = selfRotBaseZ + exprSelfRotZ.evalMotion(bindings);
      return;
    }
    tickWholeOffsetAxis(
        exprWholeOffsetX, wholeVelX, speedScale, bindings, wholeOffsetBaseX, wholeOffsetAnimX, axis -> {
          wholeOffsetAnimX = axis.anim;
          wholeOffsetX = axis.value;
        });
    tickWholeOffsetAxis(
        exprWholeOffsetY, wholeVelY, speedScale, bindings, wholeOffsetBaseY, wholeOffsetAnimY, axis -> {
          wholeOffsetAnimY = axis.anim;
          wholeOffsetY = axis.value;
        });
    tickWholeOffsetAxis(
        exprWholeOffsetZ, wholeVelZ, speedScale, bindings, wholeOffsetBaseZ, wholeOffsetAnimZ, axis -> {
          wholeOffsetAnimZ = axis.anim;
          wholeOffsetZ = axis.value;
        });
    tickSelfRotAxis(
        exprSelfRotX, selfRotSpeedX, bindings, selfRotBaseX, selfRotX, v -> selfRotX = v);
    tickSelfRotAxis(
        exprSelfRotY, selfRotSpeedY, bindings, selfRotBaseY, selfRotY, v -> selfRotY = v);
    tickSelfRotAxis(
        exprSelfRotZ, selfRotSpeedZ, bindings, selfRotBaseZ, selfRotZ, v -> selfRotZ = v);
    orbitRotX += orbitRotSpeedX;
    orbitRotY += orbitRotSpeedY;
    orbitRotZ += orbitRotSpeedZ;
  }

  private interface SelfRotConsumer {
    void accept(double value);
  }

  private static void tickSelfRotAxis(
          VicParticleCompiledFormula expr,
          double rotSpeed,
          VicParticleBindings bindings,
          double base,
          double current,
          SelfRotConsumer out) {
    if (expr.usesMotionFormula()) {
      out.accept(base + expr.evalMotion(bindings));
    } else {
      out.accept(current + rotSpeed);
    }
  }

  private interface WholeOffsetAxisConsumer {
    void accept(WholeOffsetAxis axis);
  }

  private record WholeOffsetAxis(double anim, double value) {}

  private static void tickWholeOffsetAxis(
          VicParticleCompiledFormula expr,
          double wholeVel,
          double speedScale,
          VicParticleBindings bindings,
          double base,
          double anim,
          WholeOffsetAxisConsumer out) {
    if (expr.usesMotionFormula()) {
      out.accept(new WholeOffsetAxis(anim, base + expr.evalMotion(bindings)));
    } else {
      double nextAnim = anim + wholeVel * speedScale;
      out.accept(new WholeOffsetAxis(nextAnim, base + nextAnim));
    }
  }

  public void bindTo(VicParticleBindings bindings) {
    bindings.selfPivotX = selfPivotX;
    bindings.selfPivotY = selfPivotY;
    bindings.selfPivotZ = selfPivotZ;
    bindings.selfRotX = selfRotX;
    bindings.selfRotY = selfRotY;
    bindings.selfRotZ = selfRotZ;
    bindings.selfRotSpeedX = selfRotSpeedX;
    bindings.selfRotSpeedY = selfRotSpeedY;
    bindings.selfRotSpeedZ = selfRotSpeedZ;
    bindings.orbitPivotX = orbitPivotX;
    bindings.orbitPivotY = orbitPivotY;
    bindings.orbitPivotZ = orbitPivotZ;
    bindings.orbitRotX = orbitRotX;
    bindings.orbitRotY = orbitRotY;
    bindings.orbitRotZ = orbitRotZ;
    bindings.orbitRotSpeedX = orbitRotSpeedX;
    bindings.orbitRotSpeedY = orbitRotSpeedY;
    bindings.orbitRotSpeedZ = orbitRotSpeedZ;
    bindings.wholeScale = wholeScale;
    bindings.wholeOffsetX = wholeOffsetX;
    bindings.wholeOffsetY = wholeOffsetY;
    bindings.wholeOffsetZ = wholeOffsetZ;
    bindings.wholeVelX = wholeVelX;
    bindings.wholeVelY = wholeVelY;
    bindings.wholeVelZ = wholeVelZ;

    // 公式兼容旧名
    bindings.rotCenterX = selfPivotX;
    bindings.rotCenterY = selfPivotY;
    bindings.rotCenterZ = selfPivotZ;
    bindings.wholeRotX = selfRotX;
    bindings.wholeRotY = selfRotY;
    bindings.wholeRotZ = selfRotZ;
    bindings.rotSpeedX = selfRotSpeedX;
    bindings.rotSpeedY = selfRotSpeedY;
    bindings.rotSpeedZ = selfRotSpeedZ;
  }
}
