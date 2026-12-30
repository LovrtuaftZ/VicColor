// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.VicParticleAge;
import com.viccolor.viccolor.vicparticle.VicParticleBindings;
import com.viccolor.viccolor.vicparticle.VicParticleExpressionUtil;
import com.viccolor.viccolor.vicparticle.VicParticleTransform;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuSingleGpuProfile;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.util.LightCoordsUtil;

/** GPU 粒子槽位池：SSBO 记录分配、CPU 写入初始状态、GPU 计算后同步回 {@link VicGpuParticleInstance}。 */
public final class VicGpuParticleSimPool {

    private static int maxSlots = 65536;
    private static final double[] POS_SCRATCH = new double[3];

    private static final VicGpuParticleSsbo SSBO = new VicGpuParticleSsbo();
    private static boolean[] slotUsed = new boolean[maxSlots];
    private static int[] freeSlots = new int[maxSlots];
    private static int freeCount;
    private static int highWaterMark;
    /** CPU staging 自上次上传 GPU 后有写入（spawn / release / compute 读回后改写）。 */
    private static boolean cpuBufferDirty;
    /** P6-5：迟 spawn 仅上传脏槽位，避免全量 glBufferData 覆盖 compute 结果。 */
    private static final IntOpenHashSet dirtySlots = new IntOpenHashSet();
    /** 临时标志位。两个 compute 程序均原样复制未置 ALIVE 的记录。 */
    private static final int FLAG_DEFERRED = 1 << 2;

    private VicGpuParticleSimPool() {}

    static {
        applyVramBudget();
    }

    public static void applyVramBudget() {
        int budgetSlots = VicGpuComputeConfig.maxSlotsFromVramBudget();
        if (budgetSlots == maxSlots) {
            VicGpuPerformanceMonitor.recordVramUsage(VicGpuMemoryManager.estimateTotalVramBytes());
            return;
        }
        maxSlots = budgetSlots;
        boolean[] newUsed = new boolean[maxSlots];
        int[] newFree = new int[maxSlots];
        System.arraycopy(slotUsed, 0, newUsed, 0, Math.min(slotUsed.length, maxSlots));
        slotUsed = newUsed;
        freeSlots = newFree;
        if (highWaterMark > maxSlots) {
            highWaterMark = maxSlots;
        }
        freeCount = 0;
        VicGpuPerformanceMonitor.recordVramUsage(VicGpuMemoryManager.estimateTotalVramBytes());
    }

    public static int maxSlots() {
        return maxSlots;
    }

    static VicGpuParticleSsbo ssbo() {
        return SSBO;
    }

    public static int allocateAndWrite(SingleParticle particle, VicGpuSingleGpuProfile profile) {
        int slot = allocateSlot();
        if (slot < 0) {
            return -1;
        }
        writeRecord(particle, slot, profile);
        return slot;
    }

    public static int[] collectActiveProgramIds() {
        IntOpenHashSet ids = new IntOpenHashSet();
        if (highWaterMark > 0) {
            SSBO.ensureRecordWritable(highWaterMark - 1);
        }
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        for (int slot = 0; slot < highWaterMark; slot++) {
            if (!slotUsed[slot]) {
                continue;
            }
            int flags = buffer.getInt(slot * VicGpuParticleRecordLayout.RECORD_BYTES
                    + VicGpuParticleRecordLayout.FLAGS * 4);
            if ((flags & VicGpuParticleRecordLayout.FLAG_ALIVE) != 0) {
                ids.add(VicGpuParticleRecordLayout.programIdFromFlags(flags));
            }
        }
        return ids.toIntArray();
    }

    public static void release(int slot) {
        if (releaseInternal(slot)) {
            trimInactiveTail();
        }
    }

    private static boolean releaseInternal(int slot) {
        if (slot < 0 || slot >= maxSlots || !slotUsed[slot]) {
            return false;
        }
        slotUsed[slot] = false;
        zeroSlotRecord(slot);
        freeSlots[freeCount++] = slot;
        return true;
    }

    public static void clearAll() {
        Arrays.fill(slotUsed, false);
        freeCount = 0;
        highWaterMark = 0;
        cpuBufferDirty = false;
        dirtySlots.clear();
        SSBO.resetPingPong();
        SSBO.invalidateGpuSimBuffers();
    }

    /** {@link VicGpuMemoryManager#shrinkAfterClear()}：逻辑 clear 后释放峰值 GPU 粒子缓冲。 */
    public static void shrinkAfterClear() {
        SSBO.shrinkToInitial(highWaterMark() <= 0);
        VicGpuPerformanceMonitor.recordVramUsage(VicGpuMemoryManager.estimateTotalVramBytes());
    }

