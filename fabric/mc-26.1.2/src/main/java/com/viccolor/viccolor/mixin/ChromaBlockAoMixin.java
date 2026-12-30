// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 色度块不参与光照遮挡 / AO / 阴影计算，避免影响周围方块（视频抠像用途）。
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public class ChromaBlockAoMixin {

    private BlockState viccolor$self() {
        return (BlockState) (Object) this;
    }

    private boolean viccolor$isChroma() {
        return viccolor$self().getBlock() instanceof ChromaBlock;
    }

    @Inject(method = "isSolidRender", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaNotSolidForAo(CallbackInfoReturnable<Boolean> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isSolid", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaNotSolid(CallbackInfoReturnable<Boolean> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "canOcclude", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaCannotOcclude(CallbackInfoReturnable<Boolean> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "useShapeForLightOcclusion", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaNoLightOcclusionShape(CallbackInfoReturnable<Boolean> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getFaceOcclusionShape", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaNoFaceOcclusion(
            Direction direction, CallbackInfoReturnable<VoxelShape> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(Shapes.empty());
        }
    }

    @Inject(method = "getOcclusionShape", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaNoOcclusionShape(CallbackInfoReturnable<VoxelShape> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(Shapes.empty());
        }
    }

    @Inject(method = "emissiveRendering", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaEmissive(
            BlockGetter level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true)
    private void viccolor$chromaFullBrightness(
            BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (viccolor$isChroma()) {
            cir.setReturnValue(1.0F);
        }
    }
}
