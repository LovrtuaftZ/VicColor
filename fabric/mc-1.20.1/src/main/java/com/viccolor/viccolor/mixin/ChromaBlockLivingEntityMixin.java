// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.chroma.ChromaBlock;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Suppresses block dust when entities land on {@link ChromaBlock}. The block model still declares a
 * vanilla particle texture for item icons, but chroma-key floors must stay visually clean.
 */
@Mixin(LivingEntity.class)
public abstract class ChromaBlockLivingEntityMixin {

    @Redirect(
            method = "checkFallDamage",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private int viccolor$suppressChromaFallParticles(
            ServerLevel level,
            ParticleOptions particleData,
            double x,
            double y,
            double z,
            int count,
            double offsetX,
            double offsetY,
            double offsetZ,
            double speed) {
        if (particleData instanceof BlockParticleOption blockParticle
                && ChromaBlock.suppressesBlockParticles(blockParticle.getState())) {
            return 0;
        }
        return level.sendParticles(
                particleData, x, y, z, count, offsetX, offsetY, offsetZ, speed);
    }
}