    public static boolean hasPeakGpuBuffers() {
        return SSBO.hasPeakCapacity();
    }

    public static boolean isCpuBufferDirty() {
        return cpuBufferDirty;
    }

    /** GPU readback 后 CPU staging 与 GPU 一致；释放槽位的 zero 记录须同步到 GPU 再清 dirty。 */
    static void onGpuReadbackSynced() {
        if (VicGpuComputeConfig.enableSimZeroReadback() && !dirtySlots.isEmpty()) {
            SSBO.uploadDirtyParticleSlots(dirtySlots);
        }
        cpuBufferDirty = false;
        dirtySlots.clear();
    }

    public static boolean isSlotActive(int slot) {
        return slot >= 0 && slot < maxSlots && slotUsed[slot];
    }

    /** 仅适用于每 tick 全量上传、读回的 Quad 后端。在读回时恢复，不额外保留对象引用。 */
    static void deferNewbornSlot(int slot) {
        if (!isSlotActive(slot)) {
            return;
        }
        int offset = slot * VicGpuParticleRecordLayout.RECORD_BYTES + VicGpuParticleRecordLayout.FLAGS * 4;
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        buffer.putInt(offset, (buffer.getInt(offset) & ~VicGpuParticleRecordLayout.FLAG_ALIVE) | FLAG_DEFERRED);
    }

    /** CPU staging 中该槽位仍可绘制。SSBO 零读回路径 CPU FLAG 由 writeRecord/zeroSlotRecord 维护。 */
    public static boolean isSlotRenderable(int slot) {
        if (!isSlotActive(slot)) {
            return false;
        }
        if (VicGpuComputeConfig.enableSimZeroReadback() && !VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
            return true;
        }
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        int base = slot * VicGpuParticleRecordLayout.RECORD_BYTES;
        if (base + VicGpuParticleRecordLayout.RECORD_BYTES > buffer.capacity()) {
            return false;
        }
        if (base + VicGpuParticleRecordLayout.RECORD_BYTES > buffer.limit()) {
            buffer.limit(base + VicGpuParticleRecordLayout.RECORD_BYTES);
        }
        int flags = buffer.getInt(base + VicGpuParticleRecordLayout.FLAGS * 4);
        return (flags & VicGpuParticleRecordLayout.FLAG_ALIVE) != 0;
    }

    /**
     * 将 CPU staging 同步到 GPU SSBO，供本帧 instanced 绘制读取。
     *
     * <p>spawn 在 ClientTick END compute 之后、渲染之前写入的记录不会参与当帧 compute，
     * 但必须上传，否则绘制仍读到槽位回收前的陈旧 FLAG_ALIVE=0 数据（表现为仅个别位置有动画）。
     */
    public static void flushCpuBufferToGpuForDraw() {
        if (!VicGpuComputePipeline.isRuntimeEnabled()) {
            return;
        }
        int slots = highWaterMark;
        if (slots <= 0) {
            cpuBufferDirty = false;
            return;
        }
        if (!cpuBufferDirty) {
            return;
        }
        if (VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
            if (!dirtySlots.isEmpty()) {
                SSBO.uploadDirtyParticleSlots(dirtySlots);
            }
            dirtySlots.clear();
        } else if (!VicGpuComputeConfig.enableSimZeroReadback()) {
            SSBO.uploadParticleBufferForDraw(slots);
            dirtySlots.clear();
        } else {
            // Iris Legacy：绘制读 Java instance，但 tick END compute 仍读 GPU SSBO。
            // 迟到 spawn（END compute 之后、渲染前）须 dirty 局部上传，否则下一 tick compute 读到槽位回收前的 wholeOffset/velocity。
            if (!dirtySlots.isEmpty()) {
                SSBO.uploadDirtyParticleSlots(dirtySlots);
            }
            dirtySlots.clear();
        }
        cpuBufferDirty = false;
    }

    public static int highWaterMark() {
        return highWaterMark;
    }

    public static void uploadForCompute(int activeSlots) {
        if (VicGpuComputeConfig.enableSimZeroReadback()) {
            if (!dirtySlots.isEmpty()) {
                SSBO.uploadDirtyParticleSlots(dirtySlots);
                dirtySlots.clear();
            }
            SSBO.ensureGpuCapacityForCompute(activeSlots);
        } else {
            SSBO.uploadParticleBuffer(activeSlots);
            dirtySlots.clear();
        }
        cpuBufferDirty = false;
        VicGpuPerformanceMonitor.recordVramUsage(VicGpuMemoryManager.estimateTotalVramBytes());
    }

