// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.TracyFrameCapture;
import com.viccolor.viccolor.vfx.FxFrameLog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
abstract class FxPresentTimeMixin {
    @Inject(method = "flipFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/GpuDevice;presentFrame()V"), require = 0)
    private static void viccolor$startPresent(TracyFrameCapture capture, CallbackInfo ci) { FxFrameLog.present(true); }

    @Inject(method = "flipFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/GpuDevice;presentFrame()V", shift = At.Shift.AFTER), require = 0)
    private static void viccolor$endPresent(TracyFrameCapture capture, CallbackInfo ci) { FxFrameLog.present(false); }
}
