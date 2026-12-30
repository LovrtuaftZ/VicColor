// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor;

import com.mojang.logging.LogUtils;
import com.mojang.brigadier.arguments.ArgumentType;
import com.viccolor.viccolor.registration.VicColorArguments;
import com.viccolor.viccolor.scriptengine.ScriptEffectPaths;
import com.viccolor.viccolor.scriptengine.VicColorScriptCommands;
import com.viccolor.viccolor.vicparticle.VicParticleCommands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;
import com.viccolor.viccolor.vicparticle.VicParticleDispatch;
import java.util.function.Supplier;
import com.viccolor.viccolor.block.VicColorBlocks;
import com.viccolor.viccolor.preset.VicColorCreativeTabs;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorItems;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(VicColorMod.MOD_ID)
public final class VicColorMod {

    public static final String MOD_ID = "viccolor";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<ArgumentTypeInfo<?, ?>> COMMAND_ARGUMENT_TYPES =
            DeferredRegister.create(Registries.COMMAND_ARGUMENT_TYPE, MOD_ID);

    private static <A extends ArgumentType<?>> void registerArgumentType(
            String name, Class<A> type, Supplier<A> factory) {
        COMMAND_ARGUMENT_TYPES.register(name, () -> ArgumentTypeInfos.registerByClass(
                type, SingletonArgumentInfo.contextFree(factory)));
    }

    private void registerCommands(RegisterCommandsEvent event) {
        VicParticleCommands.register(event.getDispatcher());
        VicColorScriptCommands.register(event.getDispatcher());
    }

    private void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) VicParticleDispatch.joined(player);
    }

    public VicColorMod() {
        com.viccolor.viccolor.vfx.FxServer.register();
        var modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        VicColorArguments.register(VicColorMod::registerArgumentType);
        COMMAND_ARGUMENT_TYPES.register(modEventBus);
        MinecraftForge.EVENT_BUS.addListener(this::registerCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerJoined);
        VicColorBlocks.register(modEventBus);
        VicColorItems.register(modEventBus);
        VicColorCreativeTabs.register(modEventBus);
        ParticlePresetManager.getInstance().reloadAllPresets();
        MinecraftForge.EVENT_BUS.addListener(this::onServerStarting);
        LOGGER.info("{} (VicColor) loaded", MOD_ID);
    }

    private void onServerStarting(ServerStartingEvent event) {
        ParticlePresetManager.getInstance().reloadAllPresets();
        ScriptEffectPaths.ensureEffectsDirectory();
        com.viccolor.viccolor.vicparticle.VicParticleImagePaths.ensureImagesDirectory();
        com.viccolor.viccolor.vicparticle.VicParticlePointcloudPaths.ensurePointcloudsDirectory();
    }
}
