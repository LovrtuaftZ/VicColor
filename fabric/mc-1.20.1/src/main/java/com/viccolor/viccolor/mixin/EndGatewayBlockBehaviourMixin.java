// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.DecorativeEndGatewayAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.class)
public class EndGatewayBlockBehaviourMixin {

    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void viccolor$solidCollisionShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context,
            CallbackInfoReturnable<VoxelShape> cir) {
        if (!(state.getBlock() instanceof EndGatewayBlock)) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (DecorativeEndGatewayAccess.isSolid(blockEntity)) {
            cir.setReturnValue(Shapes.block());
        }
    }

    @Inject(method = "getInteractionShape", at = @At("HEAD"), cancellable = true)
    private void viccolor$solidInteractionShape(
            BlockState state, BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        if (!(state.getBlock() instanceof EndGatewayBlock)) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (DecorativeEndGatewayAccess.isSolid(blockEntity)) {
            cir.setReturnValue(Shapes.block());
        }
    }

    @Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
    private void viccolor$solidOutlineShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context,
            CallbackInfoReturnable<VoxelShape> cir) {
        if (!(state.getBlock() instanceof EndGatewayBlock)) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (DecorativeEndGatewayAccess.isSolid(blockEntity)) {
            cir.setReturnValue(Shapes.block());
        }
    }
}
