// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.block.chroma.ChromaBlock;
import com.viccolor.viccolor.block.chroma.ChromaBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class VicColorBlocks {

    public static final ResourceKey<Block> DECORATIVE_END_GATEWAY_KEY = blockKey("decorative_end_gateway");
    public static final ResourceKey<Block> DECORATIVE_END_GATEWAY_SOLID_KEY = blockKey("decorative_end_gateway_solid");
    public static final ResourceKey<Block> CHROMA_BLOCK_KEY = blockKey("chroma_block");

    public static final Block DECORATIVE_END_GATEWAY = registerBlock(
            DECORATIVE_END_GATEWAY_KEY,
            new DecorativeEndGatewayBlock(
                    BlockBehaviour.Properties.of()
                            .setId(DECORATIVE_END_GATEWAY_KEY)
                            .mapColor(MapColor.COLOR_BLACK)
                            .noCollision()
                            .lightLevel(state -> 15)
                            .strength(3.0F, 6.0F)
                            .pushReaction(PushReaction.BLOCK)));
    public static final Block DECORATIVE_END_GATEWAY_SOLID = registerBlock(
            DECORATIVE_END_GATEWAY_SOLID_KEY,
            new DecorativeEndGatewaySolidBlock(
                    BlockBehaviour.Properties.of()
                            .setId(DECORATIVE_END_GATEWAY_SOLID_KEY)
                            .mapColor(MapColor.COLOR_BLACK)
                            .lightLevel(state -> 15)
                            .strength(3.0F, 6.0F)
                            .pushReaction(PushReaction.BLOCK)));
    public static final Block CHROMA_BLOCK = registerBlock(CHROMA_BLOCK_KEY, new ChromaBlock(
            BlockBehaviour.Properties.of()
                    .setId(CHROMA_BLOCK_KEY)
                    .mapColor(MapColor.NONE)
                    .strength(0.5F)
                    .pushReaction(PushReaction.NORMAL)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)));

    public static final BlockEntityType<DecorativeEndGatewayBlockEntity> DECORATIVE_END_GATEWAY_BE =
            registerBlockEntity(
                    "decorative_end_gateway",
                    FabricBlockEntityTypeBuilder.create(
                                    DecorativeEndGatewayBlockEntity::new,
                                    DECORATIVE_END_GATEWAY,
                                    DECORATIVE_END_GATEWAY_SOLID)
                            .build());

    public static final BlockEntityType<ChromaBlockEntity> CHROMA_BLOCK_BE =
            registerBlockEntity(
                    "chroma_block",
                    FabricBlockEntityTypeBuilder.create(ChromaBlockEntity::new, CHROMA_BLOCK).build());

    private VicColorBlocks() {}

    public static void register() {
        // static initializers perform registration
    }

    private static ResourceKey<Block> blockKey(String path) {
        return ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, path));
    }

    private static Block registerBlock(ResourceKey<Block> key, Block block) {
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityType<T> registerBlockEntity(
            String path, BlockEntityType<T> type) {
        return Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, path), type);
    }
}
