package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import org.slf4j.Logger;

/** 按粒子类型分桶；优先 GL Instancing，着色器不可用时回退 BufferBuilder。 */
public final class VicGpuRenderBatch {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedIrisFallback;
    private static boolean loggedErrorFallback;

    private final Map<SimpleParticleType, List<VicGpuParticleInstance>> buckets = new LinkedHashMap<>();
    /** 主 BATCH 为 true；模型/文本独立 pass 为 false，勿与 worker pack / legacy single 混桶。 */
    private final boolean includeWorkerPack;
    private int totalInstances;
    private VicGpuPerformanceMonitor.BillboardPath lastBillboardPath =
            VicGpuPerformanceMonitor.BillboardPath.NONE;

    public VicGpuRenderBatch() {
        this(true);
    }

    public VicGpuRenderBatch(boolean includeWorkerPack) {
        this.includeWorkerPack = includeWorkerPack;
    }

    public void clear() {
        buckets.clear();
        totalInstances = 0;
        lastBillboardPath = VicGpuPerformanceMonitor.BillboardPath.NONE;
    }

    public VicGpuPerformanceMonitor.BillboardPath lastBillboardPath() {
        return lastBillboardPath;
    }

    public void add(VicGpuParticleInstance instance) {
        if (instance != null && instance.isVisible()) {
            buckets.computeIfAbsent(instance.particleType, k -> new ArrayList<>()).add(instance);
            totalInstances++;
        }
    }

    public int instanceCount() {
        int count = totalInstances;
        if (includeWorkerPack && VicGpuComputeConfig.enableWorkerRenderPack()) {
            for (VicParticleRenderPack.BillboardBucket bucket :
                    VicParticleRenderPack.snapshot().billboardBuckets()) {
                // 同类型已在 BATCH 时 worker pack 为 defer 副本，勿重复计数。
                if (!buckets.containsKey(bucket.particleType())) {
                    count += bucket.count();
                }
            }
        }
        return count;
    }

    static void onShaderReady() {
        loggedIrisFallback = false;
        loggedErrorFallback = false;
        VicGpuShaderPackCompat.invalidateCache();
        VicGpuIrisRenderBridge.invalidateLog();
        VicGpuBufferStorage.invalidatePersistentBindings();
    }

    public void extractToQuadState(QuadParticleRenderState quadState, Minecraft mc, Camera camera, float partialTick) {
        if (quadState == null) {
            return;
        }
        Set<SimpleParticleType> types = new LinkedHashSet<>(buckets.keySet());
        if (includeWorkerPack && VicGpuComputeConfig.enableWorkerRenderPack()) {
            for (VicParticleRenderPack.BillboardBucket bucket :
                    VicParticleRenderPack.snapshot().billboardBuckets()) {
                types.add(bucket.particleType());
            }
        }
        if (types.isEmpty()) {
            return;
        }
        lastBillboardPath = VicGpuPerformanceMonitor.BillboardPath.LEGACY;
        for (SimpleParticleType type : types) {
            List<VicGpuParticleInstance> instances = buckets.getOrDefault(type, List.of());
            VicParticleRenderPack.BillboardBucket packBucket =
                    includeWorkerPack && VicGpuComputeConfig.enableWorkerRenderPack()
                            ? VicParticleRenderPack.billboardBucket(type)
                            : null;
            boolean hasPack = packBucket != null && packBucket.count() > 0;
            if (instances.isEmpty() && !hasPack) {
                continue;
            }
            VicGpuParticleSpriteBinding binding = VicGpuParticleSpriteRegistry.resolve(mc, type);
            for (VicGpuParticleInstance instance : instances) {
                VicGpuQuadParticleBuilder.addInstance(quadState, instance, binding, camera, partialTick);
            }
            if (hasPack) {
                float[] world = packBucket.instanceWorld();
                int[] lights = packBucket.packedLights();
                int count = packBucket.count();
                for (int index = 0; index < count; index++) {
                    int worldBase = index * 8;
                    VicGpuQuadParticleBuilder.addBillboard(
                            quadState,
                            binding,
                            camera,
                            world[worldBase],
                            world[worldBase + 1],
                            world[worldBase + 2],
                            world[worldBase + 3],
                            world[worldBase + 4],
                            world[worldBase + 5],
                            world[worldBase + 6],
                            world[worldBase + 7],
                            lights[index]);
                }
            }
        }
    }