    private static void markCpuBufferDirty(int slot) {
        cpuBufferDirty = true;
        if (slot >= 0) {
            dirtySlots.add(slot);
        }
    }

    /** 零读回：spawn/release 后立即上传脏槽（双 ping-pong），避免下一帧 compute/cull 读到陈旧 GPU 状态。 */
    private static void pushDirtySlotToGpu(int slot) {
        if (slot < 0
                || !VicGpuComputePipeline.isRuntimeEnabled()
                || !VicGpuComputeConfig.enableSimZeroReadback()) {
            return;
        }
        if (!dirtySlots.contains(slot)) {
            return;
        }
        SSBO.uploadDirtyParticleSlots(it.unimi.dsi.fastutil.ints.IntSets.singleton(slot));
        dirtySlots.remove(slot);
        if (dirtySlots.isEmpty()) {
            cpuBufferDirty = false;
        }
    }

    public static void uploadDrawIndices(int[] indices, int count) {
        ByteBuffer buffer = SSBO.indexCpuBuffer();
        buffer.clear();
        for (int i = 0; i < count; i++) {
            buffer.putInt(indices[i]);
        }
        buffer.flip();
        SSBO.uploadDrawIndices(count);
    }

    /**
     * Iris Legacy draw-sync：仅同步 spawn / release 改写的脏槽位到 instance。
     * tick 末 readback 已同步全量；全量 re-sync 会把陈旧 staging 写回 instance 导致插值回跳。
     */
    public static void syncDirtyGpuSimInstancesForRender(
            java.util.List<com.viccolor.viccolor.vicparticle.SingleParticle> singles) {
        if (!VicGpuComputePipeline.isRuntimeEnabled()
                || VicGpuComputeConfig.useGpuSimSsboDrawPath()
                || dirtySlots.isEmpty()) {
            return;
        }
        int count = singles.size();
        for (int i = 0; i < count; i++) {
            com.viccolor.viccolor.vicparticle.SingleParticle particle = singles.get(i);
            if (!particle.usesGpuSim()) {
                continue;
            }
            int slot = particle.gpuSimSlot();
            if (dirtySlots.contains(slot) && isSlotActive(slot)) {
                syncSlotToInstance(slot, particle.instance());
            }
        }
    }

