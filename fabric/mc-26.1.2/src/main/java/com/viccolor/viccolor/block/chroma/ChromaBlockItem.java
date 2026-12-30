// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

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
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay displayComponent,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        ChromaColorSelection selection = ChromaBlockItemData.getColorSelection(stack);
        if (selection.isCustom()) {
            tooltipAdder.accept(
                    Component.translatable(
                            "chroma.viccolor.custom",
                            selection.getRed(),
                            selection.getGreen(),
                            selection.getBlue()));
            return;
        }
        tooltipAdder.accept(Component.translatable(selection.getPreset().getTranslationKey()));
    }
}
