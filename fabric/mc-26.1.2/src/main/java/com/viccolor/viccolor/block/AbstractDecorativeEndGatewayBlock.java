// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

abstract class AbstractDecorativeEndGatewayBlock extends EndGatewayBlock {

    protected AbstractDecorativeEndGatewayBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    protected abstract Item dropItem();

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DecorativeEndGatewayBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(
                type,
                VicColorBlocks.DECORATIVE_END_GATEWAY_BE,
                DecorativeEndGatewayBlockEntity::tick);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            DecorativeEndGatewayAccess.mark(blockEntity);
            if (blockEntity != null) {
                blockEntity.setChanged();
            }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof DecorativeEndGatewayBlockEntity gateway) {
            int faceCount = gateway.getParticleAmount();
            for (int i = 0; i < faceCount; i++) {
                double x = pos.getX() + random.nextDouble();
                double y = pos.getY() + random.nextDouble();
                double z = pos.getZ() + random.nextDouble();
                double vx = (random.nextDouble() - 0.5D) * 0.5D;
                double vy = (random.nextDouble() - 0.5D) * 0.5D;
                double vz = (random.nextDouble() - 0.5D) * 0.5D;
                int axis = random.nextInt(2) * 2 - 1;
                if (random.nextBoolean()) {
                    z = pos.getZ() + 0.5D + 0.25D * axis;
                    vz = random.nextFloat() * 2.0F * axis;
                } else {
                    x = pos.getX() + 0.5D + 0.25D * axis;
                    vx = random.nextFloat() * 2.0F * axis;
                }
                level.addParticle(ParticleTypes.PORTAL, x, y, z, vx, vy, vz);
            }
        }
    }

    @Override
    protected ItemStack getCloneItemStack(
            LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(dropItem());
    }
}