    /** GPU 计算后将 SSBO 状态同步到 Java 实例（供 Legacy 路径与死亡压实）。 */
    public static void syncSlotToInstance(int slot, VicGpuParticleInstance instance) {
        if (slot < 0 || slot >= maxSlots || !slotUsed[slot]) {
            return;
        }
        SSBO.ensureRecordWritable(slot);
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        int base = slot * VicGpuParticleRecordLayout.RECORD_BYTES;
        if (base + VicGpuParticleRecordLayout.RECORD_BYTES > buffer.capacity()) {
            return;
        }
        int flagsOffset = base + VicGpuParticleRecordLayout.FLAGS * 4;
        int flags = buffer.getInt(flagsOffset);
        if ((flags & FLAG_DEFERRED) != 0) {
            buffer.putInt(flagsOffset, (flags & ~FLAG_DEFERRED) | VicGpuParticleRecordLayout.FLAG_ALIVE);
            return;
        }
        float wx = buffer.getFloat(base + VicGpuParticleRecordLayout.WORLD_POS * 4);
        float wy = buffer.getFloat(base + VicGpuParticleRecordLayout.WORLD_POS * 4 + 4);
        float wz = buffer.getFloat(base + VicGpuParticleRecordLayout.WORLD_POS * 4 + 8);
        float px = buffer.getFloat(base + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4);
        float py = buffer.getFloat(base + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4 + 4);
        float pz = buffer.getFloat(base + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4 + 8);
        float quad = buffer.getFloat(base + VicGpuParticleRecordLayout.QUAD_SIZE * 4);
        float cr = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4);
        float cg = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 4);
        float cb = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 8);
        float ca = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 12);

        int age = (int) buffer.getFloat(base + VicGpuParticleRecordLayout.AGE * 4);
        if (VicGpuRenderRouting.usesQuadState() && age == instance.age + 1) {
            // 连续 tick 直接保留 Java 上一帧的位置，尤其是出生帧的双精度坐标。
            instance.setWorldPosition(wx, wy, wz);
        } else if (px == wx && py == wy && pz == wz) {
            instance.snapWorldPosition(wx, wy, wz);
        } else {
            instance.xo = px;
            instance.yo = py;
            instance.zo = pz;
            instance.x = wx;
            instance.y = wy;
            instance.z = wz;
        }
        instance.quadSize = quad;
        instance.applyColor(cr, cg, cb, ca);
        if ((flags & VicGpuParticleRecordLayout.FLAG_ALIVE) == 0) {
            instance.remove();
        } else {
            instance.alive = true;
        }
        instance.age = Math.max(0, age);
    }

    private static int allocateSlot() {
        if (freeCount > 0) {
            int slot = freeSlots[--freeCount];
            slotUsed[slot] = true;
            highWaterMark = Math.max(highWaterMark, slot + 1);
            return slot;
        }
        if (highWaterMark >= maxSlots) {
            compactDeadSlots();
            if (freeCount > 0) {
                int slot = freeSlots[--freeCount];
                slotUsed[slot] = true;
                highWaterMark = Math.max(highWaterMark, slot + 1);
                return slot;
            }
            return -1;
        }
        int slot = highWaterMark++;
        slotUsed[slot] = true;
        return slot;
    }

    /** P5-2：回收死亡槽位并收紧 highWaterMark，供 evict / 槽位耗尽时复用。 */
    public static int compactDeadSlots() {
        if (highWaterMark <= 0) {
            return 0;
        }
        int reclaimed = 0;
        SSBO.ensureRecordWritable(highWaterMark - 1);
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        for (int slot = 0; slot < highWaterMark; slot++) {
            if (!slotUsed[slot]) {
                continue;
            }
            int base = slot * VicGpuParticleRecordLayout.RECORD_BYTES;
            int flags = buffer.getInt(base + VicGpuParticleRecordLayout.FLAGS * 4);
            if ((flags & VicGpuParticleRecordLayout.FLAG_ALIVE) == 0) {
                if (releaseInternal(slot)) {
                    reclaimed++;
                }
            }
        }
        trimInactiveTail();
        return reclaimed;
    }

    /** 单槽归还只需收缩尾部，避免集中死亡时每释放一个槽就扫描整个池。 */
    private static void trimInactiveTail() {
        while (highWaterMark > 0 && !slotUsed[highWaterMark - 1]) {
            highWaterMark--;
        }
    }

    /** 释放槽位时清零整条 CPU 记录，避免 GPU dirty 上传前残留 wholeOffset/velocity。 */
    private static void zeroSlotRecord(int slot) {
        SSBO.ensureRecordWritable(slot);
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        int base = slot * VicGpuParticleRecordLayout.RECORD_BYTES;
        for (int offset = 0; offset < VicGpuParticleRecordLayout.RECORD_BYTES; offset += 4) {
            buffer.putInt(base + offset, 0);
        }
        markCpuBufferDirty(slot);
        pushDirtySlotToGpu(slot);
    }

    private static void clearRecordFlags(int slot) {
        zeroSlotRecord(slot);
    }

    static void writeRecord(SingleParticle particle, int slot, VicGpuSingleGpuProfile profile) {
        SSBO.ensureRecordWritable(slot);
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        int baseBytes = slot * VicGpuParticleRecordLayout.RECORD_BYTES;

        VicParticleBindings b = particle.bindingsForGpu();
        // SingleParticle.init 已求过第 0 帧，不能再求一次引用前值的公式。
        float scale = (float) b.particleScale;
        float cr = particle.instance().r;
        float cg = particle.instance().g;
        float cb = particle.instance().b;
        float ca = particle.instance().a;

        double localX;
        double localY;
        double localZ;
        if (profile.exprMode()) {
            localX = b.startX - b.originX;
            localY = b.startY - b.originY;
            localZ = b.startZ - b.originZ;
        } else {
            double fx = VicParticleExpressionUtil.evalOrZero(particle.motionFormulaXForGpu(), b);
            double fy = VicParticleExpressionUtil.evalOrZero(particle.motionFormulaYForGpu(), b);
            double fz = VicParticleExpressionUtil.evalOrZero(particle.motionFormulaZForGpu(), b);
            localX = fx - b.originX;
            localY = fy - b.originY;
            localZ = fz - b.originZ;
        }

        VicParticleTransform.computeSingleWorldPosition(
                localX,
                localY,
                localZ,
                particle.orbitPivotXForGpu(),
                particle.orbitPivotYForGpu(),
                particle.orbitPivotZForGpu(),
                particle.orbitRotXForGpu(),
                particle.orbitRotYForGpu(),
                particle.orbitRotZForGpu(),
                particle.wholeOffsetXForGpu(),
                particle.wholeOffsetYForGpu(),
                particle.wholeOffsetZForGpu(),
                b.originX,
                b.originY,
                b.originZ,
                POS_SCRATCH);

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORIGIN * 4, (float) b.originX);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORIGIN * 4 + 4, (float) b.originY);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORIGIN * 4 + 8, (float) b.originZ);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.SPEED_SCALE * 4, (float) b.speedScale);

        if (profile.exprMode()) {
            buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.LOCAL_OFFSET_OR_START * 4, (float) b.startX);
            buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.LOCAL_OFFSET_OR_START * 4 + 4, (float) b.startY);
            buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.LOCAL_OFFSET_OR_START * 4 + 8, (float) b.startZ);
        } else {
            buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.LOCAL_OFFSET_OR_START * 4, (float) localX);
            buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.LOCAL_OFFSET_OR_START * 4 + 4, (float) localY);
            buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.LOCAL_OFFSET_OR_START * 4 + 8, (float) localZ);
        }
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.PARTICLE_TYPE * 4, (float) b.particleType);

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORBIT_PIVOT * 4, (float) particle.orbitPivotXForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORBIT_PIVOT * 4 + 4, (float) particle.orbitPivotYForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORBIT_PIVOT * 4 + 8, (float) particle.orbitPivotZForGpu());

        buffer.putFloat(
                baseBytes + VicGpuParticleRecordLayout.ORBIT_ROT_SPEED * 4, (float) particle.orbitRotSpeedXForGpu());
        buffer.putFloat(
                baseBytes + VicGpuParticleRecordLayout.ORBIT_ROT_SPEED * 4 + 4, (float) particle.orbitRotSpeedYForGpu());
        buffer.putFloat(
                baseBytes + VicGpuParticleRecordLayout.ORBIT_ROT_SPEED * 4 + 8, (float) particle.orbitRotSpeedZForGpu());

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WHOLE_VEL * 4, (float) particle.wholeVelXForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WHOLE_VEL * 4 + 4, (float) particle.wholeVelYForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WHOLE_VEL * 4 + 8, (float) particle.wholeVelZForGpu());

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.SCALE_CONST * 4, scale);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.COLOR_CONST * 4, cr);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 4, cg);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 8, cb);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 12, ca);

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.BASE_QUAD_SIZE * 4, particle.baseQuadSizeForGpu());
        float gpuMaxAge = 0f;
        int gpuLifetime = particle.instance().lifetime;
        if (VicGpuComputeConfig.enableSimZeroReadback() && VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
            // Java syncGpuSinglesLifecycleOnly 为死亡权威；GPU 提前杀 ALIVE 会导致 cull/绘制不可见
            gpuMaxAge = 0f;
            gpuLifetime = Integer.MAX_VALUE;
        } else {
            gpuMaxAge = VicParticleAge.usesVicMaxAge((int) b.maxAge) ? (float) b.maxAge : 0f;
        }
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.MAX_AGE * 4, gpuMaxAge);
        buffer.putInt(baseBytes + VicGpuParticleRecordLayout.LIFETIME * 4, gpuLifetime);
        buffer.putInt(
                baseBytes + VicGpuParticleRecordLayout.FLAGS * 4,
                VicGpuParticleRecordLayout.packFlags(true, profile.exprMode(), profile.programId()));

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WORLD_POS * 4, (float) POS_SCRATCH[0]);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WORLD_POS * 4 + 4, (float) POS_SCRATCH[1]);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WORLD_POS * 4 + 8, (float) POS_SCRATCH[2]);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.AGE * 4, 0f);

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4, (float) POS_SCRATCH[0]);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4 + 4, (float) POS_SCRATCH[1]);
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4 + 8, (float) POS_SCRATCH[2]);
        buffer.putFloat(
                baseBytes + VicGpuParticleRecordLayout.QUAD_SIZE * 4, particle.baseQuadSizeForGpu() * scale);

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORBIT_ROT * 4, (float) particle.orbitRotXForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORBIT_ROT * 4 + 4, (float) particle.orbitRotYForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.ORBIT_ROT * 4 + 8, (float) particle.orbitRotZForGpu());

        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WHOLE_OFFSET * 4, (float) particle.wholeOffsetXForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WHOLE_OFFSET * 4 + 4, (float) particle.wholeOffsetYForGpu());
        buffer.putFloat(baseBytes + VicGpuParticleRecordLayout.WHOLE_OFFSET * 4 + 8, (float) particle.wholeOffsetZForGpu());

        buffer.putInt(baseBytes + VicGpuParticleRecordLayout.PACKED_LIGHT * 4, LightCoordsUtil.FULL_BRIGHT);
        markCpuBufferDirty(slot);
        pushDirtySlotToGpu(slot);
    }
}
