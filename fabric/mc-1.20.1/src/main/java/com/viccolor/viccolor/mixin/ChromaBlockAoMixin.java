// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures ambient-occlusion and smooth-lighting queries never treat chroma blocks as solid occluders,
 * even if another rendering backend bypasses {@link ChromaBlock#isSolidRender}.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public class ChromaBlockAoMixin {

    @Inject(method = "isSolidRender", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaNotSolidForAo(
            BlockGetter level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockState state = (BlockState) (Object) this;
        if (state.getBlock() instanceof ChromaBlock) {
            cir.setReturnValue(false);
        }
    }
}
