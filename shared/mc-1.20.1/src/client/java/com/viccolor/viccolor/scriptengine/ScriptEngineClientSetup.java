// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;
import com.viccolor.viccolor.vicparticle.VicParticleTextWarmup;
import net.minecraft.client.Minecraft;

/** 客户端 Script Engine 生命周期：配置化后台预热、非阻塞命令队列。 */
public final class ScriptEngineClientSetup {

    private static int warmupDelayTicks;
    private static boolean warmupScheduled;

    private ScriptEngineClientSetup() {}

    public static void disconnect() {
        ScriptManager.getInstance().shutdown();
        warmupDelayTicks = 0;
        warmupScheduled = false;
    }

    public static void register() {
        ScriptManager.getInstance().bindEmitterInvalidation(ScriptEmitterManager.getInstance()::invalidate);
        ScriptSimHzPersistence.bindSaveHandler(VicColorScriptConfig::persistScriptSimHz);
        ScriptManager.getInstance().bindMainThreadScheduler(task -> Minecraft.getInstance().execute(task));
        ScriptManager.getInstance().bindGraalEngineCacheEnabled(VicColorScriptConfig::enableGraalEngineCache);
    }

    public static void join() {
        warmupDelayTicks = VicColorScriptConfig.warmupDelayTicks();
        warmupScheduled = false;
    }

    public static void onClientTickEnd(Minecraft mc) {
        if (mc.level == null) {
            if (ScriptEmitterManager.getInstance().view().isEmpty()
                    && ScriptEmitterManager.getInstance().pendingSpawnCount() == 0
                    && ParticleRuntime.getInstance().liveCount() == 0
                    && RefreshParticleStore.getInstance().liveCount() == 0) {
                return;
            }
            ScriptEmitterManager.getInstance().clearAll();
            return;
        }

        ScriptConsentClient.tick(mc);
        tickWarmupSchedule(mc);
        ScriptEmitterManager.getInstance().tickMaintenance();
    }

    private static void tickWarmupSchedule(Minecraft mc) {
        if (!VicColorScriptConfig.warmupOnJoin()) {
            return;
        }
        ScriptEngineState state = ScriptManager.getInstance().state();
        if (state != ScriptEngineState.IDLE) {
            return;
        }
        if (warmupDelayTicks > 0) {
            warmupDelayTicks--;
            return;
        }
        if (warmupScheduled) {
            return;
        }
        warmupScheduled = true;
        ScriptManager.getInstance()
                .startWarmupAsync(
                        () -> {
                            ScriptEmitterManager.getInstance().flushPendingSpawnsIfReady();
                            if (VicColorScriptConfig.preloadEffectsOnReady()) {
                                ScriptManager.getInstance().preloadAllEffectsAsync();
                            }
                            mc.execute(VicParticleTextWarmup::warmupIfNeeded);
                            if (mc.player != null) {
                                mc.player.displayClientMessage(
                                        net.minecraft.network.chat.Component.translatable(
                                                "commands.viccolor.script.ready"),
                                        true);
                            }
                        });
    }
}
