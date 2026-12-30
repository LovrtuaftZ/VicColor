// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import net.minecraft.network.FriendlyByteBuf;

/** 自转/公转参数 + 模型本地 pivot 规格（客户端生成时再解析默认 pivot）。 */
public record VicParticleTransformSpec(
        ModelLocalVec3 selfPivotSpec,
        double selfRotX,
        double selfRotY,
        double selfRotZ,
        double selfRotSpeedX,
        double selfRotSpeedY,
        double selfRotSpeedZ,
        ModelLocalVec3 orbitPivotSpec,
        double orbitRotX,
        double orbitRotY,
        double orbitRotZ,
        double orbitRotSpeedX,
        double orbitRotSpeedY,
        double orbitRotSpeedZ,
        double wholeScale,
        double wholeOffsetX,
        double wholeOffsetY,
        double wholeOffsetZ,
        double wholeVelX,
        double wholeVelY,
        double wholeVelZ) {

  public void write(FriendlyByteBuf buf) {
    VicParticlePivotUtil.writeModelLocalVec3(buf, selfPivotSpec);
    buf.writeDouble(selfRotX);
    buf.writeDouble(selfRotY);
    buf.writeDouble(selfRotZ);
    buf.writeDouble(selfRotSpeedX);
    buf.writeDouble(selfRotSpeedY);
    buf.writeDouble(selfRotSpeedZ);
    VicParticlePivotUtil.writeModelLocalVec3(buf, orbitPivotSpec);
    buf.writeDouble(orbitRotX);
    buf.writeDouble(orbitRotY);
    buf.writeDouble(orbitRotZ);
    buf.writeDouble(orbitRotSpeedX);
    buf.writeDouble(orbitRotSpeedY);
    buf.writeDouble(orbitRotSpeedZ);
    buf.writeDouble(wholeScale);
    buf.writeDouble(wholeOffsetX);
    buf.writeDouble(wholeOffsetY);
    buf.writeDouble(wholeOffsetZ);
    buf.writeDouble(wholeVelX);
    buf.writeDouble(wholeVelY);
    buf.writeDouble(wholeVelZ);
  }

  public static VicParticleTransformSpec read(FriendlyByteBuf buf) {
    return new VicParticleTransformSpec(
        VicParticlePivotUtil.readModelLocalVec3(buf),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        VicParticlePivotUtil.readModelLocalVec3(buf),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble(),
        buf.readDouble());
  }

  public VicParticleGroupTransform resolve(double[] selfDefaultPivot, double[] orbitDefaultPivot) {
    VicParticleGroupTransform t = new VicParticleGroupTransform();
    double[] selfPivot =
        VicParticlePivotUtil.resolvePivot(
            selfPivotSpec, selfDefaultPivot[0], selfDefaultPivot[1], selfDefaultPivot[2]);
    double[] orbitPivot =
        VicParticlePivotUtil.resolvePivot(
            orbitPivotSpec, orbitDefaultPivot[0], orbitDefaultPivot[1], orbitDefaultPivot[2]);
    t.selfPivotX = selfPivot[0];
    t.selfPivotY = selfPivot[1];
    t.selfPivotZ = selfPivot[2];
    t.selfRotX = selfRotX;
    t.selfRotY = selfRotY;
    t.selfRotZ = selfRotZ;
    t.selfRotSpeedX = selfRotSpeedX;
    t.selfRotSpeedY = selfRotSpeedY;
    t.selfRotSpeedZ = selfRotSpeedZ;
    t.orbitPivotX = orbitPivot[0];
    t.orbitPivotY = orbitPivot[1];
    t.orbitPivotZ = orbitPivot[2];
    t.orbitRotX = orbitRotX;
    t.orbitRotY = orbitRotY;
    t.orbitRotZ = orbitRotZ;
    t.orbitRotSpeedX = orbitRotSpeedX;
    t.orbitRotSpeedY = orbitRotSpeedY;
    t.orbitRotSpeedZ = orbitRotSpeedZ;
    t.wholeScale = wholeScale;
    t.wholeOffsetX = wholeOffsetX;
    t.wholeOffsetY = wholeOffsetY;
    t.wholeOffsetZ = wholeOffsetZ;
    t.wholeVelX = wholeVelX;
    t.wholeVelY = wholeVelY;
    t.wholeVelZ = wholeVelZ;
    t.initOffsetBases();
    return t;
  }
}
