// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vicparticle.VicParticleAttach;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 托管粒子 alpha=0 时跳过 GPU 绘制（逻辑仍由 VicParticleManager 更新）。
 * <p>MC 26.1 粒子绘制改在 {@link SingleQuadParticle#extract} 阶段收集四边形。
 */
@Mixin(SingleQuadParticle.class)
public abstract class ParticleRenderMixin {

    @Inject(
            method =
                    "extract(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;Lnet/minecraft/client/Camera;F)V",
            at = @At("HEAD"),
            cancellable = true)
    private void viccolor$skipInvisibleManaged(
            net.minecraft.client.renderer.state.level.QuadParticleRenderState state,
            Camera camera,
            float partialTick,
            CallbackInfo ci) {
        Object handle = ((VicParticleAttach) this).viccolor$getVicHandle();
        if (handle != null) {
            float alpha = ((SingleQuadParticleAccessor) this).viccolor$getAlpha();
            if (alpha <= 0f) {
                ci.cancel();
            }
        }
    }
}
