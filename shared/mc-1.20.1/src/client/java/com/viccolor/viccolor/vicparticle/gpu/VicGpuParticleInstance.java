// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.scriptengine.ScriptSimClock;
import com.viccolor.viccolor.vicparticle.VicParticleAge;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** GPU 路径下的轻量粒子实例，不再绑定原版 {@link net.minecraft.client.particle.Particle}。 */
public final class VicGpuParticleInstance {

    /** 探测失败时的保守默认 quad 尺寸。 */
    public static final float DEFAULT_BASE_QUAD_SIZE = 0.075F;

    public SimpleParticleType particleType;
    public double x;
    public double y;
    public double z;
    public double xo;
    public double yo;
    public double zo;
    public float r = 1f;
    public float g = 1f;
    public float b = 1f;
    public float a = 1f;
    public float quadSize = DEFAULT_BASE_QUAD_SIZE;
    public int age;
    public int lifetime = Integer.MAX_VALUE;
    public boolean alive = true;
    public int packedLight = LightTexture.FULL_BRIGHT;
    /** GPU Compute 槽位；{@code -1} 表示 CPU 模拟。 */
    public int gpuSimSlot = -1;
    /** Refresh 帧缓冲粒子：渲染时不做 {@code lerp(xo, x)} 插值。 */
    public boolean snapRender;
    /** Python Simulated 粒子：使用 {@link ScriptSimClock#simPartialAlpha()} 而非 MC tickDelta。 */
    public boolean scriptSimulated;

    private VicGpuParticleInstance(SimpleParticleType particleType) {
        this.particleType = particleType;
    }

    /** 对象池专用：构造空壳，由 {@link #reinit} 填充运行态。 */
    public static VicGpuParticleInstance allocateEmpty(SimpleParticleType particleType) {
        return new VicGpuParticleInstance(particleType);
    }

    public void reinit(SimpleParticleType type, int maxAge) {
        this.particleType = type;
        Minecraft mc = Minecraft.getInstance();
        VicGpuParticleSpriteBinding binding = VicGpuParticleSpriteRegistry.resolve(mc, type);
        quadSize = binding.baseQuadSize();
        x = y = z = 0d;
        xo = yo = zo = 0d;
        r = g = b = 1f;
        a = 1f;
        age = 0;
        alive = true;
        packedLight = LightTexture.FULL_BRIGHT;
        lifetime =
                VicParticleAge.usesVicMaxAge(maxAge)
                        ? VicParticleAge.lifetimeFor(maxAge)
                        : Integer.MAX_VALUE;
        snapRender = false;
        scriptSimulated = false;
    }

    public void resetForPool() {
        alive = false;
        age = 0;
        lifetime = Integer.MAX_VALUE;
        a = 0f;
        gpuSimSlot = -1;
        snapRender = false;
        scriptSimulated = false;
    }

    public static VicGpuParticleInstance create(SimpleParticleType particleType, int maxAge) {
        return VicParticleObjectPools.obtainGpu(particleType, maxAge);
    }

    public boolean isAlive() {
        return alive;
    }

    public void remove() {
        alive = false;
    }

    public void setWorldPosition(double nx, double ny, double nz) {
        xo = x;
        yo = y;
        zo = z;
        x = nx;
        y = ny;
        z = nz;
    }

    /** 出生帧写入：当前与上一帧坐标相同，避免 {@code lerp(xo, x)} 从 (0,0,0) 插值。 */
    public void snapWorldPosition(double nx, double ny, double nz) {
        x = xo = nx;
        y = yo = ny;
        z = zo = nz;
    }

    public void advanceAge() {
        if (!alive) {
            return;
        }
        age++;
        if (age >= lifetime) {
            remove();
        }
    }

    public void applyColor(float colorR, float colorG, float colorB, float colorA) {
        r = colorR;
        g = colorG;
        b = colorB;
        a = colorA;
    }

    public void hide() {
        a = 0f;
    }

    public boolean isVisible() {
        return alive && a > 0f;
    }

    public double renderX(float partialTick) {
        if (snapRender) {
            return x;
        }
        return Mth.lerp(interpolationAlpha(partialTick), xo, x);
    }

    public double renderY(float partialTick) {
        if (snapRender) {
            return y;
        }
        return Mth.lerp(interpolationAlpha(partialTick), yo, y);
    }

    public double renderZ(float partialTick) {
        if (snapRender) {
            return z;
        }
        return Mth.lerp(interpolationAlpha(partialTick), zo, z);
    }

    private float interpolationAlpha(float minecraftPartialTick) {
        return scriptSimulated ? ScriptSimClock.simPartialAlpha() : minecraftPartialTick;
    }
}
