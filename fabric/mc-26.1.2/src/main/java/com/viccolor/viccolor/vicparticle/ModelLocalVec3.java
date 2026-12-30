// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** 模型本地 vec3：{@code ~} 表示默认 pivot 分量，{@code ~1} 表示默认 + 偏移，数字表示绝对坐标。 */
public record ModelLocalVec3(
        ModelLocalAxis axisX,
        double valueX,
        ModelLocalAxis axisY,
        double valueY,
        ModelLocalAxis axisZ,
        double valueZ) {

  public static ModelLocalVec3 allDefault() {
    return new ModelLocalVec3(
        ModelLocalAxis.DEFAULT,
        0d,
        ModelLocalAxis.DEFAULT,
        0d,
        ModelLocalAxis.DEFAULT,
        0d);
  }

  public double resolveX(double defaultX) {
    return resolve(defaultX, axisX, valueX);
  }

  public double resolveY(double defaultY) {
    return resolve(defaultY, axisY, valueY);
  }

  public double resolveZ(double defaultZ) {
    return resolve(defaultZ, axisZ, valueZ);
  }

  private static double resolve(double defaultValue, ModelLocalAxis axis, double value) {
    return switch (axis) {
      case DEFAULT -> defaultValue;
      case OFFSET -> defaultValue + value;
      case ABSOLUTE -> value;
    };
  }
}
