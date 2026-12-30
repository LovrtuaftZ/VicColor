// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vfx.FxRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Procedural vertex IDs cannot be passed to an Iris terrain or textured-particle shader.
 * Flush after its final world composite and before the HUD projection replaces the camera. */
@Mixin(GameRenderer.class)
abstract class FxGameRendererMixin {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel("
                    + "Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;"
                    + "ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;"
                    + "Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z"
                    + "Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;)V"), require = 1)
    private void viccolor$afterWorld(DeltaTracker tracker, CallbackInfo ci) {
        FxRenderer.afterWorld();
    }
}
