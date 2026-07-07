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

import net.minecraft.resources.ResourceLocation;

import net.minecraft.server.packs.PackType;

import net.minecraft.server.packs.resources.ResourceManager;



/** 客户端 Script Engine 生命周期：配置化后台预热、非阻塞命令队列。 */

public final class ScriptEngineClientSetup {



    private static int warmupDelayTicks;

    private static boolean warmupScheduled;



    private ScriptEngineClientSetup() {}



    public static void register() {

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

                            public ResourceLocation getFabricId() {

                                return new ResourceLocation(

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

        ClientPlayConnectionEvents.DISCONNECT.register(

                (handler, client) -> {

                    ScriptEmitterManager.getInstance().clearAll();

                    ScriptManager.getInstance().shutdown();

                    warmupDelayTicks = 0;

                    warmupScheduled = false;

                });



        ClientLifecycleEvents.CLIENT_STOPPING.register(

                client -> {

                    ScriptManager.getInstance().shutdown();

                    warmupScheduled = false;

                });



        ClientTickEvents.END_CLIENT_TICK.register(ScriptEngineClientSetup::onClientTickEnd);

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

