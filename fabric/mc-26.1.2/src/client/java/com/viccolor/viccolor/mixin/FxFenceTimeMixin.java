// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vfx.FxFrameLog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional GL observation only. Never change the timeout, wait result, or backend. */
@Pseudo
@Mixin(targets = "com.mojang.blaze3d.opengl.GlFence", remap = false)
abstract class FxFenceTimeMixin {
    @Inject(method = "awaitCompletion", at = @At("HEAD"), require = 0)
    private void viccolor$startWait(CallbackInfoReturnable<Boolean> ci) { FxFrameLog.fence(true); }

    @Inject(method = "awaitCompletion", at = @At("RETURN"), require = 0)
    private void viccolor$endWait(CallbackInfoReturnable<Boolean> ci) { FxFrameLog.fence(false); }
}
