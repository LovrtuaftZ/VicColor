// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu.expr;

import java.util.Set;

/** single 粒子 GPU 公式允许使用的变量（exp4j 子集）。 */
public final class VicGpuSingleParticleVariables {

    private static final Set<String> ALLOWED =
            Set.of(
                    "worldTick",
                    "originX",
                    "originY",
                    "originZ",
                    "particleType",
                    "maxAge",
                    "speedScale",
                    "localT",
                    "startX",
                    "startY",
                    "startZ",
                    "currentX",
                    "currentY",
                    "currentZ",
                    "orbitPivotX",
                    "orbitPivotY",
                    "orbitPivotZ",
                    "orbitRotX",
                    "orbitRotY",
                    "orbitRotZ",
                    "orbitRotSpeedX",
                    "orbitRotSpeedY",
                    "orbitRotSpeedZ",
                    "wholeOffsetX",
                    "wholeOffsetY",
                    "wholeOffsetZ",
                    "wholeVelX",
                    "wholeVelY",
                    "wholeVelZ",
                    "colorR",
                    "colorG",
                    "colorB",
                    "colorA",
                    "particleScale");

    private VicGpuSingleParticleVariables() {}

    public static boolean isAllowed(String name) {
        return ALLOWED.contains(name);
    }

    /**
     * 将变量名映射为 GLSL 表达式（基于 {@code ParticleRecord} {@code r}、{@code nextAge}、uniform）。
     */
    public static String glslAccessor(String name) {
        return switch (name) {
            case "worldTick" -> "uWorldTick";
            case "originX" -> "r.origin.x";
            case "originY" -> "r.origin.y";
            case "originZ" -> "r.origin.z";
            case "particleType" -> "r.particleType";
            case "maxAge" -> "r.maxAge";
            case "speedScale" -> "r.speedScale";
            case "localT" -> "nextAge";
            case "startX" -> "r.startPos.x";
            case "startY" -> "r.startPos.y";
            case "startZ" -> "r.startPos.z";
            case "currentX" -> "r.worldPos.x";
            case "currentY" -> "r.worldPos.y";
            case "currentZ" -> "r.worldPos.z";
            case "orbitPivotX" -> "r.orbitPivot.x";
            case "orbitPivotY" -> "r.orbitPivot.y";
            case "orbitPivotZ" -> "r.orbitPivot.z";
            case "orbitRotX" -> "r.orbitRot.x";
            case "orbitRotY" -> "r.orbitRot.y";
            case "orbitRotZ" -> "r.orbitRot.z";
            case "orbitRotSpeedX" -> "r.orbitRotSpeed.x";
            case "orbitRotSpeedY" -> "r.orbitRotSpeed.y";
            case "orbitRotSpeedZ" -> "r.orbitRotSpeed.z";
            case "wholeOffsetX" -> "r.wholeOffset.x";
            case "wholeOffsetY" -> "r.wholeOffset.y";
            case "wholeOffsetZ" -> "r.wholeOffset.z";
            case "wholeVelX" -> "r.wholeVel.x";
            case "wholeVelY" -> "r.wholeVel.y";
            case "wholeVelZ" -> "r.wholeVel.z";
            case "colorR" -> "r.colorConst.r";
            case "colorG" -> "r.colorConst.g";
            case "colorB" -> "r.colorConst.b";
            case "colorA" -> "r.colorConst.a";
            case "particleScale" -> "r.scaleConst";
            default -> throw new IllegalArgumentException("unknown variable: " + name);
        };
    }
}
