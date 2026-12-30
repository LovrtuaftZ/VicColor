// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorFabric;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class VicColorCreativeTabs {

    public static final CreativeModeTab PRESET_PARTICLE_TAB = register(
            "preset_particles",
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.viccolor.preset_particles"))
                    .icon(VicColorCreativeTabs::createTabIcon)
                    .displayItems((parameters, output) -> {
                        output.accept(VicColorItems.DECORATIVE_END_GATEWAY_ITEM);
                        output.accept(VicColorItems.DECORATIVE_END_GATEWAY_SOLID_ITEM);
                        output.accept(VicColorItems.CHROMA_BLOCK_ITEM);
                        ParticlePresetManager manager = ParticlePresetManager.getInstance();
                        List<VicColorPreset> presets = manager.getAllPresets();
                        for (VicColorPreset preset : presets) {
                            output.accept(VicColorPresetItem.createPresetStack(preset));
                        }
                    })
                    .build());

    private VicColorCreativeTabs() {}

    public static void register() {
        // static initializer performs registration
    }

    private static CreativeModeTab register(String path, CreativeModeTab tab) {
        return Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, path), tab);
    }

    private static ItemStack createTabIcon() {
        List<VicColorPreset> presets = ParticlePresetManager.getInstance().getAllPresets();
        if (!presets.isEmpty()) {
            return VicColorPresetItem.createPresetStack(presets.get(0));
        }
        return new ItemStack(Items.COMMAND_BLOCK);
    }
}
