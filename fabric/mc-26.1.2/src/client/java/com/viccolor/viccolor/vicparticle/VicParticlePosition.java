// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.mixin.ParticleAccessor;
import net.minecraft.client.particle.Particle;

/**
 * 托管粒子跳过原版 {@link Particle#tick()} 时不会执行 {@code xo = x}，渲染仍用
 * {@code lerp(partialTick, xo, x)}，会导致从出生点拉到当前位置的鬼畜插值。写入新位置前须同步上一帧坐标。
 */
public final class VicParticlePosition {

    private VicParticlePosition() {}

    public static void setWorldPosition(Particle particle, double x, double y, double z) {
        ParticleAccessor accessor = (ParticleAccessor) particle;
        accessor.viccolor$setXo(accessor.viccolor$getX());
        accessor.viccolor$setYo(accessor.viccolor$getY());
        accessor.viccolor$setZo(accessor.viccolor$getZ());
        particle.setPos(x, y, z);
    }
}
