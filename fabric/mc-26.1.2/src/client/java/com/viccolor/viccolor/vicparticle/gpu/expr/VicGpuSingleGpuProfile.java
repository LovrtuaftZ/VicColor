// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu.expr;


/** 单粒子 GPU 模拟配置：字面量固定程序或表达式编译程序。 */
public final class VicGpuSingleGpuProfile {

    public static final int LITERAL_PROGRAM_ID = 0;

    private final int programId;
    private final boolean exprMode;

    public VicGpuSingleGpuProfile(int programId, boolean exprMode) {
        this.programId = programId;
        this.exprMode = exprMode;
    }

    public int programId() {
        return programId;
    }

    public boolean exprMode() {
        return exprMode;
    }
}
