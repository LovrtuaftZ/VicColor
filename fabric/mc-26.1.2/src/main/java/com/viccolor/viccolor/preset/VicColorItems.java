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
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class VicColorItems {

    public static final ResourceKey<Item> PRESET_PARTICLE_ITEM_KEY = itemKey("preset_particle");
    public static final ResourceKey<Item> DECORATIVE_END_GATEWAY_ITEM_KEY = itemKey("decorative_end_gateway");
    public static final ResourceKey<Item> DECORATIVE_END_GATEWAY_SOLID_ITEM_KEY = itemKey("decorative_end_gateway_solid");
    public static final ResourceKey<Item> CHROMA_BLOCK_ITEM_KEY = itemKey("chroma_block");

    public static final Item PRESET_PARTICLE_ITEM = register(
            PRESET_PARTICLE_ITEM_KEY,
            new VicColorPresetItem(new Item.Properties().setId(PRESET_PARTICLE_ITEM_KEY).stacksTo(64)));
    public static final Item DECORATIVE_END_GATEWAY_ITEM = register(
            DECORATIVE_END_GATEWAY_ITEM_KEY,
            new DecorativeEndGatewayItem(new Item.Properties().setId(DECORATIVE_END_GATEWAY_ITEM_KEY)));
    public static final Item DECORATIVE_END_GATEWAY_SOLID_ITEM = register(
            DECORATIVE_END_GATEWAY_SOLID_ITEM_KEY,
            new DecorativeEndGatewaySolidItem(new Item.Properties().setId(DECORATIVE_END_GATEWAY_SOLID_ITEM_KEY)));
    public static final Item CHROMA_BLOCK_ITEM = register(
            CHROMA_BLOCK_ITEM_KEY,
            new ChromaBlockItem(
                    VicColorBlocks.CHROMA_BLOCK,
                    new Item.Properties().setId(CHROMA_BLOCK_ITEM_KEY).stacksTo(64)));

    private VicColorItems() {}

    public static void register() {
        // static initializers perform registration
    }

    private static ResourceKey<Item> itemKey(String path) {
        return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, path));
    }

    private static Item register(ResourceKey<Item> key, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }
}
