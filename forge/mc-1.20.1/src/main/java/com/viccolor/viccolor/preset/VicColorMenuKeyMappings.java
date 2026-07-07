package com.viccolor.viccolor.preset;

import com.mojang.blaze3d.platform.InputConstants;
import com.viccolor.viccolor.VicColorMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VicColorMenuKeyMappings {

    public static final KeyMapping OPEN_PRESET_MENU = new KeyMapping(
            "key.viccolor.open_particle_menu",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_BACKSLASH,
            "key.categories.viccolor");

    private VicColorMenuKeyMappings() {
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PRESET_MENU);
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
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) {
                return;
            }
            while (OPEN_PRESET_MENU.consumeClick()) {
                if (minecraft.screen == null) {
                    minecraft.setScreen(new VicColorParticleMenuScreen());
                }
            }
        }
    }
}
