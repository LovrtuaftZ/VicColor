// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class ChromaBlockItem extends BlockItem {

    public ChromaBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    @Nullable
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        if (state == null) {
            return null;
        }
        ChromaColorSelection selection = ChromaBlockItemData.getColorSelection(context.getItemInHand());
        return state.setValue(ChromaBlock.COLOR, selection.blockVariant());
    }

    @Override
    protected boolean updateCustomBlockEntityTag(
            BlockPos pos,
            Level level,
            @Nullable Player player,
            ItemStack stack,
            BlockState state) {
        if (!level.isClientSide) {
            ChromaColorSelection selection = ChromaBlockItemData.getColorSelection(stack);
            BlockState current = level.getBlockState(pos);
            BlockState colored = current.setValue(ChromaBlock.COLOR, selection.blockVariant());
            if (colored != current) {
                level.setBlock(pos, colored, Block.UPDATE_ALL);
            }
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ChromaBlockEntity chromaBlockEntity) {
                chromaBlockEntity.applyColorSelection(selection);
            }
        }
        return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            @Nullable Level level,
            List<Component> tooltip,
            TooltipFlag flag) {
        ChromaColorSelection selection = ChromaBlockItemData.getColorSelection(stack);
        if (selection.isCustom()) {
            tooltip.add(
                    Component.translatable(
                            "chroma.viccolor.custom",
                            selection.getRed(),
                            selection.getGreen(),
                            selection.getBlue()));
            return;
        }
        tooltip.add(Component.translatable(selection.getPreset().getTranslationKey()));
    }
}
