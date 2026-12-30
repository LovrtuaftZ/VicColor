// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vfx.FxRenderer;
import com.viccolor.viccolor.vfx.FxFrameLog;
import net.minecraft.client.renderer.GameRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class FxRenderMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void viccolor$start(float partial, long time, boolean level, CallbackInfo ci) {
        FxFrameLog.render(true);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void viccolor$end(float partial, long time, boolean level, CallbackInfo ci) {
        FxFrameLog.render(false);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void viccolor$stage(float partial, long time, PoseStack stack, CallbackInfo ci) {
        FxRenderer.afterWorld();
    }
}
