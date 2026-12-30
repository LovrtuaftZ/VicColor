// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor;

import com.mojang.blaze3d.systems.RenderSystem;
import com.viccolor.viccolor.block.VicColorClientBootstrap;
import com.viccolor.viccolor.block.chroma.ChromaBlockClientEvents;
import com.viccolor.viccolor.block.chroma.ChromaRenderTypes;
import com.viccolor.viccolor.preset.VicColorMenuKeyMappings;
import com.viccolor.viccolor.preset.VicColorPresetScreenHooks;
import com.viccolor.viccolor.scriptengine.ScriptEngineClientSetup;
import com.viccolor.viccolor.vfx.FxClient;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.VicParticleClientNetworking;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceManager;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceRenderTypes;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleCpuClientSetup;
import com.viccolor.viccolor.vicparticle.debug.VicParticlePerfHud;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuClientEvents;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeClientSetup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuShaderClientSetup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuSpriteClientSetup;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

public final class VicColorFabricClient implements ClientModInitializer {
    private static final ClientWorldSession SESSION = new ClientWorldSession(
            FxClient::resetLevel, VicColorFabricClient::leaveWorld);

    public static void onLevelChanged(boolean present) {
        RenderSystem.assertOnRenderThread();
        SESSION.changeLevel(present);
    }

    private static void leaveWorld() {
        FxClient.disconnect();
        VicParticleManager.clearAll();
        ScriptEngineClientSetup.disconnect();
        VicParticleClientNetworking.restoreLocalPresets();
    }

    @Override
    public void onInitializeClient() {
        VicColorClientBootstrap.registerBlockEntityRenderers();
        ChromaRenderTypes.bootstrap();
        VicParticleSequenceRenderTypes.bootstrap();
        ChromaBlockClientEvents.register();
        VicParticleClientNetworking.registerClientReceivers();
        FxClient.register();
        // Save the editor first, release world resources, then destroy the compute pipeline.
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            RenderSystem.assertOnRenderThread();
            SESSION.stop();
        });
        VicParticleManager.registerClientEvents();
        VicParticleSequenceManager.registerClientEvents();
        ScriptEngineClientSetup.register();
        VicGpuClientEvents.register();
        VicParticlePerfHud.register();
        VicGpuComputeClientSetup.register();
        VicGpuShaderClientSetup.register();
        VicGpuSpriteClientSetup.register();
        VicParticleCpuClientSetup.register();
        VicColorMenuKeyMappings.register();
        VicColorPresetScreenHooks.register();
    }
}
