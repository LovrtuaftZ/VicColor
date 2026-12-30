// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.block.VicColorBlocks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TypedEntityData;

public final class ChromaBlockItemData {

    public static final String TAG_COLOR = "ChromaColor";
    public static final String TAG_CUSTOM_RGB = "ChromaCustomRgb";

    private ChromaBlockItemData() {}

    private static CompoundTag getCustomTag(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        return customData != null ? customData.copyTag() : null;
    }

    private static void setCustomTag(ItemStack stack, CompoundTag tag) {
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
    }

    private static void setBlockEntityData(ItemStack stack, CompoundTag blockEntityTag) {
        if (blockEntityTag.isEmpty()) {
            stack.remove(DataComponents.BLOCK_ENTITY_DATA);
            return;
        }
        stack.set(
                DataComponents.BLOCK_ENTITY_DATA,
                TypedEntityData.of(VicColorBlocks.CHROMA_BLOCK_BE, blockEntityTag));
    }

    public static ChromaColorSelection getColorSelection(ItemStack stack) {
        CompoundTag tag = getCustomTag(stack);
        if (tag != null && tag.contains(TAG_COLOR)) {
            String name = tag.getString(TAG_COLOR).orElse("");
            if ("custom".equals(name) && tag.contains(TAG_CUSTOM_RGB)) {
                return ChromaColorSelection.custom(tag.getInt(TAG_CUSTOM_RGB).orElse(0));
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
        CompoundTag tag = getCustomTag(stack);
        if (tag == null) {
            tag = new CompoundTag();
        }
        if (selection.isCustom()) {
            tag.putString(TAG_COLOR, "custom");
            tag.putInt(TAG_CUSTOM_RGB, selection.getRgb());
            CompoundTag blockEntityTag = new CompoundTag();
            blockEntityTag.putInt(TAG_CUSTOM_RGB, selection.getRgb());
            setCustomTag(stack, tag);
            setBlockEntityData(stack, blockEntityTag);
            return;
        }
        tag.putString(TAG_COLOR, selection.getPreset().getSerializedName());
        tag.remove(TAG_CUSTOM_RGB);
        setCustomTag(stack, tag);
        setBlockEntityData(stack, new CompoundTag());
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
