// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.block.VicColorBlocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

public final class ChromaBlockItemData {

    public static final String TAG_COLOR = "ChromaColor";
    public static final String TAG_CUSTOM_RGB = "ChromaCustomRgb";

    private ChromaBlockItemData() {}

    public static ChromaColorSelection getColorSelection(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_COLOR)) {
            String name = tag.getString(TAG_COLOR);
            if ("custom".equals(name) && tag.contains(TAG_CUSTOM_RGB)) {
                return ChromaColorSelection.custom(tag.getInt(TAG_CUSTOM_RGB));
            }
            return ChromaColorSelection.preset(ChromaVariant.byName(name));
        }
        return ChromaColorSelection.preset(ChromaVariant.GREEN);
    }

    /** @deprecated Use {@link #getColorSelection(ItemStack)} */
    @Deprecated
    public static ChromaVariant getColor(ItemStack stack) {
        return getColorSelection(stack).blockVariant();
    }

    public static void setColorSelection(ItemStack stack, ChromaColorSelection selection) {
        CompoundTag tag = stack.getOrCreateTag();
        if (selection.isCustom()) {
            tag.putString(TAG_COLOR, "custom");
            tag.putInt(TAG_CUSTOM_RGB, selection.getRgb());
            CompoundTag blockEntityTag = new CompoundTag();
            blockEntityTag.putInt(TAG_CUSTOM_RGB, selection.getRgb());
            BlockItem.setBlockEntityData(stack, VicColorBlocks.CHROMA_BLOCK_BE, blockEntityTag);
            return;
        }
        tag.putString(TAG_COLOR, selection.getPreset().getSerializedName());
        tag.remove(TAG_CUSTOM_RGB);
        BlockItem.setBlockEntityData(stack, VicColorBlocks.CHROMA_BLOCK_BE, new CompoundTag());
    }

    /** @deprecated Use {@link #setColorSelection(ItemStack, ChromaColorSelection)} */
    @Deprecated
    public static void setColor(ItemStack stack, ChromaVariant variant) {
        setColorSelection(stack, ChromaColorSelection.preset(variant));
    }

    public static boolean isChromaBlockItem(ItemStack stack) {
        return stack.getItem() instanceof ChromaBlockItem;
    }
}
