package com.viccolor.viccolor.vicparticle.gpu.expr;

import java.util.Optional;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 单条公式编译为 GLSL 的结果。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuExprCompileResult {

    private final boolean success;
    private final String glslExpression;
    private final String failureReason;

    private VicGpuExprCompileResult(boolean success, String glslExpression, String failureReason) {
        this.success = success;
        this.glslExpression = glslExpression;
        this.failureReason = failureReason;
    }

    public static VicGpuExprCompileResult ok(String glsl) {
        return new VicGpuExprCompileResult(true, glsl, null);
    }

    public static VicGpuExprCompileResult fail(String reason) {
        return new VicGpuExprCompileResult(false, null, reason);
    }

    public boolean isSuccess() {
        return success;
    }

    public String glslExpression() {
        return glslExpression;
    }

    public String failureReason() {
        return failureReason;
    }

    public Optional<String> glslOptional() {
        return success ? Optional.of(glslExpression) : Optional.empty();
    }
}
