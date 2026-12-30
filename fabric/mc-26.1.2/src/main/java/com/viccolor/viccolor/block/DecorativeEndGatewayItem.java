// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/**
 * Places {@link net.minecraft.world.level.block.Blocks#END_GATEWAY} so Iris/shader packs apply the same
 * end-gateway rendering as vanilla; teleport is disabled via {@link com.viccolor.viccolor.mixin.TheEndGatewayBlockEntityMixin}.
 */
public class DecorativeEndGatewayItem extends BlockItem {

    public DecorativeEndGatewayItem(Properties properties) {
        this(Blocks.END_GATEWAY, properties);
    }

    protected DecorativeEndGatewayItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected boolean updateCustomBlockEntityTag(
            BlockPos pos,
            Level level,
            @Nullable Player player,
            ItemStack stack,
            BlockState state) {
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof TheEndGatewayBlockEntity gateway) {
                DecorativeEndGatewayAccess.mark(gateway);
                gateway.setChanged();
            }
        }
        return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
    }
}
