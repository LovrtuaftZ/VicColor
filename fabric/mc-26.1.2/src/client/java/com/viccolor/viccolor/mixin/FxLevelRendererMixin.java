// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.viccolor.viccolor.vfx.FxRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Insert one depth-tested world pass after clouds/transparency, before debug overlays may clear depth. */
@Mixin(LevelRenderer.class)
abstract class FxLevelRendererMixin {
    @Shadow @Final private LevelTargetBundle targets;
    @Shadow @Final private RenderBuffers renderBuffers;

    @Inject(method = "addLateDebugPass", at = @At("HEAD"), require = 1)
    private void viccolor$addLightPass(FrameGraphBuilder graph, CameraRenderState camera,
                                       GpuBufferSlice fog, Matrix4fc view, CallbackInfo ci) {
        FxRenderer.enqueue(graph, targets, renderBuffers, camera, fog);
    }
}
