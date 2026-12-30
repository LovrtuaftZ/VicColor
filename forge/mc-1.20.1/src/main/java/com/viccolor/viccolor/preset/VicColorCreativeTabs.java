// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public final class VicColorCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VicColorMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> PRESET_PARTICLE_TAB =
            CREATIVE_MODE_TABS.register(
                    "preset_particles",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.viccolor.preset_particles"))
                                    .icon(VicColorCreativeTabs::createTabIcon)
                                    .displayItems((parameters, output) -> {
                                        output.accept(VicColorItems.DECORATIVE_END_GATEWAY_ITEM.get());
                                        output.accept(VicColorItems.DECORATIVE_END_GATEWAY_SOLID_ITEM.get());
                                        ParticlePresetManager manager = ParticlePresetManager.getInstance();
                                        List<VicColorPreset> presets = manager.getAllPresets();
                                        for (VicColorPreset preset : presets) {
                                            output.accept(VicColorPresetItem.createPresetStack(preset));
                                        }
                                    })
                                    .build());

    private VicColorCreativeTabs() {
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }

    public static void rebuildClientTabContents() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        PRESET_PARTICLE_TAB
                .get()
                .buildContents(
                        new CreativeModeTab.ItemDisplayParameters(
                                minecraft.player.connection.enabledFeatures(),
                                minecraft.player.canUseGameMasterBlocks() && minecraft.options.operatorItemsTab().get(),
                                minecraft.player.level().registryAccess()));
    }

    private static ItemStack createTabIcon() {
        ParticlePresetManager manager = ParticlePresetManager.getInstance();
        List<VicColorPreset> presets = manager.getAllPresets();
        if (!presets.isEmpty()) {
            return VicColorPresetItem.createPresetStack(presets.get(0));
        }
        return new ItemStack(Items.COMMAND_BLOCK);
    }
}
