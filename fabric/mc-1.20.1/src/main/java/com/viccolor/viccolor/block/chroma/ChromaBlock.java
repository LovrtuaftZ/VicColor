// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.preset.VicColorItems;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class ChromaBlock extends BaseEntityBlock {

    public static final EnumProperty<ChromaVariant> COLOR =
            EnumProperty.create("color", ChromaVariant.class);

    public ChromaBlock() {
        super(
                Properties.of()
                        .mapColor(MapColor.NONE)
                        .strength(0.5F)
                        .pushReaction(PushReaction.NORMAL)
                        .noOcclusion()
                        .isViewBlocking((state, level, pos) -> false)
                        .isSuffocating((state, level, pos) -> false));
        registerDefaultState(stateDefinition.any().setValue(COLOR, ChromaVariant.GREEN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChromaBlockEntity(pos, state);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Suppress break particles for clean chroma-key capture.
    }

    /** Used by {@code ChromaBlockLivingEntityMixin} to suppress fall-landing block dust. */
    public static boolean suppressesBlockParticles(BlockState state) {
        return state.getBlock() instanceof ChromaBlock;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack stack = new ItemStack(VicColorItems.CHROMA_BLOCK_ITEM);
        BlockEntity blockEntity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (blockEntity instanceof ChromaBlockEntity chromaBlockEntity) {
            ChromaBlockItemData.setColorSelection(stack, chromaBlockEntity.getColorSelection());
        } else {
            ChromaBlockItemData.setColorSelection(
                    stack, ChromaColorSelection.preset(state.getValue(COLOR)));
        }
        return Collections.singletonList(stack);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(VicColorItems.CHROMA_BLOCK_ITEM);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof ChromaBlockEntity chromaBlockEntity) {
            ChromaBlockItemData.setColorSelection(stack, chromaBlockEntity.getColorSelection());
        } else {
            ChromaBlockItemData.setColorSelection(
                    stack, ChromaColorSelection.preset(state.getValue(COLOR)));
        }
        return stack;
    }
}
