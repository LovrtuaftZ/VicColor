package com.viccolor.viccolor.vicparticle;

/**
 * shape 路径绘制（仅可视裁剪，每 tick 实时求值 drawProgress）。
 * 粒子路径位置使用 spawn 时缓存的 {@link ShapeParticle#pathProgress}（来自 {@code t_sample}）。
 */
public final class VicParticleShapeDraw {

    private static final double T_SPAN_EPS = 1e-9;

    private VicParticleShapeDraw() {}

    public static double pathProgressFromTSample(double tSample, double sampleStart, double sampleEnd) {
        double span = sampleEnd - sampleStart;
        if (Math.abs(span) < T_SPAN_EPS) {
            return 1d;
        }
        double p = (tSample - sampleStart) / span;
        if (p < 0d) {
            return 0d;
        }
        if (p > 1d) {
            return 1d;
        }
        return p;
    }

    public static double normalizedFeather(double sampleStart, double sampleEnd, double sampleStep) {
        double span = Math.abs(sampleEnd - sampleStart);
        if (span < T_SPAN_EPS) {
            return 1d;
        }
        if (Math.abs(sampleStep) < T_SPAN_EPS) {
            return span;
        }
        return Math.abs(sampleStep) / span;
    }

    public static double drawProgress(int groupT, int drawDuration) {
        if (drawDuration <= 0) {
            return 1d;
        }
        double p = groupT / (double) drawDuration;
        if (p < 0d) {
            return 0d;
        }
        if (p > 1d) {
            return 1d;
        }
        return p;
    }

    /** 绘制前沿相对粒子的 reveal；{@code drawDuration<=0} 时恒为 1。 */
    public static double computeReveal(
            double pathProgress, double drawProgress, int drawDuration, double feather) {
        if (drawDuration <= 0) {
            return 1d;
        }
        return (drawProgress - pathProgress) / feather;
    }

    public static float modulateDrawAlpha(float colorA, double reveal) {
        if (reveal <= 0d) {
            return 0f;
        }
        if (reveal >= 1d) {
            return colorA;
        }
        return colorA * (float) reveal;
    }
}
