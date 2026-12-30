// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;



import com.viccolor.viccolor.VicColorFabric;

import com.viccolor.viccolor.vicparticle.VicParticleTextWarmup;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;

import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import net.minecraft.client.Minecraft;

import net.minecraft.resources.Identifier;

import net.minecraft.server.packs.PackType;

import net.minecraft.server.packs.resources.ResourceManager;



/** 客户端 Script Engine 生命周期：配置化后台预热、非阻塞命令队列。 */

public final class ScriptEngineClientSetup {



    private static int warmupDelayTicks;

    private static boolean warmupScheduled;



    private ScriptEngineClientSetup() {}



    public static void register() {
        ScriptManager.getInstance().bindEmitterInvalidation(ScriptEmitterManager.getInstance()::invalidate);

        ClientLifecycleEvents.CLIENT_STARTED.register(

                client -> VicColorScriptConfig.loadFromDisk());

        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess) -> VicColorScriptClientCommands.register(dispatcher));

        ScriptSimHzPersistence.bindSaveHandler(VicColorScriptConfig::persistScriptSimHz);



        ScriptManager.getInstance()

                .bindMainThreadScheduler(runnable -> Minecraft.getInstance().execute(runnable));

        ScriptManager.getInstance()

                .bindGraalEngineCacheEnabled(VicColorScriptConfig::enableGraalEngineCache);



        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)

                .registerReloadListener(

                        new SimpleSynchronousResourceReloadListener() {

                            @Override

                            public Identifier getFabricId() {

                                return Identifier.fromNamespaceAndPath(

                                        VicColorFabric.MOD_ID, "viccolor_script_config");

                            }



                            @Override

                            public void onResourceManagerReload(ResourceManager resourceManager) {

                                VicColorScriptConfig.reload();

                            }

                        });



        ClientPlayConnectionEvents.JOIN.register(

                (handler, sender, client) -> {

                    warmupDelayTicks = VicColorScriptConfig.warmupDelayTicks();

                    warmupScheduled = false;

                });

        ClientLifecycleEvents.CLIENT_STOPPING.register(
                client -> disconnect());



        ClientTickEvents.END_CLIENT_TICK.register(ScriptEngineClientSetup::onClientTickEnd);

    }



    /** World emitters are cleared with the particle manager before the worker is retired. */
    public static void disconnect() {
        ScriptManager.getInstance().shutdown();
        warmupDelayTicks = 0;
        warmupScheduled = false;
    }

    private static void onClientTickEnd(Minecraft mc) {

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

        if (!mc.isPaused()) {
            ScriptEmitterManager.getInstance().tickMaintenance();
        }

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

                                mc.player.sendSystemMessage(
                                        net.minecraft.network.chat.Component.translatable(
                                                "commands.viccolor.script.ready"));

                            }

                        });

    }

}

