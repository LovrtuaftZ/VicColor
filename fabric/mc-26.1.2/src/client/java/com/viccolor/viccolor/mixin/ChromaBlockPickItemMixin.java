// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlockMiddleClickHandler;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 手持色度块时禁止中键拾取方块/实体，避免与颜色编辑器冲突。 */
@Mixin(MultiPlayerGameMode.class)
public class ChromaBlockPickItemMixin {

    @Inject(method = "handlePickItemFromBlock", at = @At("HEAD"), cancellable = true)
    private void viccolor$skipPickBlockWhenEditingChroma(BlockPos pos, boolean includeData, CallbackInfo ci) {
        if (ChromaBlockMiddleClickHandler.holdsChromaBlockItem(
                net.minecraft.client.Minecraft.getInstance().player)) {
            ci.cancel();
        }
    }

    @Inject(method = "handlePickItemFromEntity", at = @At("HEAD"), cancellable = true)
    private void viccolor$skipPickEntityWhenEditingChroma(Entity entity, boolean includeData, CallbackInfo ci) {
        if (ChromaBlockMiddleClickHandler.holdsChromaBlockItem(
                net.minecraft.client.Minecraft.getInstance().player)) {
            ci.cancel();
        }
    }
}
