// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/**
 * 形状/文字变换：缩放 → 自转（绕 selfPivot）→ 公转（绕 orbitPivot）→ origin + wholeOffset。
 * 欧拉角顺序：Rz → Ry → Rx。
 */
public final class VicParticleTransform {

  private VicParticleTransform() {}

  public static void computeFinalWorldPosition(
          double shapeX,
          double shapeY,
          double shapeZ,
          VicParticleGroupTransform transform,
          double originX,
          double originY,
          double originZ,
          double[] out) {
    applyTransform(shapeX, shapeY, shapeZ, transform, originX, originY, originZ, false, out);
  }

  /** 文本：先按平面朝向旋转局部坐标，再套用组级变换。 */
  public static void computeTextFinalWorldPosition(
          double shapeX,
          double shapeY,
          double shapeZ,
          VicParticleGroupTransform transform,
          double originX,
          double originY,
          double originZ,
          double[] out) {
    applyTransform(shapeX, shapeY, shapeZ, transform, originX, originY, originZ, true, out);
  }

  private static void applyTransform(
          double shapeX,
          double shapeY,
          double shapeZ,
          VicParticleGroupTransform transform,
          double originX,
          double originY,
          double originZ,
          boolean textFacing,
          double[] out) {
    double lx = shapeX;
    double ly = shapeY;
    double lz = shapeZ;
    if (textFacing && hasTextFacing(transform)) {
      VicParticleTextFacing.rotatePlane(
          lx, ly, lz, transform.baseFacingYaw, transform.baseFacingPitch, out);
      lx = out[0];
      ly = out[1];
      lz = out[2];
    }

    double sx = lx * transform.wholeScale;
    double sy = ly * transform.wholeScale;
    double sz = lz * transform.wholeScale;

    double px = sx - transform.selfPivotX;
    double py = sy - transform.selfPivotY;
    double pz = sz - transform.selfPivotZ;
    rotateEuler(
        px,
        py,
        pz,
        transform.selfRotX,
        transform.selfRotY,
        transform.selfRotZ,
        out);
    double afterSelfX = out[0] + transform.selfPivotX;
    double afterSelfY = out[1] + transform.selfPivotY;
    double afterSelfZ = out[2] + transform.selfPivotZ;

    px = afterSelfX - transform.orbitPivotX;
    py = afterSelfY - transform.orbitPivotY;
    pz = afterSelfZ - transform.orbitPivotZ;
    rotateEuler(
        px,
        py,
        pz,
        transform.orbitRotX,
        transform.orbitRotY,
        transform.orbitRotZ,
        out);
    double afterOrbitX = out[0] + transform.orbitPivotX;
    double afterOrbitY = out[1] + transform.orbitPivotY;
    double afterOrbitZ = out[2] + transform.orbitPivotZ;

    out[0] = originX + afterOrbitX + transform.wholeOffsetX;
    out[1] = originY + afterOrbitY + transform.wholeOffsetY;
    out[2] = originZ + afterOrbitZ + transform.wholeOffsetZ;
  }

  private static boolean hasTextFacing(VicParticleGroupTransform transform) {
    return transform.baseFacingYaw != 0d || transform.baseFacingPitch != 0d;
  }

  /** single：公式得到 origin 相对坐标后做公转 + 整体平移。 */
  public static void computeSingleWorldPosition(
          double localX,
          double localY,
          double localZ,
          double orbitPivotX,
          double orbitPivotY,
          double orbitPivotZ,
          double orbitRotX,
          double orbitRotY,
          double orbitRotZ,
          double wholeOffsetX,
          double wholeOffsetY,
          double wholeOffsetZ,
          double originX,
          double originY,
          double originZ,
          double[] out) {
    double px = localX - orbitPivotX;
    double py = localY - orbitPivotY;
    double pz = localZ - orbitPivotZ;
    rotateEuler(px, py, pz, orbitRotX, orbitRotY, orbitRotZ, out);
    out[0] = originX + out[0] + orbitPivotX + wholeOffsetX;
    out[1] = originY + out[1] + orbitPivotY + wholeOffsetY;
    out[2] = originZ + out[2] + orbitPivotZ + wholeOffsetZ;
  }

  private static void rotateEuler(
          double px,
          double py,
          double pz,
          double rotX,
          double rotY,
          double rotZ,
          double[] out) {
    double cosZ = Math.cos(rotZ);
    double sinZ = Math.sin(rotZ);
    double x1 = cosZ * px - sinZ * py;
    double y1 = sinZ * px + cosZ * py;
    double z1 = pz;

    double cosY = Math.cos(rotY);
    double sinY = Math.sin(rotY);
    double x2 = cosY * x1 - sinY * z1;
    double y2 = y1;
    double z2 = sinY * x1 + cosY * z1;

    double cosX = Math.cos(rotX);
    double sinX = Math.sin(rotX);
    out[0] = x2;
    out[1] = cosX * y2 - sinX * z2;
    out[2] = sinX * y2 + cosX * z2;
  }
}
