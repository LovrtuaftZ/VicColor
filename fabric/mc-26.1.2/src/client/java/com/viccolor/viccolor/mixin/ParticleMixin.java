// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.vicparticle.VicParticleAttach;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * VicColor 托管粒子：跳过原版 tick，由 {@link com.viccolor.viccolor.vicparticle.VicParticleManager} 在每客户端刻
 * START 统一写入位置。
 */
@Mixin(Particle.class)
public abstract class ParticleMixin implements VicParticleAttach {

    @Unique
    private Object viccolor$vicHandle;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void viccolor$cancelTickWhenManaged(CallbackInfo ci) {
        if (viccolor$vicHandle != null) {
            ci.cancel();
        }
    }

    @Override
    public void viccolor$setVicHandle(Object handle) {
        this.viccolor$vicHandle = handle;
    }

    @Override
    public Object viccolor$getVicHandle() {
        return viccolor$vicHandle;
    }
}
