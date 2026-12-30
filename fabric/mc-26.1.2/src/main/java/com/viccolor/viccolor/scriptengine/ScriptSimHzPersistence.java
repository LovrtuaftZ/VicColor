// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.function.IntPredicate;

/** 客户端将 {@code simhz save} 写盘逻辑绑定到此（main 模块命令可调用）。 */
public final class ScriptSimHzPersistence {

    private static volatile IntPredicate saveHandler;

    private ScriptSimHzPersistence() {}

    public static void bindSaveHandler(IntPredicate handler) {
        saveHandler = handler;
    }

    public static boolean persistSimHz(int hz) {
        IntPredicate handler = saveHandler;
        return handler != null && handler.test(hz);
    }
}
