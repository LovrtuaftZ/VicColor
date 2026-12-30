// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.viccolor.viccolor.vicparticle.VicParticleAttach;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 托管粒子 alpha=0 时跳过 GPU 绘制（逻辑仍由 VicParticleManager 更新）。
 * <p>须注入 {@link SingleQuadParticle#render}：基类 {@link net.minecraft.client.particle.Particle#render}
 * 为 abstract，向 abstract 方法 @Inject 会在 mixin 准备阶段 NPE，导致客户端无法启动。
 */
@Mixin(SingleQuadParticle.class)
public abstract class ParticleRenderMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void viccolor$skipInvisibleManaged(
            VertexConsumer buffer, Camera camera, float partialTick, CallbackInfo ci) {
        Object handle = ((VicParticleAttach) this).viccolor$getVicHandle();
        if (handle != null) {
            float alpha = ((ParticleAccessor) this).viccolor$getAlpha();
            if (alpha <= 0f) {
                ci.cancel();
            }
        }
    }
}
