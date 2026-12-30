// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor;

import com.viccolor.viccolor.block.VicColorClientBootstrap;
import com.viccolor.viccolor.preset.VicColorMenuKeyMappings;
import com.viccolor.viccolor.preset.VicColorPresetInteractionHandler;
import com.viccolor.viccolor.preset.VicColorPresetScreenHooks;
import com.viccolor.viccolor.scriptengine.ScriptEngineClientSetup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.VicParticleClientNetworking;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleCpuClientSetup;
import com.viccolor.viccolor.vicparticle.debug.VicParticlePerfHud;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuClientEvents;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeClientSetup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuShaderClientSetup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuSpriteClientSetup;
import com.viccolor.viccolor.scriptengine.VicColorScriptClientCommands;
import com.viccolor.viccolor.scriptengine.VicColorScriptConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class VicColorFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        com.viccolor.viccolor.vfx.FxClient.register();
        VicColorClientBootstrap.registerBlockEntityRenderers();
        VicParticleClientNetworking.registerClientReceivers();
        ClientTickEvents.START_CLIENT_TICK.register(VicParticleManager::onClientTickStart);
        ClientTickEvents.END_CLIENT_TICK.register(VicParticleManager::onClientTickEnd);
        ClientTickEvents.END_CLIENT_TICK.register(ScriptEngineClientSetup::onClientTickEnd);
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registry) -> VicColorScriptClientCommands.register(dispatcher));
        VicGpuClientEvents.register();
        HudRenderCallback.EVENT.register(VicParticlePerfHud::onHudRender);
        VicGpuComputeClientSetup.register();
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation("viccolor", "gpu_instanced_shaders");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager resources) {
                        VicColorScriptConfig.reload();
                        VicGpuShaderClientSetup.onResourceReload(resources);
                    }
                });
        VicGpuSpriteClientSetup.register();
        VicParticleCpuClientSetup.register();
        VicColorMenuKeyMappings.register();
        VicColorPresetScreenHooks.register();
        VicColorPresetInteractionHandler.register();
    }
}
