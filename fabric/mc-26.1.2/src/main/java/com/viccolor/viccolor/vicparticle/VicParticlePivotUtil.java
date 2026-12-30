// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;

public final class VicParticlePivotUtil {

  private VicParticlePivotUtil() {}

  public static double[] geometricCenter(List<? extends Point3> points) {
    if (points.isEmpty()) {
      return new double[] {0d, 0d, 0d};
    }
    double minX = Double.POSITIVE_INFINITY;
    double minY = Double.POSITIVE_INFINITY;
    double minZ = Double.POSITIVE_INFINITY;
    double maxX = Double.NEGATIVE_INFINITY;
    double maxY = Double.NEGATIVE_INFINITY;
    double maxZ = Double.NEGATIVE_INFINITY;
    for (Point3 p : points) {
      minX = Math.min(minX, p.x());
      minY = Math.min(minY, p.y());
      minZ = Math.min(minZ, p.z());
      maxX = Math.max(maxX, p.x());
      maxY = Math.max(maxY, p.y());
      maxZ = Math.max(maxZ, p.z());
    }
    return new double[] {
      (minX + maxX) * 0.5d, (minY + maxY) * 0.5d, (minZ + maxZ) * 0.5d
    };
  }

  public static double[] resolvePivot(
          ModelLocalVec3 spec, double defaultX, double defaultY, double defaultZ) {
    return new double[] {
      spec.resolveX(defaultX), spec.resolveY(defaultY), spec.resolveZ(defaultZ)
    };
  }

  public static void writeModelLocalVec3(FriendlyByteBuf buf, ModelLocalVec3 spec) {
    writeAxis(buf, spec.axisX(), spec.valueX());
    writeAxis(buf, spec.axisY(), spec.valueY());
    writeAxis(buf, spec.axisZ(), spec.valueZ());
  }

  public static ModelLocalVec3 readModelLocalVec3(FriendlyByteBuf buf) {
    return new ModelLocalVec3(
        readAxisMode(buf),
        buf.readDouble(),
        readAxisMode(buf),
        buf.readDouble(),
        readAxisMode(buf),
        buf.readDouble());
  }

  private static void writeAxis(FriendlyByteBuf buf, ModelLocalAxis axis, double value) {
    buf.writeByte(axis.ordinal());
    buf.writeDouble(value);
  }

  private static ModelLocalAxis readAxisMode(FriendlyByteBuf buf) {
    return ModelLocalAxis.values()[buf.readByte() & 0xFF];
  }

  public static double[] geometricCenterFromTextSamples(List<VicParticleTextSample> samples) {
    if (samples.isEmpty()) {
      return new double[] {0d, 0d, 0d};
    }
    double minX = Double.POSITIVE_INFINITY;
    double minY = Double.POSITIVE_INFINITY;
    double minZ = Double.POSITIVE_INFINITY;
    double maxX = Double.NEGATIVE_INFINITY;
    double maxY = Double.NEGATIVE_INFINITY;
    double maxZ = Double.NEGATIVE_INFINITY;
    for (VicParticleTextSample sample : samples) {
      minX = Math.min(minX, sample.localX());
      minY = Math.min(minY, sample.localY());
      minZ = Math.min(minZ, sample.localZ());
      maxX = Math.max(maxX, sample.localX());
      maxY = Math.max(maxY, sample.localY());
      maxZ = Math.max(maxZ, sample.localZ());
    }
    return new double[] {
      (minX + maxX) * 0.5d, (minY + maxY) * 0.5d, (minZ + maxZ) * 0.5d
    };
  }

  /** 平移文本采样，使所占空间的几何中心位于局部原点 {@code (0,0,0)}。 */
  public static void recenterTextSamples(List<VicParticleTextSample> samples) {
    if (samples.isEmpty()) {
      return;
    }
    double[] center = geometricCenterFromTextSamples(samples);
    double cx = center[0];
    double cy = center[1];
    double cz = center[2];
    for (int i = 0; i < samples.size(); i++) {
      VicParticleTextSample s = samples.get(i);
      samples.set(
          i,
          new VicParticleTextSample(
              s.localX() - cx,
              s.localY() - cy,
              s.localZ() - cz,
              s.sampleIndex(),
              s.tSample(),
              s.pathProgress()));
    }
  }

  public interface Point3 {
    double x();

    double y();

    double z();
  }
}
