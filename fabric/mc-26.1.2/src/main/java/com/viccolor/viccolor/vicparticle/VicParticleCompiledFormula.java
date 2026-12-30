// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;

/**
 * 预编译公式：纯数字字面量在 spawn 时折叠；运行时仅对含变量的表达式做 exp4j 求值。
 */
public final class VicParticleCompiledFormula {

    // exp4j mutations must never cross worker threads. Retain only a bounded set per worker.
    private static final ThreadLocal<Map<Expression, Expression>> WORKER_EXPRESSIONS =
            ThreadLocal.withInitial(() -> new LinkedHashMap<>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Expression, Expression> entry) {
                    return size() > 32;
                }
            });
    private static final Set<String> SAMPLE_INPUTS = Set.of(
            "t_sample", "sampleIndex", "sampleRate", "sampleStart", "sampleEnd", "sampleStep");
    private final Expression template;
    private final VicParticleBindings.Variable[] inputs;
    private final boolean sampleInvariant;
    private final Double literal;
    private final String rawSource;
    /** 非空非字面量公式且 exp4j 编译失败时为 true。 */
    public final boolean compileFailed;

    private VicParticleCompiledFormula(
            Optional<Expression> expression, Double literal, String rawSource, boolean compileFailed) {
        template = expression.orElse(null);
        Set<String> names = template == null ? Set.of() : template.getVariableNames();
        inputs = names.stream().map(VicParticleBindings.VARIABLES::get).filter(java.util.Objects::nonNull)
                .toArray(VicParticleBindings.Variable[]::new);
        // Only pure math functions are registered by VicParticleExpressionUtil.
        sampleInvariant = !compileFailed && SAMPLE_INPUTS.containsAll(names);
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
            double value = Double.parseDouble(s);
            return Double.isFinite(value) ? Optional.of(value) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /** 运动缺省 0；颜色缺省 1。 */
    public boolean isDefaultChannel() {
        return template == null && literal != null;
    }

    /** 是否使用用户给出的整体平移公式（非 {@code -}/{@code _} 缺省）。 */
    public boolean usesMotionFormula() {
        return template != null || (literal != null && !isDefaultChannel());
    }

    /** global 四通道均为缺省 1.0、无变量表达式。 */
    public boolean isUnityDefault() {
        return template == null && literal != null && Math.abs(literal - 1d) < 1e-12;
    }

    /** 无 exp4j 变量、字面量或缺省通道（GPU Compute 可用）。 */
    public boolean isLiteralOnlyChannel() {
        return !compileFailed && template == null;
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
        return template != null;
    }

    public boolean isSampleInvariant() {
        return sampleInvariant;
    }

    private double evaluate(VicParticleBindings bindings, double fallback) {
        if (template == null) {
            return fallback;
        }
        Expression worker = WORKER_EXPRESSIONS.get().computeIfAbsent(template, Expression::new);
        for (VicParticleBindings.Variable input : inputs) {
            input.bind(worker, bindings);
        }
        try {
            double result = worker.evaluate();
            return Double.isFinite(result) ? result : fallback;
        } catch (ArithmeticException ex) {
            // A pole at one sample must not abort an entire animation or the client tick.
            return fallback;
        }
    }

    public double evalMotion(VicParticleBindings bindings) {
        if (literal != null) {
            return literal;
        }
        return evaluate(bindings, 0d);
    }

    public float evalColorChannel(VicParticleBindings bindings) {
        double value;
        if (literal != null) {
            value = literal;
        } else {
            value = evaluate(bindings, 1d);
        }
        return clamp01(value);
    }

    /** 尺寸倍率：缺省 1，不 clamp 到 0~1（由 {@link VicParticleSize} 限制最终 quadSize）。 */
    public float evalScaleChannel(VicParticleBindings bindings) {
        double value;
        if (literal != null) {
            value = literal;
        } else {
            value = evaluate(bindings, 1d);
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
