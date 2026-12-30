// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlockMiddleClickHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class ChromaBlockMinecraftPickBlockMixin {

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void viccolor$openChromaBlockEditorOnMiddleClick(CallbackInfo ci) {
        if (ChromaBlockMiddleClickHandler.handleMiddleClick()) {
            ci.cancel();
        }
    }
}
