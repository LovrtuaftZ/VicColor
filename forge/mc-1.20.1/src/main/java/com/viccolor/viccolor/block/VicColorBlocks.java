// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.VicColorMod;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class VicColorBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, VicColorMod.MOD_ID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, VicColorMod.MOD_ID);

    /** Legacy block id; prefer placing {@code minecraft:end_gateway} via {@link DecorativeEndGatewayItem}. */
    public static final RegistryObject<Block> DECORATIVE_END_GATEWAY =
            BLOCKS.register("decorative_end_gateway", DecorativeEndGatewayBlock::new);

    public static final RegistryObject<Block> DECORATIVE_END_GATEWAY_SOLID =
            BLOCKS.register("decorative_end_gateway_solid", DecorativeEndGatewaySolidBlock::new);

    public static final RegistryObject<BlockEntityType<DecorativeEndGatewayBlockEntity>> DECORATIVE_END_GATEWAY_BE =
            BLOCK_ENTITIES.register(
                    "decorative_end_gateway",
                    () ->
                            BlockEntityType.Builder.of(
                                            DecorativeEndGatewayBlockEntity::new,
                                            DECORATIVE_END_GATEWAY.get(),
                                            DECORATIVE_END_GATEWAY_SOLID.get())
                                    .build(null));

    private VicColorBlocks() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
