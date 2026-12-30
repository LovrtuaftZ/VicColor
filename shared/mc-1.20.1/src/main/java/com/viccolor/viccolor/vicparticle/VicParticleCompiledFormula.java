// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.Optional;
import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;

/**
 * 预编译公式：纯数字字面量在 spawn 时折叠；运行时仅对含变量的表达式做 exp4j 求值。
 */
public final class VicParticleCompiledFormula {

    final Optional<Expression> expression;
    private final Double literal;
    private final String rawSource;
    /** 非空非字面量公式且 exp4j 编译失败时为 true。 */
    public final boolean compileFailed;

    private VicParticleCompiledFormula(
            Optional<Expression> expression, Double literal, String rawSource, boolean compileFailed) {
        this.expression = expression;
        this.literal = literal;
        this.rawSource = rawSource;
        this.compileFailed = compileFailed;
    }

    public static VicParticleCompiledFormula compileMotion(String raw) {
        return compile(raw, 0d, true);
    }

    public static VicParticleCompiledFormula compileColor(String raw) {
        return compile(raw, 1d, true);
    }

    private static VicParticleCompiledFormula compile(String raw, double defaultValue, boolean allowLiteral) {
        if (raw == null) {
            return new VicParticleCompiledFormula(Optional.empty(), defaultValue, null, false);
        }
        String s = raw.trim();
        if (s.isEmpty() || "-".equals(s) || "_".equals(s)) {
            return new VicParticleCompiledFormula(Optional.empty(), defaultValue, s, false);
        }
        if (allowLiteral) {
            Optional<Double> lit = tryParseLiteral(s);
            if (lit.isPresent()) {
                return new VicParticleCompiledFormula(Optional.empty(), lit.get(), s, false);
            }
        }
        Optional<Expression> built = VicParticleExpressionUtil.buildExpression(s);
        if (built.isPresent()) {
            return new VicParticleCompiledFormula(built, null, s, false);
        }
        return new VicParticleCompiledFormula(Optional.empty(), defaultValue, s, true);
    }

    private static Optional<Double> tryParseLiteral(String s) {
        try {
            return Optional.of(Double.parseDouble(s));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /** 运动缺省 0；颜色缺省 1。 */
    public boolean isDefaultChannel() {
        return expression.isEmpty() && literal != null;
    }

    /** 是否使用用户给出的整体平移公式（非 {@code -}/{@code _} 缺省）。 */
    public boolean usesMotionFormula() {
        return expression.isPresent() || (literal != null && !isDefaultChannel());
    }

    /** global 四通道均为缺省 1.0、无变量表达式。 */
    public boolean isUnityDefault() {
        return expression.isEmpty() && literal != null && Math.abs(literal - 1d) < 1e-12;
    }

    /** 无 exp4j 变量、字面量或缺省通道（GPU Compute 可用）。 */
    public boolean isLiteralOnlyChannel() {
        return !compileFailed && expression.isEmpty();
    }

    /** 原始公式文本（GPU 编译签名用）。 */
    public String gpuSourceRaw() {
        return rawSource;
    }

    /** 字面量/缺省通道的数值（运动缺省 0、颜色缺省 1）。 */
    public double literalValueForGpu(boolean colorChannel) {
        if (literal != null) {
            return literal;
        }
        return colorChannel ? 1d : 0d;
    }

    public boolean hasExpression() {
        return expression.isPresent();
    }

    public double evalMotion(VicParticleBindings bindings) {
        if (literal != null) {
            return literal;
        }
        return expression.map(ex -> VicParticleExpressionUtil.eval(ex, bindings)).orElse(0d);
    }

    public float evalColorChannel(VicParticleBindings bindings) {
        double value;
        if (literal != null) {
            value = literal;
        } else {
            value = expression.map(ex -> VicParticleExpressionUtil.eval(ex, bindings)).orElse(1d);
        }
        return clamp01(value);
    }

    /** 尺寸倍率：缺省 1，不 clamp 到 0~1（由 {@link VicParticleSize} 限制最终 quadSize）。 */
    public float evalScaleChannel(VicParticleBindings bindings) {
        double value;
        if (literal != null) {
            value = literal;
        } else {
            value = expression.map(ex -> VicParticleExpressionUtil.eval(ex, bindings)).orElse(1d);
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 1f;
        }
        return (float) value;
    }

    private static float clamp01(double value) {
        if (value < 0d) {
            return 0f;
        }
        if (value > 1d) {
            return 1f;
        }
        return (float) value;
    }
}
