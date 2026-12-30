// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.block.chroma.ChromaBlock;
import com.viccolor.viccolor.block.chroma.ChromaBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class VicColorBlocks {

    public static final Block DECORATIVE_END_GATEWAY = registerBlock(
            "decorative_end_gateway", new DecorativeEndGatewayBlock());
    public static final Block DECORATIVE_END_GATEWAY_SOLID = registerBlock(
            "decorative_end_gateway_solid", new DecorativeEndGatewaySolidBlock());
    public static final Block CHROMA_BLOCK = registerBlock("chroma_block", new ChromaBlock());

    public static final BlockEntityType<DecorativeEndGatewayBlockEntity> DECORATIVE_END_GATEWAY_BE =
            registerBlockEntity(
                    "decorative_end_gateway",
                    BlockEntityType.Builder.of(
                                    DecorativeEndGatewayBlockEntity::new,
                                    DECORATIVE_END_GATEWAY,
                                    DECORATIVE_END_GATEWAY_SOLID)
                            .build(null));

    public static final BlockEntityType<ChromaBlockEntity> CHROMA_BLOCK_BE =
            registerChromaBlockEntity(
                    "chroma_block",
                    BlockEntityType.Builder.of(ChromaBlockEntity::new, CHROMA_BLOCK).build(null));

    private VicColorBlocks() {}

    public static void register() {
        // static initializers perform registration
    }

    private static Block registerBlock(String path, Block block) {
        return Registry.register(
                BuiltInRegistries.BLOCK, new ResourceLocation(VicColorFabric.MOD_ID, path), block);
    }

    private static BlockEntityType<DecorativeEndGatewayBlockEntity> registerBlockEntity(
            String path, BlockEntityType<DecorativeEndGatewayBlockEntity> type) {
        return Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(VicColorFabric.MOD_ID, path), type);
    }

    private static BlockEntityType<ChromaBlockEntity> registerChromaBlockEntity(
            String path, BlockEntityType<ChromaBlockEntity> type) {
        return Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE, new ResourceLocation(VicColorFabric.MOD_ID, path), type);
    }
}
