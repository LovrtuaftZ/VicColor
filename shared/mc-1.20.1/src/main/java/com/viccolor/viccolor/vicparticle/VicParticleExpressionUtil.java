// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.Optional;
import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;
import net.objecthunter.exp4j.function.Function;

/** Compiles and evaluates exp4j formulas against {@link VicParticleBindings}. */
public final class VicParticleExpressionUtil {

    private static final String[] ALL_VARIABLES = {
        "worldTick",
        "originX",
        "originY",
        "originZ",
        "particleType",
        "maxAge",
        "speedScale",
        "localT",
        "startX",
        "startY",
        "startZ",
        "currentX",
        "currentY",
        "currentZ",
        "sampleRate",
        "sampleStart",
        "sampleEnd",
        "sampleStep",
        "sampleIndex",
        "t_sample",
        "shapeX",
        "shapeY",
        "shapeZ",
        "wholeOffsetX",
        "wholeOffsetY",
        "wholeOffsetZ",
        "wholeRotX",
        "wholeRotY",
        "wholeRotZ",
        "rotCenterX",
        "rotCenterY",
        "rotCenterZ",
        "selfPivotX",
        "selfPivotY",
        "selfPivotZ",
        "selfRotX",
        "selfRotY",
        "selfRotZ",
        "selfRotSpeedX",
        "selfRotSpeedY",
        "selfRotSpeedZ",
        "orbitPivotX",
        "orbitPivotY",
        "orbitPivotZ",
        "orbitRotX",
        "orbitRotY",
        "orbitRotZ",
        "orbitRotSpeedX",
        "orbitRotSpeedY",
        "orbitRotSpeedZ",
        "wholeScale",
        "wholeVelX",
        "wholeVelY",
        "wholeVelZ",
        "rotSpeedX",
        "rotSpeedY",
        "rotSpeedZ",
        "groupT",
        "colorR",
        "colorG",
        "colorB",
        "colorA",
        "spatialR",
        "spatialG",
        "spatialB",
        "spatialA",
        "globalR",
        "globalG",
        "globalB",
        "globalA",
        "particleScale",
        "spatialScale",
        "globalScale",
        "pathProgress",
        "drawProgress"
    };

    private static final Function MIN = new Function("min", 2) {
        @Override
        public double apply(double... args) {
            return Math.min(args[0], args[1]);
        }
    };
    private static final Function MAX = new Function("max", 2) {
        @Override
        public double apply(double... args) {
            return Math.max(args[0], args[1]);
        }
    };

    private VicParticleExpressionUtil() {}

    static Optional<Expression> buildExpression(String raw) {
        try {
            ExpressionBuilder b = new ExpressionBuilder(raw).functions(MIN, MAX);
            for (String v : ALL_VARIABLES) {
                b.variable(v);
            }
            return Optional.of(b.build());
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public static double evalOrZero(VicParticleCompiledFormula formula, VicParticleBindings bindings) {
        return formula.evalMotion(bindings);
    }

    public static float evalColorChannel(VicParticleCompiledFormula formula, VicParticleBindings bindings) {
        return formula.evalColorChannel(bindings);
    }

    /** 尺寸倍率缺省为 1；- / 空公式同颜色通道。 */
    public static float evalScaleChannel(VicParticleCompiledFormula formula, VicParticleBindings bindings) {
        return formula.evalScaleChannel(bindings);
    }

    public static double eval(Expression expression, VicParticleBindings bindings) {
        // exp4j Expression 非线程安全；VicParticleFormulaCache 全局复用同一实例，并行 tick 须串行求值。
        synchronized (expression) {
            bindings.bindAll(expression);
            return expression.evaluate();
        }
    }

    public static double evalOrZero(Optional<Expression> expression, VicParticleBindings bindings) {
        return expression.map(ex -> eval(ex, bindings)).orElse(0d);
    }

    /** 颜色通道缺省为 1（乘法单位元）；运动公式仍用 {@link #evalOrZero}。 */
    public static double evalOrUnity(Optional<Expression> expression, VicParticleBindings bindings) {
        return expression.map(ex -> eval(ex, bindings)).orElse(1d);
    }

    public static float evalColorChannel(Optional<Expression> expression, VicParticleBindings bindings) {
        return clamp01(evalOrUnity(expression, bindings));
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
