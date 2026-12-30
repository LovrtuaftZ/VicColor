// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.Locale;
import java.util.Map;

/** Refresh 点阵特效的 Y 轴角速度（rad/s）；点模板由 Python 首帧提供。 */
public final class RefreshEffectRegistry {

    private static final Map<String, Double> SPIN_Y_RAD_PER_SEC =
            Map.of(
                    "sphere3", 0.4,
                    "perfect_sphere", 0.5,
                    "perfect_sphere2", 0.5);

    /** 视为近零速度、适合整帧替换的阈值（与 .py 中微小漂移 vy≈0.01 兼容）。 */
    private static final double STATIC_VELOCITY_EPS = 0.02;

    /** 大批量静态点阵判定下限。 */
    private static final int BULK_STATIC_MIN_COUNT = 16;

    private RefreshEffectRegistry() {}

    /** 未注册时返回 {@code 0}（无自转）。 */
    public static double spinYRadPerSec(String effectId) {
        if (effectId == null || effectId.isBlank()) {
            return 0.0;
        }
        Double spin =
                SPIN_Y_RAD_PER_SEC.get(
                        ScriptEffectPaths.normalizeId(effectId).toLowerCase(Locale.ROOT));
        return spin != null ? spin : 0.0;
    }

    public static boolean isRegisteredRefreshEffect(String effectId) {
        if (effectId == null || effectId.isBlank()) {
            return false;
        }
        return SPIN_Y_RAD_PER_SEC.containsKey(
                ScriptEffectPaths.normalizeId(effectId).toLowerCase(Locale.ROOT));
    }

    /** 大批量、近零速度的整帧点阵（如 fibonacci 球），适合 Refresh 或整帧替换 Simulated。 */
    public static boolean isBulkStaticPattern(java.util.List<ParticleSpawnCommand> spawns) {
        if (spawns.size() < BULK_STATIC_MIN_COUNT) {
            return false;
        }
        for (ParticleSpawnCommand command : spawns) {
            if (Math.abs(command.vx) > STATIC_VELOCITY_EPS
                    || Math.abs(command.vy) > STATIC_VELOCITY_EPS
                    || Math.abs(command.vz) > STATIC_VELOCITY_EPS) {
                return false;
            }
        }
        return true;
    }
}
