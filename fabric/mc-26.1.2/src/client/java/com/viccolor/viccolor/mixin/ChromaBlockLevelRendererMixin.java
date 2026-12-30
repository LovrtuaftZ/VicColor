// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlock;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class ChromaBlockLevelRendererMixin {

    @Shadow
    private Minecraft minecraft;

    @Shadow
    private ClientLevel level;

    /**
     * 26.1.2 方块描边改为 {@code extractBlockOutline} + {@code BlockOutlineRenderState} 管线；
     * 在提取阶段跳过 Chroma 方块，避免显示默认碰撞箱描边。
     */
    @Inject(method = "extractBlockOutline", at = @At("HEAD"), cancellable = true)
    private void viccolor$skipChromaBlockOutline(Camera camera, LevelRenderState levelRenderState, CallbackInfo ci) {
        if (!(this.minecraft.hitResult instanceof BlockHitResult blockHitResult)
                || blockHitResult.getType() == HitResult.Type.MISS) {
            return;
        }
        BlockPos pos = blockHitResult.getBlockPos();
        BlockState state = this.level.getBlockState(pos);
        if (state.getBlock() instanceof ChromaBlock) {
            levelRenderState.blockOutlineRenderState = null;
            ci.cancel();
        }
    }
}
