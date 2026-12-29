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
import net.minecraft.client.renderer.LightTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** GPU 粒子槽位池：SSBO 记录分配、CPU 写入初始状态、GPU 计算后同步回 {@link VicGpuParticleInstance}。 */
@OnlyIn(Dist.CLIENT)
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

    private VicGpuParticleSimPool() {}

    static {
        applyVramBudget();
    }

    public static void applyVramBudget() {
        int budgetSlots = VicGpuComputeConfig.maxSlotsFromVramBudget();
        if (budgetSlots == maxSlots) {
            VicGpuPerformanceMonitor.recordVramUsage(SSBO.estimatedVramBytes(highWaterMark));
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
        VicGpuPerformanceMonitor.recordVramUsage(SSBO.estimatedVramBytes(highWaterMark));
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
        if (slot < 0 || slot >= maxSlots || !slotUsed[slot]) {
            return;
        }
        slotUsed[slot] = false;
        clearRecordFlags(slot);
        freeSlots[freeCount++] = slot;
    }

    public static void clearAll() {
        Arrays.fill(slotUsed, false);
        freeCount = 0;
        highWaterMark = 0;
        cpuBufferDirty = false;
    }

    public static boolean isSlotActive(int slot) {
        return slot >= 0 && slot < maxSlots && slotUsed[slot];
    }

    /** CPU staging 中该槽位仍为存活（用于 SSBO 绘制前校验，避免读到回收槽位的死亡标记）。 */
    public static boolean isSlotRenderable(int slot) {
        if (!isSlotActive(slot)) {
            return false;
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
        if (!cpuBufferDirty || !VicGpuComputePipeline.isRuntimeEnabled()) {
            return;
        }
        int slots = highWaterMark;
        if (slots <= 0) {
            cpuBufferDirty = false;
            return;
        }
        uploadForCompute(slots);
        cpuBufferDirty = false;
    }

    public static int highWaterMark() {
        return highWaterMark;
    }

    public static void uploadForCompute(int activeSlots) {
        SSBO.uploadParticleBuffer(activeSlots);
        cpuBufferDirty = false;
        VicGpuPerformanceMonitor.recordVramUsage(SSBO.estimatedVramBytes(activeSlots));
    }

    private static void markCpuBufferDirty() {
        cpuBufferDirty = true;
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
        float wx = buffer.getFloat(base + VicGpuParticleRecordLayout.WORLD_POS * 4);
        float wy = buffer.getFloat(base + VicGpuParticleRecordLayout.WORLD_POS * 4 + 4);
        float wz = buffer.getFloat(base + VicGpuParticleRecordLayout.WORLD_POS * 4 + 8);
        float px = buffer.getFloat(base + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4);
        float py = buffer.getFloat(base + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4 + 4);
        float pz = buffer.getFloat(base + VicGpuParticleRecordLayout.PREV_WORLD_POS * 4 + 8);
        float quad = buffer.getFloat(base + VicGpuParticleRecordLayout.QUAD_SIZE * 4);
        int flags = buffer.getInt(base + VicGpuParticleRecordLayout.FLAGS * 4);
        float cr = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4);
        float cg = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 4);
        float cb = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 8);
        float ca = buffer.getFloat(base + VicGpuParticleRecordLayout.COLOR_CONST * 4 + 12);

        instance.xo = px;
        instance.yo = py;
        instance.zo = pz;
        instance.x = wx;
        instance.y = wy;
        instance.z = wz;
        instance.quadSize = quad;
        instance.applyColor(cr, cg, cb, ca);
        if ((flags & VicGpuParticleRecordLayout.FLAG_ALIVE) == 0) {
            instance.remove();
        } else {
            instance.alive = true;
        }
        int age = (int) buffer.getFloat(base + VicGpuParticleRecordLayout.AGE * 4);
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
            return -1;
        }
        int slot = highWaterMark++;
        slotUsed[slot] = true;
        return slot;
    }

    private static void clearRecordFlags(int slot) {
        SSBO.ensureRecordWritable(slot);
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        int byteIndex = slot * VicGpuParticleRecordLayout.RECORD_BYTES + VicGpuParticleRecordLayout.FLAGS * 4;
        buffer.putInt(byteIndex, 0);
        markCpuBufferDirty();
    }

    static void writeRecord(SingleParticle particle, int slot, VicGpuSingleGpuProfile profile) {
        SSBO.ensureRecordWritable(slot);
        ByteBuffer buffer = SSBO.particleCpuBuffer();
        int baseBytes = slot * VicGpuParticleRecordLayout.RECORD_BYTES;

        VicParticleBindings b = particle.bindingsForGpu();
        float scale = VicParticleExpressionUtil.evalScaleChannel(particle.scaleFormulaForGpu(), b);
        float cr = VicParticleExpressionUtil.evalColorChannel(particle.colorFormulaRForGpu(), b);
        float cg = VicParticleExpressionUtil.evalColorChannel(particle.colorFormulaGForGpu(), b);
        float cb = VicParticleExpressionUtil.evalColorChannel(particle.colorFormulaBForGpu(), b);
        float ca = VicParticleExpressionUtil.evalColorChannel(particle.colorFormulaAForGpu(), b);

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
        buffer.putFloat(
                baseBytes + VicGpuParticleRecordLayout.MAX_AGE * 4,
                VicParticleAge.usesVicMaxAge((int) b.maxAge) ? (float) b.maxAge : 0f);
        buffer.putInt(baseBytes + VicGpuParticleRecordLayout.LIFETIME * 4, particle.instance().lifetime);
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

        buffer.putInt(baseBytes + VicGpuParticleRecordLayout.PACKED_LIGHT * 4, LightTexture.FULL_BRIGHT);
        markCpuBufferDirty();
    }
}
