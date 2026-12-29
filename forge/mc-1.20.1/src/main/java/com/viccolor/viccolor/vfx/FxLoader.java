package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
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
    }

    private static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vicpreview")
                .executes(ctx -> FxPreviewCommands.open(""))
                .then(Commands.argument("template", StringArgumentType.greedyString())
                        .suggests(FxSuggestions::preview)
                        .executes(ctx -> FxPreviewCommands.open(StringArgumentType.getString(ctx,"template")))));
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) FxPreviewCommands.tick(Minecraft.getInstance());
    }

    static void releaseParticles(boolean leaving) {
        VicParticleManager.clearAll();
    }
}
