// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.mixin.SingleQuadParticleAccessor;
import com.viccolor.viccolor.mixin.TextureSheetParticleAccessor;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/**
 * 全局 {@link SimpleParticleType} 精灵纹理注册表：通过原版 {@link ParticleEngine#createParticle}
 * 探测 UV、基准尺寸与 {@link ParticleRenderType}，供 GPU 批渲染按类型绑定图集。
 */
public final class VicGpuParticleSpriteRegistry {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<SimpleParticleType, VicGpuParticleSpriteBinding> CACHE =
            new ConcurrentHashMap<>();

    private static volatile VicGpuParticleSpriteBinding fallbackBinding =
            VicGpuParticleSpriteBinding.defaultFallback();

    private VicGpuParticleSpriteRegistry() {}

    public static VicGpuParticleSpriteBinding resolve(Minecraft mc, SimpleParticleType type) {
        if (type == null) {
            return fallbackBinding;
        }
        ensureFallbackResolved(mc);
        return CACHE.computeIfAbsent(type, key -> probe(mc, key));
    }

    public static float baseQuadSize(Minecraft mc, SimpleParticleType type) {
        return resolve(mc, type).baseQuadSize();
    }

    /** 资源包重载或图集变更后清空缓存。 */
    public static void invalidate() {
        CACHE.clear();
        fallbackBinding = VicGpuParticleSpriteBinding.defaultFallback();
    }

    /**
     * 预热所有已注册 {@link SimpleParticleType}（内置 + 模组）。失败类型会记录日志并回退到 fallback。
     */
    public static void preloadAllRegistered(Minecraft mc) {
        if (mc == null || mc.level == null || mc.particleEngine == null) {
            return;
        }
        ensureFallbackResolved(mc);
        for (ParticleType<?> type : BuiltInRegistries.PARTICLE_TYPE) {
            if (type instanceof SimpleParticleType simple) {
                resolve(mc, simple);
            }
        }
    }

    private static void ensureFallbackResolved(Minecraft mc) {
        if (fallbackBinding != VicGpuParticleSpriteBinding.defaultFallback()) {
            return;
        }
        if (mc == null || mc.level == null || mc.particleEngine == null) {
            return;
        }
        synchronized (VicGpuParticleSpriteRegistry.class) {
            if (fallbackBinding != VicGpuParticleSpriteBinding.defaultFallback()) {
                return;
            }
            VicGpuParticleSpriteBinding endRod = probeDirect(mc, ParticleTypes.END_ROD);
            if (endRod != null) {
                fallbackBinding = endRod;
                CACHE.putIfAbsent(ParticleTypes.END_ROD, endRod);
            }
        }
    }

    private static VicGpuParticleSpriteBinding probe(Minecraft mc, SimpleParticleType type) {
        VicGpuParticleSpriteBinding direct = probeDirect(mc, type);
        if (direct != null) {
            return direct;
        }
        Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(type);
        LOGGER.warn("VicColor GPU sprite: probe failed for {}, using fallback", id);
        return copyFallbackFor(type);
    }

    /**
     * 通过原版粒子引擎探测绑定；不回退到 fallback（返回 null 表示失败）。
     */
    private static VicGpuParticleSpriteBinding probeDirect(Minecraft mc, SimpleParticleType type) {
        ParticleEngine engine = mc.particleEngine;
        if (engine == null || mc.level == null) {
            return null;
        }

        Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(type);
        double px = mc.gameRenderer.getMainCamera().position().x;
        double pz = mc.gameRenderer.getMainCamera().position().z;
        Particle probe = engine.createParticle(type, px, -512d, pz, 0d, 0d, 0d);
        if (probe == null) {
            LOGGER.warn("VicColor GPU sprite: createParticle failed for {}", id);
            return null;
        }

        try {
            return parseProbe(probe, id);
        } finally {
            probe.remove();
        }
    }

    private static VicGpuParticleSpriteBinding parseProbe(Particle probe, Identifier id) {
        ParticleRenderType group = probe.getGroup();
        if (group == ParticleRenderType.NO_RENDER || group != ParticleRenderType.SINGLE_QUADS) {
            LOGGER.warn(
                    "VicColor GPU sprite: {} uses {}, cannot billboard",
                    id,
                    group);
            return null;
        }

        float baseQuad = VicGpuParticleInstance.DEFAULT_BASE_QUAD_SIZE;
        if (probe instanceof SingleQuadParticleAccessor accessor) {
            baseQuad = accessor.viccolor$getQuadSize();
            if (baseQuad <= 0f || Float.isNaN(baseQuad) || Float.isInfinite(baseQuad)) {
                baseQuad = VicGpuParticleInstance.DEFAULT_BASE_QUAD_SIZE;
            }
        }

        if (!(probe instanceof SingleQuadParticle singleQuad)) {
            LOGGER.warn("VicColor GPU sprite: {} is not SingleQuadParticle", id);
            return null;
        }

        TextureSheetParticleAccessor uv = (TextureSheetParticleAccessor) probe;
        SingleQuadParticle.Layer layer = ((SingleQuadParticleAccessor) singleQuad).viccolor$getLayer();
        VicGpuParticleSpriteBinding binding =
                new VicGpuParticleSpriteBinding(
                        uv.viccolor$getU0(),
                        uv.viccolor$getU1(),
                        uv.viccolor$getV0(),
                        uv.viccolor$getV1(),
                        baseQuad,
                        layer);
        LOGGER.debug(
                "VicColor GPU sprite: bound {} layer={} uv=[{},{}]x[{},{}] quad={}",
                id,
                layer,
                binding.u0(),
                binding.u1(),
                binding.v0(),
                binding.v1(),
                binding.baseQuadSize());
        return binding;
    }

    private static VicGpuParticleSpriteBinding copyFallbackFor(SimpleParticleType type) {
        VicGpuParticleSpriteBinding fb = fallbackBinding;
        return new VicGpuParticleSpriteBinding(
                fb.u0(), fb.u1(), fb.v0(), fb.v1(), fb.baseQuadSize(), fb.layer());
    }
}
