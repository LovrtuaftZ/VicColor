// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.block.VicColorBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class ChromaBlockEntity extends BlockEntity {

    private int customRgb = ChromaVariant.GREEN.packRgb();

    public ChromaBlockEntity(BlockPos pos, BlockState state) {
        super(VicColorBlocks.CHROMA_BLOCK_BE, pos, state);
    }

    public ChromaVariant getVariant() {
        return getBlockState().getValue(ChromaBlock.COLOR);
    }

    public ChromaColorSelection getColorSelection() {
        ChromaVariant variant = getVariant();
        if (variant == ChromaVariant.CUSTOM) {
            return ChromaColorSelection.custom(customRgb);
        }
        return ChromaColorSelection.preset(variant);
    }

    public void applyColorSelection(ChromaColorSelection selection) {
        if (selection.isCustom()) {
            customRgb = selection.getRgb();
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (getVariant() == ChromaVariant.CUSTOM) {
            tag.putInt(ChromaBlockItemData.TAG_CUSTOM_RGB, customRgb);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(ChromaBlockItemData.TAG_CUSTOM_RGB)) {
            customRgb = tag.getInt(ChromaBlockItemData.TAG_CUSTOM_RGB) & 0xFFFFFF;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
