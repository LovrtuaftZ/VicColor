// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/**
 * shape 路径绘制（仅可视裁剪，每 tick 实时求值 drawProgress）。
 * 粒子路径位置使用 spawn 时缓存的 {@link ShapeParticle#pathProgress}（来自 {@code t_sample}）。
 *
 * <p>起始/结束路径动画均支持正负 duration：绝对值为 tick 时长；负值表示沿路径<strong>反向</strong>次序
 * （路径几何不反转）。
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

    public static double drawProgress(int groupT, int signedDuration) {
        if (signedDuration == 0) {
            return 1d;
        }
        long duration = Math.abs((long) signedDuration);
        double p = groupT / (double) duration;
        return clamp01(p);
    }

    /** 起始路径显现；{@code signedDrawDuration==0} 时恒为 1。 */
    public static double startReveal(
            double pathProgress, int groupT, int signedDrawDuration, double feather) {
        if (signedDrawDuration == 0) {
            return 1d;
        }
        boolean reverse = signedDrawDuration < 0;
        double orderedProgress = reverse ? 1d - feather - pathProgress : pathProgress;
        double drawP = drawProgress(groupT, signedDrawDuration);
        return edgeReveal(drawP, orderedProgress, feather);
    }

    /**
     * 结束路径消失；{@code signedFadeDuration==0} 时恒为 1（不因结束动画而提前隐藏）。
     * 在 {@code groupT >= lifetime - |fade|} 时开始，{@code groupT >= lifetime} 时全部为 0。
     */
    public static double endReveal(
            double pathProgress,
            int groupT,
            int lifetime,
            int signedFadeDuration,
            double feather) {
        if (signedFadeDuration == 0) {
            return 1d;
        }
        long duration = Math.abs((long) signedFadeDuration);
        long fadeStart = lifetime - duration;
        if (groupT < fadeStart) {
            return 1d;
        }
        if (groupT >= lifetime) {
            return 0d;
        }
        boolean reverse = signedFadeDuration < 0;
        double orderedProgress = reverse ? 1d - feather - pathProgress : pathProgress;
        double fadeP = (groupT - fadeStart) / (double) duration;
        return edgeReveal(1d - fadeP, orderedProgress, feather);
    }

    public static double combinedReveal(
            double pathProgress,
            int groupT,
            int signedDrawDuration,
            int lifetime,
            int signedFadeDuration,
            double feather) {
        double start = startReveal(pathProgress, groupT, signedDrawDuration, feather);
        double end = endReveal(pathProgress, groupT, lifetime, signedFadeDuration, feather);
        return Math.min(start, end);
    }

    /** @deprecated 兼容旧调用；等价于 {@link #startReveal}（仅正向）。 */
    @Deprecated
    public static double computeReveal(
            double pathProgress, double drawProgress, int drawDuration, double feather) {
        if (drawDuration <= 0) {
            return 1d;
        }
        return edgeReveal(drawProgress, pathProgress, feather);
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

    public static boolean usesPathAnimation(int signedDrawDuration, int signedFadeDuration) {
        return signedDrawDuration != 0 || signedFadeDuration != 0;
    }

    private static double edgeReveal(double frontProgress, double orderedPathProgress, double feather) {
        // Path samples occupy intervals [i/N, (i+1)/N). Reverse the whole interval,
        // and guarantee exact endpoints even when the last sample rounds to 1.
        if (frontProgress <= 0d) {
            return 0d;
        }
        if (frontProgress >= 1d) {
            return 1d;
        }
        if (feather <= 0d) {
            return orderedPathProgress <= frontProgress ? 1d : 0d;
        }
        return clamp01((frontProgress - Math.max(0d, orderedPathProgress)) / feather);
    }

    private static double clamp01(double value) {
        if (value < 0d) {
            return 0d;
        }
        if (value > 1d) {
            return 1d;
        }
        return value;
    }
}
