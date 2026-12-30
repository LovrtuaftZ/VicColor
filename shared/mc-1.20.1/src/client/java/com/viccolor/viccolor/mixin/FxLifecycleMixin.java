// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vfx.FxClient;
import com.viccolor.viccolor.vfx.FxFrameLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** updateLevelInEngines receives null on detach. Network disconnect can run without a GL context. */
@Mixin(Minecraft.class)
abstract class FxLifecycleMixin {
    @Inject(method = "updateLevelInEngines", at = @At("RETURN"))
    private void viccolor$level(ClientLevel level, CallbackInfo ci) {
        FxClient.levelChanged(level != null);
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void viccolor$stop(CallbackInfo ci) { FxClient.stop(); }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void viccolor$beginFrame(boolean render, CallbackInfo ci) { FxFrameLog.begin(); }

    @Inject(method = "runTick", at = @At("RETURN"))
    private void viccolor$endFrame(boolean render, CallbackInfo ci) { FxFrameLog.end(); }
}
