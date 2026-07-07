package com.viccolor.viccolor;

import com.viccolor.viccolor.block.VicColorClientBootstrap;
import com.viccolor.viccolor.block.chroma.ChromaBlockClientEvents;
import com.viccolor.viccolor.block.chroma.ChromaRenderTypes;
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
import net.fabricmc.api.ClientModInitializer;

public final class VicColorFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        VicColorClientBootstrap.registerBlockEntityRenderers();
        ChromaRenderTypes.bootstrap();
        ChromaBlockClientEvents.register();
        VicParticleClientNetworking.registerClientReceivers();
        VicParticleManager.registerClientEvents();
        ScriptEngineClientSetup.register();
        VicGpuClientEvents.register();
        VicParticlePerfHud.register();
        VicGpuComputeClientSetup.register();
        VicGpuShaderClientSetup.register();
        VicGpuSpriteClientSetup.register();
        VicParticleCpuClientSetup.register();
        VicColorMenuKeyMappings.register();
        VicColorPresetScreenHooks.register();
        VicColorPresetInteractionHandler.register();
    }
}
