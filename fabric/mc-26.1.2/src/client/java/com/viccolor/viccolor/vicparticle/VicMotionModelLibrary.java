// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.Locale;

/**
 * P5-7 / P7-8：固定运动模型库。Single spawn 可在 motion X 通道写 {@code @motion:*}
 * 选用预设，替代任意公式高频 tick；走 GPU literal compute。
 */
public final class VicMotionModelLibrary {

    public static final String TOKEN_ORBIT_Y = "@motion:orbit_y";
    public static final String TOKEN_LINEAR_DRIFT = "@motion:linear_drift";
    public static final String TOKEN_SPIRAL_XY = "@motion:spiral_xy";

    public record SinglePresetResolution(
            VicParticleCompiledFormula motionX,
            VicParticleCompiledFormula motionY,
            VicParticleCompiledFormula motionZ,
            VicParticleSingleOrbitSpec orbitSpec) {}

    private VicMotionModelLibrary() {}

    public static SinglePresetResolution tryResolveSingle(
            String exprCurrentX,
            String exprCurrentY,
            String exprCurrentZ,
            double originX,
            double originY,
            double originZ,
            double startX,
            double startY,
            double startZ,
            double speedScale,
            VicParticleSingleOrbitSpec userOrbit) {
        String token = normalizeToken(exprCurrentX);
        if (token == null) {
            return null;
        }
        return switch (token) {
            case TOKEN_ORBIT_Y -> resolveOrbitY(speedScale, userOrbit);
            case TOKEN_LINEAR_DRIFT -> resolveLinearDrift(speedScale, userOrbit);
            case TOKEN_SPIRAL_XY -> resolveSpiralXy(speedScale, userOrbit);
            default -> null;
        };
    }

    public static boolean isGpuEligiblePreset(String exprCurrentX) {
        String token = normalizeToken(exprCurrentX);
        return TOKEN_ORBIT_Y.equals(token)
                || TOKEN_LINEAR_DRIFT.equals(token)
                || TOKEN_SPIRAL_XY.equals(token);
    }

    private static String normalizeToken(String exprCurrentX) {
        if (exprCurrentX == null) {
            return null;
        }
        String trimmed = exprCurrentX.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return null;
        }
        if (TOKEN_ORBIT_Y.equals(trimmed)
                || TOKEN_LINEAR_DRIFT.equals(trimmed)
                || TOKEN_SPIRAL_XY.equals(trimmed)) {
            return trimmed;
        }
        return null;
    }

    private static SinglePresetResolution resolveOrbitY(
            double speedScale, VicParticleSingleOrbitSpec userOrbit) {
        // 公式通道语义为「世界坐标」；tick 内会减 origin 得局部偏移，不可写局部偏移字面量。
        VicParticleCompiledFormula mx = VicParticleFormulaCache.motion("startX");
        VicParticleCompiledFormula my = VicParticleFormulaCache.motion("startY");
        VicParticleCompiledFormula mz = VicParticleFormulaCache.motion("startZ");

        // orbitRotSpeed* 单位为 rad/tick（20Hz）。1.0 rad/tick ≈ 6 步/圈 → 肉眼像六边形。
        double speedY =
                userOrbit.orbitRotSpeedY() != 0.0
                        ? userOrbit.orbitRotSpeedY()
                        : Math.max(0.01, speedScale * 0.05);
        VicParticleSingleOrbitSpec orbit =
                new VicParticleSingleOrbitSpec(
                        userOrbit.orbitPivotSpec(),
                        userOrbit.orbitRotX(),
                        userOrbit.orbitRotY(),
                        userOrbit.orbitRotZ(),
                        userOrbit.orbitRotSpeedX(),
                        speedY,
                        userOrbit.orbitRotSpeedZ(),
                        userOrbit.wholeOffsetX(),
                        userOrbit.wholeOffsetY(),
                        userOrbit.wholeOffsetZ(),
                        userOrbit.wholeVelX(),
                        userOrbit.wholeVelY(),
                        userOrbit.wholeVelZ());
        return new SinglePresetResolution(mx, my, mz, orbit);
    }

    private static SinglePresetResolution resolveLinearDrift(
            double speedScale, VicParticleSingleOrbitSpec userOrbit) {
        double vx = userOrbit.wholeVelX();
        double vy = userOrbit.wholeVelY();
        double vz = userOrbit.wholeVelZ();
        if (vx == 0.0 && vy == 0.0 && vz == 0.0) {
            vy = Math.max(0.01, speedScale * 0.05);
        }
        // 固定起点 + wholeVel 平移（与 SingleParticle.tick 一致；避免非法变量 t）。
        VicParticleCompiledFormula mx = VicParticleFormulaCache.motion("startX");
        VicParticleCompiledFormula my = VicParticleFormulaCache.motion("startY");
        VicParticleCompiledFormula mz = VicParticleFormulaCache.motion("startZ");
        VicParticleSingleOrbitSpec orbit =
                new VicParticleSingleOrbitSpec(
                        userOrbit.orbitPivotSpec(),
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        userOrbit.wholeOffsetX(),
                        userOrbit.wholeOffsetY(),
                        userOrbit.wholeOffsetZ(),
                        vx,
                        vy,
                        vz);
        return new SinglePresetResolution(mx, my, mz, orbit);
    }

    /** XY 平面绕 Z 公转 + 默认缓慢 +Y 上浮（螺旋/ helix 观感）。 */
    private static SinglePresetResolution resolveSpiralXy(
            double speedScale, VicParticleSingleOrbitSpec userOrbit) {
        VicParticleCompiledFormula mx = VicParticleFormulaCache.motion("startX");
        VicParticleCompiledFormula my = VicParticleFormulaCache.motion("startY");
        VicParticleCompiledFormula mz = VicParticleFormulaCache.motion("startZ");

        double speedZ =
                userOrbit.orbitRotSpeedZ() != 0.0
                        ? userOrbit.orbitRotSpeedZ()
                        : Math.max(0.01, speedScale * 0.05);
        double vx = userOrbit.wholeVelX();
        double vy = userOrbit.wholeVelY();
        double vz = userOrbit.wholeVelZ();
        if (vx == 0.0 && vy == 0.0 && vz == 0.0) {
            vy = Math.max(0.01, speedScale * 0.02);
        }
        VicParticleSingleOrbitSpec orbit =
                new VicParticleSingleOrbitSpec(
                        userOrbit.orbitPivotSpec(),
                        userOrbit.orbitRotX(),
                        userOrbit.orbitRotY(),
                        userOrbit.orbitRotZ(),
                        userOrbit.orbitRotSpeedX(),
                        0,
                        speedZ,
                        userOrbit.wholeOffsetX(),
                        userOrbit.wholeOffsetY(),
                        userOrbit.wholeOffsetZ(),
                        vx,
                        vy,
                        vz);
        return new SinglePresetResolution(mx, my, mz, orbit);
    }
}
