// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

/** VicColor Script Engine 生命周期状态。 */
public enum ScriptEngineState {
    /** 未启动（进世界前或已 shutdown）。 */
    IDLE,
    /** 后台正在预热 GraalPy 运行时。 */
    WARMING_UP,
    /** 运行时就绪；特效在 worker 线程按需编译，emit 在 worker 执行。 */
    READY,
    /** 正在热重载全部脚本。 */
    RELOADING,
    /** 初始化失败，Python 特效不可用。 */
    FAILED
}
