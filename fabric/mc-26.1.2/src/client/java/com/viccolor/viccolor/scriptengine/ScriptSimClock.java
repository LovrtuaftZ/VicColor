// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Python 特效独立仿真调度：按真实帧时间推进墙钟（{@link ScriptSimSettings#elapsedWallSeconds()}）与
 * {@code scriptTick}，与 {@code VicParticleManager#worldTick}（公式粒子 20Hz）解耦。
 */
public final class ScriptSimClock {

    private static final double MAX_FRAME_DELTA_SEC = 0.1;

    private static long scriptTick;
    private static double accumSeconds;
    private static long lastFrameNanos;

    private ScriptSimClock() {}

    public static long scriptTick() {
        return scriptTick;
    }

    /**
     * Simulated Script 粒子渲染插值因子（0–1），表示距上次仿真步已过去的时间比例。
     * 与 MC {@code tickDelta} 解耦，避免 20Hz 仿真与 60+ FPS 渲染不同步导致抖动。
     */
    public static float simPartialAlpha() {
        double step = 1.0 / ScriptSimSettings.simHz();
        if (step <= 0.0) {
            return 0.0F;
        }
        return (float) Mth.clamp(accumSeconds / step, 0.0, 1.0);
    }

    public static void reset() {
        scriptTick = 0L;
        accumSeconds = 0.0;
        lastFrameNanos = 0L;
        ScriptSimSettings.resetElapsedWallSeconds();
    }

    /** 每渲染帧调用（{@link com.viccolor.viccolor.vicparticle.gpu.VicGpuClientEvents}）。 */
    public static void onRenderFrame() {
        if (ScriptSimSettings.consumeSimHzStepDirty()) {
            accumSeconds = 0.0;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            lastFrameNanos = 0L;
            return;
        }

        long now = System.nanoTime();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
            return;
        }

        double delta = Math.min((now - lastFrameNanos) / 1_000_000_000.0, MAX_FRAME_DELTA_SEC);
        lastFrameNanos = now;

        ScriptEmitterManager manager = ScriptEmitterManager.getInstance();
        boolean hasEmitters = !manager.view().isEmpty();
        boolean hasScriptParticles =
                ParticleRuntime.getInstance().liveCount() > 0
                        || RefreshParticleStore.getInstance().liveCount() > 0;
        if (!hasEmitters && !hasScriptParticles) {
            accumSeconds = 0.0;
            return;
        }

        ScriptSimSettings.setElapsedWallSeconds(ScriptSimSettings.elapsedWallSeconds() + delta);

        accumSeconds += delta;
        double step = 1.0 / ScriptSimSettings.simHz();
        int maxSteps = ScriptSimSettings.maxStepsPerFrame();
        int ran = 0;

        while (accumSeconds >= step && ran < maxSteps) {
            accumSeconds -= step;
            scriptTick++;
            manager.runSimulationStep(scriptTick);
            ran++;
        }
    }
}
