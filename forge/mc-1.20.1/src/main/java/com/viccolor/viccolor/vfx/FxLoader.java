// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.viccolor.viccolor.scriptengine.ScriptEngineClientSetup;
import com.viccolor.viccolor.scriptengine.VicColorScriptConfig;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.debug.VicParticlePerfHud;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "viccolor", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FxLoader {
    private FxLoader() {}

    @SubscribeEvent public static void init(FMLClientSetupEvent event) {
        event.enqueueWork(FxClient::register);
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FxLoader::commands);
        MinecraftForge.EVENT_BUS.addListener(FxLoader::tick);
        MinecraftForge.EVENT_BUS.addListener(FxLoader::hud);
        VicColorScriptConfig.loadFromDisk();
    }

    private static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vcscript")
                .then(Commands.literal("reset").executes(ctx ->
                        com.viccolor.viccolor.scriptengine.ScriptConsentClient.reset())));
        event.getDispatcher().register(Commands.literal("vicpreview")
                .executes(ctx -> FxPreviewCommands.open(""))
                .then(Commands.argument("template", StringArgumentType.greedyString())
                        .suggests(FxSuggestions::preview)
                        .executes(ctx -> FxPreviewCommands.open(StringArgumentType.getString(ctx,"template")))));
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        Minecraft client = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            VicParticleManager.onClientTickStart(client);
        } else {
            VicParticleManager.onClientTickEnd(client);
            ScriptEngineClientSetup.onClientTickEnd(client);
            FxPreviewCommands.tick(client);
        }
    }

    private static void hud(RenderGuiEvent.Post event) {
        VicParticlePerfHud.onHudRender(event.getGuiGraphics(), event.getPartialTick());
    }

}
