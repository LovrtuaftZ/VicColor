// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.preset.VicColorItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Decorative end gateway with a full-block collision box. */
public class DecorativeEndGatewaySolidBlock extends AbstractDecorativeEndGatewayBlock {

    public DecorativeEndGatewaySolidBlock() {
        super(
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .lightLevel(state -> 15)
                        .strength(3.0F, 6.0F)
                        .pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected Item dropItem() {
        return VicColorItems.DECORATIVE_END_GATEWAY_SOLID_ITEM.get();
    }

    /**
     * Legacy {@code viccolor:decorative_end_gateway_solid} block id; new placements use
     * {@link DecorativeEndGatewaySolidItem} ({@code minecraft:end_gateway} + solid flag).
     */
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            DecorativeEndGatewayAccess.markSolid(blockEntity);
            if (blockEntity != null) {
                blockEntity.setChanged();
            }
        }
    }
}
