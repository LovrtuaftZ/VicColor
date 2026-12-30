// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.DecorativeEndGatewayAccess;
import com.viccolor.viccolor.preset.VicColorItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public class EndGatewayBlockMixin {

    @Inject(method = "getCloneItemStack", at = @At("HEAD"), cancellable = true)
    private void viccolor$decorativePickBlock(
            BlockGetter level,
            BlockPos pos,
            BlockState state,
            CallbackInfoReturnable<ItemStack> cir) {
        if (!(((Block) (Object) this) instanceof EndGatewayBlock)) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (DecorativeEndGatewayAccess.isDecorative(blockEntity)) {
            if (DecorativeEndGatewayAccess.isSolid(blockEntity)) {
                cir.setReturnValue(new ItemStack(VicColorItems.DECORATIVE_END_GATEWAY_SOLID_ITEM.get()));
            } else {
                cir.setReturnValue(new ItemStack(VicColorItems.DECORATIVE_END_GATEWAY_ITEM.get()));
            }
        }
    }
}
