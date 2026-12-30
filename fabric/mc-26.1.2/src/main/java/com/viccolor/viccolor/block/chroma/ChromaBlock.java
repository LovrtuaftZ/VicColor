// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.serialization.MapCodec;
import com.viccolor.viccolor.preset.VicColorItems;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class ChromaBlock extends BaseEntityBlock {

    public static final EnumProperty<ChromaVariant> COLOR =
            EnumProperty.create("color", ChromaVariant.class);

    public static final MapCodec<ChromaBlock> CODEC = simpleCodec(ChromaBlock::new);

    public ChromaBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COLOR, ChromaVariant.GREEN));
    }

    @Override
    protected MapCodec<? extends ChromaBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return Shapes.empty();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChromaBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            ChromaColorSelection selection = ChromaBlockItemData.getColorSelection(stack);
            BlockState current = level.getBlockState(pos);
            BlockState colored = current.setValue(COLOR, selection.blockVariant());
            if (colored != current) {
                level.setBlock(pos, colored, Block.UPDATE_ALL);
            }
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ChromaBlockEntity chromaBlockEntity) {
                chromaBlockEntity.applyColorSelection(selection);
            }
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Suppress break particles for clean chroma-key capture.
        return state;
    }

    /** Used by {@code ChromaBlockLivingEntityMixin} to suppress fall-landing block dust. */
    public static boolean suppressesBlockParticles(BlockState state) {
        return state.getBlock() instanceof ChromaBlock;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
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
    protected ItemStack getCloneItemStack(
            LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        ItemStack stack = new ItemStack(VicColorItems.CHROMA_BLOCK_ITEM);
        if (includeData) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ChromaBlockEntity chromaBlockEntity) {
                ChromaBlockItemData.setColorSelection(stack, chromaBlockEntity.getColorSelection());
            } else {
                ChromaBlockItemData.setColorSelection(
                        stack, ChromaColorSelection.preset(state.getValue(COLOR)));
            }
        }
        return stack;
    }
}
