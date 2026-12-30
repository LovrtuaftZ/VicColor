// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import net.minecraft.client.Minecraft;
import com.viccolor.viccolor.vfx.FxFrameLog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FxFrameTimeMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void viccolor$frameStart(boolean advance, CallbackInfo ci) { FxFrameLog.begin(); }

    @Inject(method = "runTick", at = @At("RETURN"))
    private void viccolor$frameEnd(boolean advance, CallbackInfo ci) { FxFrameLog.end(); }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"), require = 0)
    private void viccolor$renderStart(boolean advance, CallbackInfo ci) { FxFrameLog.render(true); }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V",
            shift = At.Shift.AFTER), require = 0)
    private void viccolor$renderEnd(boolean advance, CallbackInfo ci) { FxFrameLog.render(false); }
}
