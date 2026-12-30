// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vfx.FxRenderer;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class FxLevelPassMixin {
    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void viccolor$world(PoseStack pose, float partial, long time, boolean outlines,
            Camera camera, GameRenderer game, LightTexture light, Matrix4f projection, CallbackInfo ci) {
        VicParticleSequenceRenderer.render(pose, camera);
        FxRenderer.world(camera, pose.last().pose(), projection, partial);
    }
}
