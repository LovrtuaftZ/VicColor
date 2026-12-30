// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlock;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side fallback: suppress block dust when the particle state is a {@link ChromaBlock}.
 * Server-side suppression lives in {@link ChromaBlockLivingEntityMixin}.
 */
@Mixin(ParticleEngine.class)
public class ChromaBlockParticleEngineMixin {

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void viccolor$skipChromaBlockParticles(
            ParticleOptions options,
            double x,
            double y,
            double z,
            double xSpeed,
            double ySpeed,
            double zSpeed,
            CallbackInfoReturnable<Particle> cir) {
        if (options instanceof BlockParticleOption blockParticle
                && ChromaBlock.suppressesBlockParticles(blockParticle.getState())) {
            cir.setReturnValue(null);
        }
    }
}
