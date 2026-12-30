// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.particles.SimpleParticleType;

/** 活动中的 Python 发射器实例。每 tick 调用一次 {@code emit(ctx)}，不在粒子级别调用 Python。 */
public final class ScriptEmitter {

    private static final AtomicLong NEXT_EMITTER_ID = new AtomicLong(1);

    private final long emitterId;
    private final String effectId;
    private final SimpleParticleType particleType;
    private final double originX;
    private final double originY;
    private final double originZ;
    private final int maxTicks;
    private int age;
    private final long seed;
    private ParticleEmitMode emitMode = ParticleEmitMode.UNKNOWN;
    private boolean staticCompiled;

    public ScriptEmitter(
            String effectId,
            SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            int maxTicks,
            long seed) {
        this.emitterId = NEXT_EMITTER_ID.getAndIncrement();
        this.effectId = ScriptEffectPaths.normalizeId(effectId);
        this.particleType = particleType;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.maxTicks = maxTicks;
        this.seed = seed;
    }

    public long emitterId() {
        return emitterId;
    }

    public String effectId() {
        return effectId;
    }

    public SimpleParticleType particleType() {
        return particleType;
    }

    public double originX() {
        return originX;
    }

    public double originY() {
        return originY;
    }

    public double originZ() {
        return originZ;
    }

    public int maxTicks() {
        return maxTicks;
    }

    public int age() {
        return age;
    }

    public long seed() {
        return seed;
    }

    public boolean isExpired() {
        return maxTicks > 0 && age >= maxTicks;
    }

    public void advanceAge() {
        age++;
    }

    public ParticleEmitMode emitMode() {
        return emitMode;
    }

    public void setEmitMode(ParticleEmitMode emitMode) {
        this.emitMode = emitMode;
    }

    public boolean isStaticCompiled() {
        return staticCompiled;
    }

    public void setStaticCompiled(boolean staticCompiled) {
        this.staticCompiled = staticCompiled;
    }
}
