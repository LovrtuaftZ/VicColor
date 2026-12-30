// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorMod;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;

@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VicColorMenuKeyMappings {

    private static final String COMMANDS = "bettercommandblock";

    // The original Forge 1.0.0 edits command blocks but provides no menu or hotkey.
    private static boolean hasCommandMenu() {
        return ModList.get().getModContainerById(COMMANDS)
                .map(mod -> Boolean.TRUE.equals(mod.getModInfo().getModProperties().get("commandPresetMenu")))
                .orElse(false);
    }

    private VicColorMenuKeyMappings() {
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        if (!hasCommandMenu()) event.register(VicColorClientKeys.createStudioKey());
    }

    @SubscribeEvent
    public static void offerEditor(InterModEnqueueEvent event) {
        if (hasCommandMenu()) {
            InterModComms.sendTo(COMMANDS, "viccolor:studio", () -> (Runnable) VicColorClientKeys::fromCommandMenu);
        }
    }

    @Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ClientInputEvents {
        private ClientInputEvents() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            VicColorClientKeys.tick(Minecraft.getInstance());
        }
    }
}
