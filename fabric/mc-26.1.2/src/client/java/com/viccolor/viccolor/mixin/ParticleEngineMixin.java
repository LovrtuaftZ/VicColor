// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleExtractBridge;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC 26.1：在 {@link ParticleEngine#extract} 末尾将 VicColor 粒子写入 {@link ParticlesRenderState}。 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Inject(
            method =
                    "extract(Lnet/minecraft/client/renderer/state/level/ParticlesRenderState;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/Camera;F)V",
            at = @At("RETURN"))
    private void viccolor$extractVicColorParticles(
            ParticlesRenderState particlesRenderState,
            Frustum frustum,
            Camera camera,
            float partialTick,
            CallbackInfo ci) {
        VicGpuParticleExtractBridge.extract(particlesRenderState, camera, partialTick);
    }
}
