// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

/** Python Script Engine 仿真频率（与 MC {@code worldTick} 解耦，仅影响 Python 特效路径）。 */
public final class ScriptSimSettings {

    public static final int MIN_SIM_HZ = 1;
    public static final int MAX_SIM_HZ = 240;
    public static final int DEFAULT_SIM_HZ = 20;
    public static final int DEFAULT_MAX_STEPS_PER_FRAME = 8;
    /** 脚本速度/寿命语义基准（与 MC 20 tick/s 一致，兼容既有 .py）。 */
    public static final int REFERENCE_HZ = 20;

    private static volatile int simHz = DEFAULT_SIM_HZ;
    private static volatile double elapsedWallSeconds;
    private static volatile int maxStepsPerFrame = DEFAULT_MAX_STEPS_PER_FRAME;
    private static volatile int configuredSimHz = DEFAULT_SIM_HZ;
    private static volatile boolean simHzStepDirty;

    private ScriptSimSettings() {}

    public static int simHz() {
        return simHz;
    }

    public static int maxStepsPerFrame() {
        return maxStepsPerFrame;
    }

    public static int configuredSimHz() {
        return configuredSimHz;
    }

    /** 自上次 clear 起经过的真实秒数；驱动 {@code ctx.time}，与 simHz 无关。 */
    public static double elapsedWallSeconds() {
        return elapsedWallSeconds;
    }

    public static void setElapsedWallSeconds(double seconds) {
        elapsedWallSeconds = Math.max(0.0, seconds);
    }

    public static void resetElapsedWallSeconds() {
        elapsedWallSeconds = 0.0;
    }

    /** 将 20Hz 基准下的仿真步速度缩放到当前 simHz。 */
    public static double velocityScaleForCurrentHz() {
        return REFERENCE_HZ / (double) simHz;
    }

    /**
     * 缩放 lifetime 以保持墙钟存活时间（20Hz 基准）。
     *
     * <p>{@code lifetime == 1} 为「单帧刷新」令牌：恒为 1 个仿真步，供自转/关键帧点阵每步重绘，
     * 避免提高 simHz 后多代粒子叠成流线。
     */
    public static int scaledLifetimeSteps(int lifetimeAtReferenceHz) {
        if (lifetimeAtReferenceHz < 1) {
            return 1;
        }
        if (lifetimeAtReferenceHz == 1) {
            return 1;
        }
        return Math.max(1, (int) Math.round(lifetimeAtReferenceHz * simHz / (double) REFERENCE_HZ));
    }

    /** 运行时覆盖仿真频率（会话内；{@link #resetRuntimeSimHz()} 恢复配置默认）。 */
    public static void setRuntimeSimHz(int hz) {
        simHz = clampSimHz(hz);
        simHzStepDirty = true;
    }

    public static void resetRuntimeSimHz() {
        simHz = configuredSimHz;
        simHzStepDirty = true;
    }

    /** 客户端 {@link com.viccolor.viccolor.scriptengine.ScriptSimClock} 消费。 */
    public static boolean consumeSimHzStepDirty() {
        if (!simHzStepDirty) {
            return false;
        }
        simHzStepDirty = false;
        return true;
    }

    public static boolean isRuntimeOverridden() {
        return simHz != configuredSimHz;
    }

    public static void applyFromConfig(int configSimHz, int configMaxStepsPerFrame) {
        configuredSimHz =
                clampSimHz(
                        configSimHz <= 0 ? DEFAULT_SIM_HZ : configSimHz);
        simHz = configuredSimHz;
        maxStepsPerFrame =
                clampMaxSteps(
                        configMaxStepsPerFrame <= 0
                                ? DEFAULT_MAX_STEPS_PER_FRAME
                                : configMaxStepsPerFrame);
    }

    /** 将当前 {@link #simHz()} 同步为新的配置默认（写盘后调用）。 */
    public static void commitConfiguredSimHz(int hz) {
        int clamped = clampSimHz(hz);
        configuredSimHz = clamped;
        simHz = clamped;
    }

    public static int clampSimHz(int hz) {
        return Math.max(MIN_SIM_HZ, Math.min(MAX_SIM_HZ, hz));
    }

    private static int clampMaxSteps(int steps) {
        return Math.max(1, Math.min(32, steps));
    }
}
