// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.block.DecorativeEndGatewayItem;
import com.viccolor.viccolor.block.DecorativeEndGatewaySolidItem;
import com.viccolor.viccolor.block.VicColorBlocks;
import com.viccolor.viccolor.block.chroma.ChromaBlockItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public final class VicColorItems {

    public static final Item PRESET_PARTICLE_ITEM = register(
            "preset_particle", new VicColorPresetItem(new Item.Properties().stacksTo(64)));
    public static final Item DECORATIVE_END_GATEWAY_ITEM = register(
            "decorative_end_gateway", new DecorativeEndGatewayItem());
    public static final Item DECORATIVE_END_GATEWAY_SOLID_ITEM = register(
            "decorative_end_gateway_solid", new DecorativeEndGatewaySolidItem());
    public static final Item CHROMA_BLOCK_ITEM = register(
            "chroma_block",
            new ChromaBlockItem(VicColorBlocks.CHROMA_BLOCK, new Item.Properties().stacksTo(64)));

    private VicColorItems() {}

    public static void register() {
        // static initializers perform registration
    }

    private static Item register(String path, Item item) {
        return Registry.register(
                BuiltInRegistries.ITEM, new ResourceLocation(VicColorFabric.MOD_ID, path), item);
    }
}
