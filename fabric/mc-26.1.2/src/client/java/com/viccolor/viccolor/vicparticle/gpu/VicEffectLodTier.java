// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

/** P5-3 / P3-5：特效活动档（距离 + 可选发射器视锥）。 */
public enum VicEffectLodTier {
    /** 距离 ≤ D₁ 且可见：draw + sim */
    ACTIVE,
    /** D₁ < 距离 ≤ D₂，或屏外：仅 sim（停 draw） */
    SIM_ONLY,
    /** 距离 > D₂：停 sim + draw */
    FROZEN
}
