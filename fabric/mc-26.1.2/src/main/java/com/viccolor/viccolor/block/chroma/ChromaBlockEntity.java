// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.block.VicColorBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
        if (getVariant() == ChromaVariant.CUSTOM) {
            view.putInt(ChromaBlockItemData.TAG_CUSTOM_RGB, customRgb);
        }
    }

    @Override
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        customRgb = view.getIntOr(ChromaBlockItemData.TAG_CUSTOM_RGB, customRgb) & 0xFFFFFF;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