    public void extractRenderState(
            Minecraft mc,
            PoseStack poseStack,
            Camera camera,
            float partialTick,
            net.minecraft.client.renderer.texture.TextureManager textureManager,
            boolean applyParticleModelView,
            boolean inParticleEnginePass) {
        Set<SimpleParticleType> types = new LinkedHashSet<>(buckets.keySet());
        if (includeWorkerPack && VicGpuComputeConfig.enableWorkerRenderPack()) {
            for (VicParticleRenderPack.BillboardBucket bucket :
                    VicParticleRenderPack.snapshot().billboardBuckets()) {
                types.add(bucket.particleType());
            }
        }
        if (types.isEmpty()) {
            return;
        }

        lastBillboardPath = VicGpuPerformanceMonitor.BillboardPath.LEGACY;

        for (SimpleParticleType type : types) {
            List<VicGpuParticleInstance> instances = buckets.getOrDefault(type, List.of());
            if (instances.isEmpty()
                    && (!includeWorkerPack
                            || !VicGpuComputeConfig.enableWorkerRenderPack()
                            || VicParticleRenderPack.billboardBucket(type) == null)) {
                continue;
            }
            VicGpuParticleSpriteBinding binding = VicGpuParticleSpriteRegistry.resolve(mc, type);
            // 模型/文本/形状独立 pass：Iris legacy 须稳定走 BufferBuilder，勿与 single 混 instanced 路径。
            if (includeWorkerPack && VicGpuInstancedShader.shouldUseInstancing()) {
                VicGpuInstancedDrawer instancedDrawer = VicGpuShaderClientSetup.drawer();
                if (instancedDrawer != null
                        && instancedDrawer.drawBucket(
                                type,
                                instances,
                                binding,
                                camera,
                                partialTick,
                                textureManager,
                                poseStack,
                                applyParticleModelView,
                                inParticleEnginePass)) {
                    lastBillboardPath = resolveBillboardPath(instances, type, includeWorkerPack);
                    continue;
                }
            }
            VicParticleRenderPack.BillboardBucket packBucket =
                    includeWorkerPack && VicGpuComputeConfig.enableWorkerRenderPack()
                            ? VicParticleRenderPack.billboardBucket(type)
                            : null;
            boolean hasPack = packBucket != null && packBucket.count() > 0;
            if (instances.isEmpty() && !hasPack) {
                continue;
            }
            logFallbackOnce();
            if (!instances.isEmpty()) {
                VicGpuShaderClientSetup.legacy()
                        .renderBucket(
                                instances,
                                binding,
                                poseStack,
                                camera,
                                partialTick,
                                textureManager,
                                applyParticleModelView);
            }
            if (hasPack) {
                VicGpuShaderClientSetup.legacy()
                        .renderPackBucket(
                                packBucket,
                                binding,
                                poseStack,
                                camera,
                                partialTick,
                                textureManager,
                                applyParticleModelView);
            }
            lastBillboardPath = VicGpuPerformanceMonitor.BillboardPath.LEGACY;
        }
    }

    private static VicGpuPerformanceMonitor.BillboardPath resolveBillboardPath(
            List<VicGpuParticleInstance> instances,
            SimpleParticleType type,
            boolean includeWorkerPack) {
        boolean anyCpu = false;
        boolean anyGpu = false;
        for (VicGpuParticleInstance instance : instances) {
            if (instance.gpuSimSlot >= 0
                    && VicGpuSsboInstancedShader.isReady()
                    && VicGpuParticleSimPool.isSlotRenderable(instance.gpuSimSlot)) {
                anyGpu = true;
            } else {
                anyCpu = true;
            }
        }
        if (includeWorkerPack && VicGpuComputeConfig.enableWorkerRenderPack()) {
            VicParticleRenderPack.BillboardBucket pack =
                    VicParticleRenderPack.billboardBucket(type);
            if (pack != null && pack.count() > 0) {
                anyCpu = true;
            }
        }
        if (anyGpu && !anyCpu) {
            return VicGpuPerformanceMonitor.BillboardPath.SSBO;
        }
        if (anyGpu) {
            return VicGpuPerformanceMonitor.BillboardPath.SSBO;
        }
        if (VicGpuIrisRenderBridge.isIrisShaderPackActive()) {
            return VicGpuPerformanceMonitor.BillboardPath.IRIS_ATTRIBUTE;
        }
        return VicGpuPerformanceMonitor.BillboardPath.ATTRIBUTE;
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
