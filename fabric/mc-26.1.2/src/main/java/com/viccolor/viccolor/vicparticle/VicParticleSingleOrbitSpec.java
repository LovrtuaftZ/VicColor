// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import net.minecraft.network.FriendlyByteBuf;

/** single 模式公转 + 整体平移（无自转）。 */
public record VicParticleSingleOrbitSpec(
        ModelLocalVec3 orbitPivotSpec,
        double orbitRotX,
        double orbitRotY,
        double orbitRotZ,
        double orbitRotSpeedX,
        double orbitRotSpeedY,
        double orbitRotSpeedZ,
        double wholeOffsetX,
        double wholeOffsetY,
        double wholeOffsetZ,
        double wholeVelX,
        double wholeVelY,
        double wholeVelZ) {

  public void write(FriendlyByteBuf buf) {
    VicParticlePivotUtil.writeModelLocalVec3(buf, orbitPivotSpec);
    buf.writeDouble(orbitRotX);
    buf.writeDouble(orbitRotY);
    buf.writeDouble(orbitRotZ);
    buf.writeDouble(orbitRotSpeedX);
    buf.writeDouble(orbitRotSpeedY);
    buf.writeDouble(orbitRotSpeedZ);
    buf.writeDouble(wholeOffsetX);
    buf.writeDouble(wholeOffsetY);
    buf.writeDouble(wholeOffsetZ);
    buf.writeDouble(wholeVelX);
    buf.writeDouble(wholeVelY);
    buf.writeDouble(wholeVelZ);
  }

  public static VicParticleSingleOrbitSpec read(FriendlyByteBuf buf) {
    return new VicParticleSingleOrbitSpec(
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
        buf.readDouble());
  }

  public double[] resolveOrbitPivot(double defaultX, double defaultY, double defaultZ) {
    return VicParticlePivotUtil.resolvePivot(orbitPivotSpec, defaultX, defaultY, defaultZ);
  }
}
