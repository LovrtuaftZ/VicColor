// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu.expr;

import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;

/** 将单通道 {@link VicParticleCompiledFormula} 编译为 GLSL 子表达式。 */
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
