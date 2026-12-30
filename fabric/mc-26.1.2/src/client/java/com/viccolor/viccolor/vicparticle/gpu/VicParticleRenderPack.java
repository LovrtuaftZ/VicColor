// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.scriptengine.ParticleRuntime;
import com.viccolor.viccolor.vicparticle.ModelParticleGroup;
import com.viccolor.viccolor.vicparticle.ShapeParticleGroup;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.TextParticleGroup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * P2-2：Worker tick 结束后预打包 Refresh / CPU Billboard 实例（世界坐标），渲染线程仅 camera 偏移 + upload + draw。
 */
public final class VicParticleRenderPack {

    /** 与 {@link VicRefreshInstanceBuffer#FLOATS_PER_PACKED_POINT} 一致。 */
    private static final int REFRESH_FLOATS = VicRefreshInstanceBuffer.FLOATS_PER_PACKED_POINT;

    /** 与 {@link VicGpuInstanceBuffer} 一致：center(3) + scale + rgba。 */
    private static final int BILLBOARD_FLOATS = 8;

    public record RefreshBucket(SimpleParticleType particleType, float[] packedWorld, int pointCount) {}

    public record BillboardBucket(
            SimpleParticleType particleType, float[] instanceWorld, int[] packedLights, int count) {}

    public record Snapshot(
            long worldTick,
            List<RefreshBucket> refreshBuckets,
            List<BillboardBucket> billboardBuckets,
            double buildMs) {

        static final Snapshot EMPTY = new Snapshot(0L, List.of(), List.of(), 0.0);
    }

    private static final AtomicReference<Snapshot> READY = new AtomicReference<>(Snapshot.EMPTY);

    private VicParticleRenderPack() {}

    public static Snapshot snapshot() {
        return READY.get();
    }

    public static void clear() {
        READY.set(Snapshot.EMPTY);
    }

    /** 旧实例化后端的 tick 末快照。Quad 路径固定返回空快照，不分配或遍历粒子。 */
    public static void buildAfterTick(long worldTick) {
        if (VicGpuRenderRouting.usesQuadState()) {
            return;
        }
        if (!VicGpuComputeConfig.enableWorkerRenderPack()) {
            READY.set(Snapshot.EMPTY);
            return;
        }
        long start = System.nanoTime();
        // Refresh 旋转依赖 syncEmitRefreshBeforeRender 的 wall-clock；worker pack 仅为 tick 末快照，会卡帧抖动。
        List<RefreshBucket> refreshBuckets = List.of();
        List<BillboardBucket> billboardBuckets = buildBillboardBuckets();
        double buildMs = (System.nanoTime() - start) / 1_000_000.0;
        Snapshot previous = READY.getAndSet(new Snapshot(worldTick, refreshBuckets, billboardBuckets, buildMs));
        releaseSnapshotArrays(previous);
        VicGpuPerformanceMonitor.recordWorkerPackMs(buildMs);
    }

    private static void releaseSnapshotArrays(Snapshot snap) {
        if (snap == Snapshot.EMPTY) {
            return;
        }
        for (BillboardBucket bucket : snap.billboardBuckets()) {
            VicGpuDirectBufferPool.releaseFloats(bucket.instanceWorld());
            VicGpuDirectBufferPool.releaseInts(bucket.packedLights());
        }
        for (RefreshBucket bucket : snap.refreshBuckets()) {
            VicGpuDirectBufferPool.releaseFloats(bucket.packedWorld());
        }
    }

    public static RefreshBucket refreshBucket(SimpleParticleType type) {
        return null;
    }

    public static BillboardBucket billboardBucket(SimpleParticleType type) {
        if (type == null) {
            return null;
        }
        for (BillboardBucket bucket : READY.get().billboardBuckets()) {
            if (bucket.particleType() == type) {
                return bucket;
            }
        }
        return null;
    }

    /** Worker pack 是否已有该类型的 CPU billboard 桶（无桶时须走实时 BATCH）。 */
    public static boolean hasBillboardBucket(SimpleParticleType type) {
        BillboardBucket bucket = billboardBucket(type);
        return bucket != null && bucket.count() > 0;
    }

    /** 本 tick 的 worker pack 是否已有该类型桶（避免 clear/混场后用到上一 tick 快照）。 */
    public static boolean hasBillboardBucketForTick(SimpleParticleType type, long worldTick) {
        Snapshot snap = READY.get();
        if (snap.worldTick() != worldTick) {
            return false;
        }
        return hasBillboardBucket(type);
    }

    private static List<BillboardBucket> buildBillboardBuckets() {
        Map<SimpleParticleType, List<VicGpuParticleInstance>> grouped = new HashMap<>();
        collectCpuBillboard(VicParticleManager.singlesView(), grouped);
        for (ShapeParticleGroup group : VicParticleManager.groupsView()) {
            group.collectCpuBillboardInstances(grouped);
        }
        for (TextParticleGroup group : VicParticleManager.textGroupsView()) {
            group.collectCpuBillboardInstances(grouped);
        }
        for (ModelParticleGroup group : VicParticleManager.modelGroupsView()) {
            group.collectCpuBillboardInstances(grouped);
        }
        ParticleRuntime.getInstance().collectCpuBillboardInstances(grouped);

        List<BillboardBucket> buckets = new ArrayList<>(grouped.size());
        for (Map.Entry<SimpleParticleType, List<VicGpuParticleInstance>> entry : grouped.entrySet()) {
            List<VicGpuParticleInstance> instances = entry.getValue();
            int count = instances.size();
            if (count == 0) {
                continue;
            }
            float[] world = VicGpuDirectBufferPool.acquireFloats(count * BILLBOARD_FLOATS);
            int[] lights = VicGpuDirectBufferPool.acquireInts(count);
            for (int index = 0; index < count; index++) {
                VicGpuParticleInstance inst = instances.get(index);
                int base = index * BILLBOARD_FLOATS;
                world[base] = (float) inst.x;
                world[base + 1] = (float) inst.y;
                world[base + 2] = (float) inst.z;
                world[base + 3] = inst.quadSize;
                world[base + 4] = inst.r;
                world[base + 5] = inst.g;
                world[base + 6] = inst.b;
                world[base + 7] = inst.a;
                lights[index] = inst.packedLight;
            }
            buckets.add(new BillboardBucket(entry.getKey(), world, lights, count));
        }
        return buckets;
    }

    private static void collectCpuBillboard(
            List<SingleParticle> singles, Map<SimpleParticleType, List<VicGpuParticleInstance>> grouped) {
        for (SingleParticle single : singles) {
            addCpuBillboard(grouped, single.instance());
        }
    }

    public static void addCpuBillboard(
            Map<SimpleParticleType, List<VicGpuParticleInstance>> grouped,
            VicGpuParticleInstance instance) {
        if (instance == null || !instance.isVisible()) {
            return;
        }
        // Python Simulated 走实时实例路径（simPartialAlpha 插值）；worker pack 仅快照 20Hz 坐标会卡帧。
        if (instance.scriptSimulated) {
            return;
        }
        if (!isCpuBillboard(instance)) {
            return;
        }
        grouped.computeIfAbsent(instance.particleType, ignored -> new ArrayList<>()).add(instance);
    }

    public static boolean isCpuBillboard(VicGpuParticleInstance instance) {
        if (instance == null || !instance.isVisible()) {
            return false;
        }
        return instance.gpuSimSlot < 0
                || !VicGpuSsboInstancedShader.isReady()
                || !VicGpuParticleSimPool.isSlotRenderable(instance.gpuSimSlot);
    }
}
