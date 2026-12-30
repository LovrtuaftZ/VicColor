// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.block.DecorativeEndGatewayEvents;
import com.viccolor.viccolor.block.chroma.ChromaBlockColorC2SPayload;
import com.viccolor.viccolor.block.chroma.ChromaBlockColorNetworking;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPresetInteractionHandler;
import com.viccolor.viccolor.registration.VicColorRegistries;
import com.viccolor.viccolor.scriptengine.ScriptEffectPaths;
import com.viccolor.viccolor.scriptengine.VicColorScriptCommands;
import com.viccolor.viccolor.vfx.FxServer;
import com.viccolor.viccolor.vicparticle.VicParticleC2SPayload;
import com.viccolor.viccolor.vicparticle.VicParticleCommands;
import com.viccolor.viccolor.vicparticle.VicParticleImagePaths;
import com.viccolor.viccolor.vicparticle.VicParticleNetworking;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudPaths;
import com.viccolor.viccolor.vicparticle.VicParticleS2CPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.slf4j.Logger;

public final class VicColorFabric implements ModInitializer {

    public static final String MOD_ID = "viccolor";
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(VicParticleS2CPayload.ID, VicParticleS2CPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(VicParticleC2SPayload.ID, VicParticleC2SPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChromaBlockColorC2SPayload.ID, ChromaBlockColorC2SPayload.CODEC);

        VicColorRegistries.register();
        DecorativeEndGatewayEvents.register();
        ChromaBlockColorNetworking.registerServerReceiver();
        VicParticleNetworking.registerPayloadHandlers();
        FxServer.register();
        VicColorPresetInteractionHandler.register();
        ParticlePresetManager.getInstance().reloadAllPresets();

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {
                    VicParticleCommands.register(dispatcher);
                    VicColorScriptCommands.register(dispatcher);
                });

        ServerLifecycleEvents.SERVER_STARTED.register(
                server -> {
                    ParticlePresetManager.getInstance().reloadAllPresets();
                    VicParticleImagePaths.ensureImagesDirectory();
                    VicParticlePointcloudPaths.ensurePointcloudsDirectory();
                    ScriptEffectPaths.ensureEffectsDirectory();
                });

        LOGGER.info("{} (VicColor Fabric) loaded", MOD_ID);
    }
}
