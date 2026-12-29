package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;
import org.slf4j.Logger;

/** 按粒子类型分桶；优先 GL Instancing，着色器不可用时回退 BufferBuilder。 */
public final class VicGpuRenderBatch {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedIrisFallback;
    private static boolean loggedErrorFallback;

    private final Map<SimpleParticleType, List<VicGpuParticleInstance>> buckets = new LinkedHashMap<>();
    private int totalInstances;

    public void clear() {
        buckets.clear();
        totalInstances = 0;
    }

    public void add(VicGpuParticleInstance instance) {
        if (instance != null && instance.isVisible()) {
            buckets.computeIfAbsent(instance.particleType, k -> new ArrayList<>()).add(instance);
            totalInstances++;
        }
    }

    public int instanceCount() {
        return totalInstances;
    }

    static void onShaderReady() {
        loggedIrisFallback = false;
        loggedErrorFallback = false;
        VicGpuShaderPackCompat.invalidateCache();
        VicGpuIrisRenderBridge.invalidateLog();
    }

    public void render(
            Minecraft mc,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager) {
        if (buckets.isEmpty()) {
            return;
        }

        for (Map.Entry<SimpleParticleType, List<VicGpuParticleInstance>> entry : buckets.entrySet()) {
            List<VicGpuParticleInstance> instances = entry.getValue();
            if (instances.isEmpty()) {
                continue;
            }
            VicGpuParticleSpriteBinding binding =
                    VicGpuParticleSpriteRegistry.resolve(mc, entry.getKey());
            if (VicGpuInstancedShader.shouldUseInstancing()) {
                VicGpuShaderClientSetup.drawer()
                        .drawBucket(entry.getKey(), instances, binding, camera, partialTick, textureManager);
            } else {
                logFallbackOnce();
                VicGpuShaderClientSetup.legacy()
                        .renderBucket(instances, binding, camera, partialTick, textureManager);
            }
        }
    }

    private static void logFallbackOnce() {
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            if (!loggedIrisFallback) {
                loggedIrisFallback = true;
                LOGGER.info(
                        "VicColor: Iris/Oculus shader pack active, using legacy BufferBuilder for particle compatibility");
            }
            return;
        }
        if (!loggedErrorFallback) {
            loggedErrorFallback = true;
            LOGGER.warn(
                    "VicColor instanced path unavailable ({}), using legacy BufferBuilder",
                    VicGpuInstancedShader.fallbackReason());
        }
    }
}
