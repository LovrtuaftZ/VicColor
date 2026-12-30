// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import net.minecraft.core.particles.SimpleParticleType;

/** 主线程在仿真步复制的发射器状态，供 worker 执行 Python {@code emit(ctx)}。 */
public record EmitterSnapshot(
        long emitterId,
        String effectId,
        SimpleParticleType particleType,
        double originX,
        double originY,
        double originZ,
        int maxTicks,
        int age,
        long seed,
        long scriptTick,
        int simHz) {}
