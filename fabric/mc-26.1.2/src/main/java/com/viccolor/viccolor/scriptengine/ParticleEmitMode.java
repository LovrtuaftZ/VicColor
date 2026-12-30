// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

/** Python 发射器的粒子更新模式（由首次 emit 结果自动判定）。 */
public enum ParticleEmitMode {
    /** 尚未 emit，渲染边界同步探测。 */
    UNKNOWN,
    /** {@code lifetime=1} 刷新式点阵：每渲染帧同步 emit + in-place 缓冲。 */
    REFRESH,
    /** {@code lifetime>1} 或带物理：仿真步异步 emit + 粒子列表。 */
    SIMULATED
}
