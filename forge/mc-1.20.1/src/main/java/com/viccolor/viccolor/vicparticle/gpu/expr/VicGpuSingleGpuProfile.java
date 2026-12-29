package com.viccolor.viccolor.vicparticle.gpu.expr;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 单粒子 GPU 模拟配置：字面量固定程序或表达式编译程序。 */
@OnlyIn(Dist.CLIENT)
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
