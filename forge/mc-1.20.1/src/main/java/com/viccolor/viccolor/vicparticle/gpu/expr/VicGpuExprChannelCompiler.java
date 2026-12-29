package com.viccolor.viccolor.vicparticle.gpu.expr;

import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 将单通道 {@link VicParticleCompiledFormula} 编译为 GLSL 子表达式。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuExprChannelCompiler {

    private VicGpuExprChannelCompiler() {}

    public static VicGpuExprCompileResult compileChannel(
            VicParticleCompiledFormula formula, boolean colorChannel) {
        if (formula.compileFailed) {
            return VicGpuExprCompileResult.fail("exp4j compile failed on CPU");
        }
        if (formula.isLiteralOnlyChannel()) {
            double value = formula.literalValueForGpu(colorChannel);
            return VicGpuExprCompileResult.ok(formatLiteral(value));
        }
        if (!formula.hasExpression()) {
            return VicGpuExprCompileResult.fail("no expression");
        }
        return VicGpuExpressionParser.compile(formula.gpuSourceRaw());
    }

    private static String formatLiteral(double value) {
        if (value == (long) value) {
            return Long.toString((long) value) + ".0";
        }
        return Double.toString(value);
    }
}
