// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.viccolor.viccolor.vfx.FxFrameLog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep swap time separate from effect rendering and the frame cap. */
@Mixin(value = RenderSystem.class, remap = false)
abstract class FxPresentTimeMixin {
    private static final String SWAP = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V";

    @Inject(method = "flipFrame", at = @At(value = "INVOKE", target = SWAP), require = 0)
    private static void viccolor$beforeSwap(long window, CallbackInfo ci) { FxFrameLog.present(true); }

    @Inject(method = "flipFrame", at = @At(value = "INVOKE", target = SWAP, shift = At.Shift.AFTER), require = 0)
    private static void viccolor$afterSwap(long window, CallbackInfo ci) { FxFrameLog.present(false); }
}
