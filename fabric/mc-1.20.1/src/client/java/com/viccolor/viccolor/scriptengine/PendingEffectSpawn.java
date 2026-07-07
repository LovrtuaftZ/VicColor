package com.viccolor.viccolor.scriptengine;

import net.minecraft.core.particles.SimpleParticleType;

/** 引擎尚未就绪时暂存的发射器创建请求。 */
public record PendingEffectSpawn(
        String effectId,
        SimpleParticleType particleType,
        double originX,
        double originY,
        double originZ,
        int maxTicks) {}
