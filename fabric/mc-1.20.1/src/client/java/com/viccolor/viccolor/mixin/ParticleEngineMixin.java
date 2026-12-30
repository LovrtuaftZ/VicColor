// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleRenderer;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuRenderRouting;
import com.viccolor.viccolor.vicparticle.refresh.VicRefreshPointRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在原版粒子 {@code popPose} 之前绘制 VicColor 粒子（仅 Iris 光影）。无光影时改由
 * {@link net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents#LAST} 在云层合成之后绘制。
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;F)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V",
                            shift = At.Shift.BEFORE))
    private void viccolor$beforeModelViewPop(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            LightTexture lightTexture,
            Camera camera,
            float partialTick,
            CallbackInfo ci) {
        if (!VicGpuRenderRouting.useParticleEnginePass()) {
            return;
        }
        VicRefreshPointRenderer.renderInParticlePass(poseStack, camera, partialTick);
        VicGpuParticleRenderer.renderInParticlePass(poseStack, camera, partialTick);
    }
}
