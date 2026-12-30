// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/**
 * 文本平面朝向：指令执行时确定的固定 yaw / tilt（弧度）。
 *
 * <p>{@code facingPitch} 参数语义为 tilt：先绕世界 Y（yaw），再绕 yaw 后的局部 X 轴旋转；
 * 局部 X 轴位于文字平面内、横向穿过文字，随 yaw 一同转动，而非绕世界 X 轴。
 */
public final class VicParticleTextFacing {

    private VicParticleTextFacing() {}

    public record Spec(double yawRad, double pitchRad) {
        /** {@code pitchRad} 为局部横向 tilt，见类说明。 */
        public boolean isActive() {
            return yawRad != 0d || pitchRad != 0d;
        }
    }

    public static void initTransform(VicParticleGroupTransform transform, Spec spec) {
        transform.facingEntityId = null;
        transform.baseFacingYaw = spec.yawRad();
        transform.baseFacingPitch = spec.pitchRad();
    }

    /**
     * 从局部文本平面坐标 {@code (x,y,z)} 旋转到世界偏移。
     * 顺序：绕局部 X 的 tilt → 绕世界 Y 的 yaw（等价于内禀 Y→X'）。
     */
    public static void rotatePlane(double x, double y, double z, double yaw, double pitch, double[] out) {
        double cosT = Math.cos(pitch);
        double sinT = Math.sin(pitch);
        double lx = x;
        double ly = cosT * y - sinT * z;
        double lz = sinT * y + cosT * z;

        double cosY = Math.cos(yaw);
        double sinY = Math.sin(yaw);
        out[0] = cosY * lx + sinY * lz;
        out[1] = ly;
        out[2] = -sinY * lx + cosY * lz;
    }

    /**
     * 计算文本平面朝向：默认平面法线为 +Z，执行 {@link #rotatePlane} 后法线指向 {@code to}。
     * 返回 {@code [yaw, tilt]}（弧度），与 {@code facingYaw}/{@code facingPitch} 参数一致。
     */
    public static double[] lookAt(
            double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        if (horiz < 1.0e-6) {
            return new double[] {0d, dy > 0d ? -Math.PI * 0.5d : Math.PI * 0.5d};
        }
        double yaw = Math.atan2(dx, dz);
        double tilt = Math.atan2(-dy, horiz);
        return new double[] {yaw, tilt};
    }
}
