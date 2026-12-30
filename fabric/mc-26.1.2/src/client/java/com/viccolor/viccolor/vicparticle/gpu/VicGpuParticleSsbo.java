// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

/**
 * 粒子 SSBO：Compute 与 Instancing 顶点着色器共用粒子显存（binding 0）。
 *
 * <p>P4-2 Ping-Pong：compute 读 binding 0、写 binding 4；每 tick 结束后 swap，
 * draw/cull 始终读 swap 后的 binding 0（最新 sim 输出）。
 */
final class VicGpuParticleSsbo {

    private static final Logger LOGGER = LogUtils.getLogger();

    static final int PARTICLE_SSBO_BINDING = 0;
    /** P4-2：compute 输出缓冲（与 binding 0 组成 ping-pong）。 */
    static final int PARTICLE_SSBO_WRITE_BINDING = 4;
    static final int DRAW_INDEX_SSBO_BINDING = 1;
    static final int VISIBLE_COUNTER_SSBO_BINDING = 2;
    /** P3：与 {@link org.lwjgl.opengl.GL42#GL_DRAW_INDIRECT_BUFFER} 同一块缓冲，供 finalize compute 写入。 */
    static final int INDIRECT_SSBO_BINDING = 3;

    /** {@link org.lwjgl.opengl.GL42#GL_DRAW_INDIRECT_BUFFER} 命令：count, instanceCount, firstIndex, baseVertex, baseInstance */
    private static final int INDIRECT_COMMAND_BYTES = 5 * Integer.BYTES;

    private static final int INITIAL_SLOTS = 4096;

    private int particleSsboA = -1;
    private int particleSsboB = -1;
    /** 0 = A 为读缓冲，1 = B 为读缓冲；写缓冲为 1-readIndex。 */
    private int readIndex;
    private int drawIndexSsbo = -1;
    private int visibleCounterSsbo = -1;
    private int indirectDrawBuffer = -1;
    private ByteBuffer particleCpuBuffer =
            VicGpuDirectBufferPool.acquire(INITIAL_SLOTS * VicGpuParticleRecordLayout.RECORD_BYTES);
    private ByteBuffer indexCpuBuffer =
            VicGpuDirectBufferPool.acquire(INITIAL_SLOTS * Integer.BYTES);
    private final java.nio.IntBuffer scratchInt1 = MemoryUtil.memAllocInt(1);
    private final java.nio.IntBuffer scratchInt5 = MemoryUtil.memAllocInt(5);
    private int slotCapacity = INITIAL_SLOTS;

    VicGpuParticleSsbo() {
        particleCpuBuffer.order(ByteOrder.nativeOrder());
        indexCpuBuffer.order(ByteOrder.nativeOrder());
    }

    ByteBuffer particleCpuBuffer() {
        return particleCpuBuffer;
    }

    ByteBuffer indexCpuBuffer() {
        return indexCpuBuffer;
    }

    int slotCapacity() {
        return slotCapacity;
    }

    boolean pingPongEnabled() {
        return VicGpuComputeConfig.enableSimPingPong();
    }

    /**
     * compute 完成后调用：读/写角色互换，使 {@link #readParticleSsbo()} 指向本帧 sim 输出供 draw 使用。
     */
    void swapPingPongAfterCompute() {
        if (!pingPongEnabled()) {
            return;
        }
        readIndex = 1 - readIndex;
        VicGpuSimReadbackAudit.onSwap(readIndex);
    }

    void resetPingPong() {
        readIndex = 0;
    }

    boolean hasPeakCapacity() {
        return slotCapacity > INITIAL_SLOTS;
    }

    /** clear / 光影切换后丢弃 GPU sim 缓冲，避免陈旧 wholeOffset/velocity 污染新 spawn。 */
    void invalidateGpuSimBuffers() {
        invalidateParticleGpuBuffers();
    }

    /** clear 后回收峰值 SSBO / CPU staging（保留 INITIAL_SLOTS 预分配）。 */
    void shrinkToInitial(boolean clearCpuStaging) {
        unbindAll();
        if (slotCapacity <= INITIAL_SLOTS) {
            if (clearCpuStaging) {
                particleCpuBuffer.clear();
                particleCpuBuffer.limit(particleCpuBuffer.capacity());
                indexCpuBuffer.clear();
                indexCpuBuffer.limit(indexCpuBuffer.capacity());
            }
            invalidateParticleGpuBuffers();
            readIndex = 0;
            return;
        }
        VicGpuDirectBufferPool.release(particleCpuBuffer);
        VicGpuDirectBufferPool.release(indexCpuBuffer);
        particleCpuBuffer =
                VicGpuDirectBufferPool.acquire(INITIAL_SLOTS * VicGpuParticleRecordLayout.RECORD_BYTES);
        indexCpuBuffer = VicGpuDirectBufferPool.acquire(INITIAL_SLOTS * Integer.BYTES);
        particleCpuBuffer.order(ByteOrder.nativeOrder());
        indexCpuBuffer.order(ByteOrder.nativeOrder());
        slotCapacity = INITIAL_SLOTS;
        invalidateParticleGpuBuffers();
        readIndex = 0;
    }

    /**
     * upload/download 会把 {@link ByteBuffer#limit()} 收紧到当时的 activeSlots；批量 spawn 写入更高槽位前须恢复可写范围。
     */
    void ensureRecordWritable(int slot) {
        int requiredSlots = slot + 1;
        ensureSlotCapacity(requiredSlots);
        int requiredBytes = requiredSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        if (particleCpuBuffer.limit() < requiredBytes) {
            particleCpuBuffer.limit(requiredBytes);
        }
    }

    void ensureSlotCapacity(int requiredSlots) {
        if (requiredSlots <= slotCapacity) {
            return;
        }
        int newCap = Math.max(requiredSlots, slotCapacity + (slotCapacity >> 1) + 1024);
        long projected =
                VicGpuMemoryManager.estimateTotalVramBytes()
                        - estimatedVramBytes(slotCapacity)
                        + estimatedVramBytes(newCap);
        VicGpuMemoryManager.beforeBufferGrowth(projected);
        int oldParticleBytes = slotCapacity * VicGpuParticleRecordLayout.RECORD_BYTES;
        int oldIndexBytes = slotCapacity * Integer.BYTES;
        ByteBuffer oldParticle = particleCpuBuffer;
        ByteBuffer oldIndex = indexCpuBuffer;
        particleCpuBuffer =
                VicGpuDirectBufferPool.acquire(newCap * VicGpuParticleRecordLayout.RECORD_BYTES);
        indexCpuBuffer = VicGpuDirectBufferPool.acquire(newCap * Integer.BYTES);
        particleCpuBuffer.order(ByteOrder.nativeOrder());
        indexCpuBuffer.order(ByteOrder.nativeOrder());
        if (oldParticle != null && oldParticleBytes > 0) {
            oldParticle.position(0);
            oldParticle.limit(oldParticleBytes);
            particleCpuBuffer.put(oldParticle);
        }
        if (oldIndex != null && oldIndexBytes > 0) {
            oldIndex.position(0);
            oldIndex.limit(oldIndexBytes);
            indexCpuBuffer.put(oldIndex);
        }
        VicGpuDirectBufferPool.release(oldParticle);
        VicGpuDirectBufferPool.release(oldIndex);
        slotCapacity = newCap;
        invalidateParticleGpuBuffers();
    }

    long estimatedVramBytes(int activeSlots) {
        long particleBytes = (long) activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        if (pingPongEnabled()) {
            particleBytes *= 2L;
        }
        long indexBytes = (long) activeSlots * Integer.BYTES;
        return particleBytes + indexBytes + INDIRECT_COMMAND_BYTES + 16L;
    }

    void resetVisibleCounter() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, visibleCounterSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, 4, GL43.GL_DYNAMIC_DRAW);
        scratchInt1.put(0, 0);
        GL43.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, scratchInt1);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    void clearDrawIndices(int activeSlots) {
        if (activeSlots <= 0) {
            return;
        }
        ensureSlotCapacity(activeSlots);
        indexCpuBuffer.clear();
        int bytes = activeSlots * Integer.BYTES;
        for (int i = 0; i < bytes; i++) {
            indexCpuBuffer.put((byte) 0);
        }
        indexCpuBuffer.clear();
        indexCpuBuffer.limit(bytes);
    }

    int readVisibleCountForStats() {
        return readVisibleCount();
    }

    private int readVisibleCount() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, visibleCounterSsbo);
        GL43.glGetBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, scratchInt1);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        return scratchInt1.get(0);
    }

    void resetIndirectDrawCommand() {
        writeIndirectInstanceCount(0);
    }

    void writeIndirectInstanceCount(int instanceCount) {
        ensureGpuBuffers();
        if (indirectDrawBuffer < 0) {
            indirectDrawBuffer = GL43.glGenBuffers();
        }
        scratchInt5.put(0, 6);
        scratchInt5.put(1, Math.max(0, instanceCount));
        scratchInt5.put(2, 0);
        scratchInt5.put(3, 0);
        scratchInt5.put(4, 0);
        scratchInt5.limit(5);
        scratchInt5.position(0);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, indirectDrawBuffer);
        GL43.glBufferData(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, scratchInt5, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, 0);
    }

    void bindForCull() {
        bindParticleForDraw();
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, drawIndexSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, visibleCounterSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, INDIRECT_SSBO_BINDING, indirectDrawBuffer);
    }

    void bindForFinalize() {
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, visibleCounterSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, INDIRECT_SSBO_BINDING, indirectDrawBuffer);
    }

    void bindIndirectDraw() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, indirectDrawBuffer);
    }

    void unbindIndirectDraw() {
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, 0);
    }

    int indirectDrawBufferId() {
        ensureGpuBuffers();
        return indirectDrawBuffer;
    }

    /** tick 前：CPU staging → 本帧 compute 读缓冲；ping-pong 时同时确保写缓冲已分配容量。 */
    void uploadParticleBuffer(int activeSlots) {
        uploadParticleBufferToGpu(readParticleSsbo(), activeSlots);
        ensureParticleGpuBufferCapacity(writeParticleSsbo(), activeSlots);
    }

    /**
     * P6 零读回：仅扩容 GPU 缓冲，不 glBufferData 覆盖读缓冲（sim 状态保留在 GPU ping-pong 上）。
     * 新 spawn 由 {@link VicGpuParticleSimPool#uploadForCompute} 经 dirty slot 局部上传。
     */
    void ensureGpuCapacityForCompute(int activeSlots) {
        ensurePingPongCapacity(activeSlots);
    }

    /** render 前：迟到的 spawn 写入 draw 读缓冲（swap 后 binding 0 即 sim 输出）。 */
    void uploadParticleBufferForDraw(int activeSlots) {
        uploadParticleBufferToGpu(readParticleSsbo(), activeSlots);
    }

    /** P6-5：仅上传 spawn / release 改写的槽位，不 clobber 全缓冲。ping-pong 时双缓冲同步，避免 compute 读侧残留陈旧 wholeOffset/FLAG。 */
    void uploadDirtyParticleSlots(it.unimi.dsi.fastutil.ints.IntCollection slots) {
        if (slots.isEmpty()) {
            return;
        }
        int maxSlot = -1;
        var preview = slots.intIterator();
        while (preview.hasNext()) {
            maxSlot = Math.max(maxSlot, preview.nextInt());
        }
        ensurePingPongCapacity(maxSlot + 1);
        ensureGpuBuffers();
        uploadDirtyParticleSlotsToBuffer(readParticleSsbo(), slots);
        if (pingPongEnabled()) {
            uploadDirtyParticleSlotsToBuffer(writeParticleSsbo(), slots);
        }
    }

    private void uploadDirtyParticleSlotsToBuffer(
            int bufferId, it.unimi.dsi.fastutil.ints.IntCollection slots) {
        int recordBytes = VicGpuParticleRecordLayout.RECORD_BYTES;
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, bufferId);
        ByteBuffer cpu = particleCpuBuffer();
        var iter = slots.intIterator();
        while (iter.hasNext()) {
            int slot = iter.nextInt();
            int offset = slot * recordBytes;
            cpu.position(offset);
            cpu.limit(offset + recordBytes);
            GL43.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, offset, cpu);
        }
        cpu.clear();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    /** Compute 完成后同步到 CPU，容量异常时返回 false，防止把旧缓冲当作本 tick 的结果。 */
    boolean downloadParticleBuffer(int activeSlots) {
        if (activeSlots <= 0) {
            return true;
        }
        return downloadParticleBufferFromGpu(readParticleSsbo(), activeSlots);
    }

    void uploadDrawIndices(int indexCount) {
        ensureGpuBuffers();
        int bytes = indexCount * Integer.BYTES;
        indexCpuBuffer.limit(bytes);
        indexCpuBuffer.position(0);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, drawIndexSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, indexCpuBuffer, GL43.GL_STREAM_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    /** P4-2：binding 0 = 读，binding 4 = 写（非 ping-pong 时同一块缓冲）。 */
    void bindForCompute() {
        ensureGpuBuffers();
        int read = readParticleSsbo();
        int write = writeParticleSsbo();
        if (VicGpuSimReadbackAudit.isActive()) {
            VicGpuGlDebugLabels.labelBuffer(particleSsboA, "VicColor particle SSBO A");
            if (particleSsboB >= 0) {
                VicGpuGlDebugLabels.labelBuffer(particleSsboB, "VicColor particle SSBO B");
            }
        }
        VicGpuSimReadbackAudit.onComputeBind(read, write, readIndex);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_BINDING, read);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_WRITE_BINDING, write);
    }

    void bindForDraw() {
        bindParticleForDraw();
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, drawIndexSsbo);
    }

    void unbindAll() {
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_WRITE_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, INDIRECT_SSBO_BINDING, 0);
    }

    void destroy() {
        unbindAll();
        if (particleSsboA >= 0) {
            GL43.glDeleteBuffers(particleSsboA);
            particleSsboA = -1;
        }
        if (particleSsboB >= 0) {
            GL43.glDeleteBuffers(particleSsboB);
            particleSsboB = -1;
        }
        if (drawIndexSsbo >= 0) {
            GL43.glDeleteBuffers(drawIndexSsbo);
            drawIndexSsbo = -1;
        }
        if (particleCpuBuffer != null) {
            VicGpuDirectBufferPool.release(particleCpuBuffer);
            particleCpuBuffer = null;
        }
        if (indexCpuBuffer != null) {
            VicGpuDirectBufferPool.release(indexCpuBuffer);
            indexCpuBuffer = null;
        }
        MemoryUtil.memFree(scratchInt1);
        MemoryUtil.memFree(scratchInt5);
        readIndex = 0;
    }

    private void bindParticleForDraw() {
        ensureGpuBuffers();
        int read = readParticleSsbo();
        VicGpuSimReadbackAudit.onDrawBind(read);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_BINDING, read);
    }

    private int readParticleSsbo() {
        ensureGpuBuffers();
        // 重载后关闭 ping-pong 时，上一帧可能停在 B，但写缓冲已固定为 A。
        return !pingPongEnabled() || readIndex == 0 ? particleSsboA : particleSsboB;
    }

    private int writeParticleSsbo() {
        ensureGpuBuffers();
        if (!pingPongEnabled()) {
            return particleSsboA;
        }
        return readIndex == 0 ? particleSsboB : particleSsboA;
    }

    private void uploadParticleBufferToGpu(int bufferId, int activeSlots) {
        if (activeSlots <= 0) {
            return;
        }
        ensureGpuBuffers();
        int bytes = activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        particleCpuBuffer.limit(bytes);
        particleCpuBuffer.position(0);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, bufferId);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, particleCpuBuffer, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    private boolean downloadParticleBufferFromGpu(int bufferId, int activeSlots) {
        ensureGpuBuffers();
        int bytes = activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        int gpuBytes = queryBufferSizeBytes(bufferId);
        if (gpuBytes < bytes) {
            LOGGER.warn(
                    "VicColor GPU: particle SSBO {} size {} B < readback {} B (activeSlots={}); skipping download",
                    bufferId,
                    gpuBytes,
                    bytes,
                    activeSlots);
            return false;
        }
        particleCpuBuffer.clear();
        particleCpuBuffer.limit(bytes);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, bufferId);
        // glGetBufferSubData 是缓冲读回，不能仅依赖相邻 compute 之间的 SHADER_STORAGE 屏障。
        GL43.glMemoryBarrier(GL43.GL_BUFFER_UPDATE_BARRIER_BIT);
        VicGpuSyncAudit.onSimMemoryBarrier();
        GL43.glGetBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, particleCpuBuffer);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        VicGpuSimReadbackAudit.onParticleReadback(bytes);
        particleCpuBuffer.position(0);
        particleCpuBuffer.limit(bytes);
        return true;
    }

    /** ping-pong 写缓冲扩容；零读回 growth 时 glCopyBufferSubData 保留已有 sim 状态。 */
    private void ensurePingPongCapacity(int activeSlots) {
        if (activeSlots <= 0) {
            return;
        }
        ensureGpuBuffers();
        particleSsboA = growParticleBufferPreserving(particleSsboA, activeSlots);
        if (pingPongEnabled()) {
            particleSsboB = growParticleBufferPreserving(particleSsboB, activeSlots);
        }
    }

    /**
     * 扩容 SSBO；若已有 GPU 数据则复制到新缓冲，避免 highWaterMark 增长时 wipe 其它槽位。
     *
     * @return 实际使用的 buffer id（可能为新 gen）
     */
    private int growParticleBufferPreserving(int bufferId, int activeSlots) {
        if (bufferId < 0) {
            return bufferId;
        }
        int bytes = activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        int oldBytes = queryBufferSizeBytes(bufferId);
        if (oldBytes >= bytes) {
            return bufferId;
        }
        if (oldBytes <= 0) {
            GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, bufferId);
            GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, GL43.GL_DYNAMIC_DRAW);
            GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
            return bufferId;
        }
        int newBuffer = GL43.glGenBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, newBuffer);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL31.GL_COPY_READ_BUFFER, bufferId);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, newBuffer);
        GL43.glCopyBufferSubData(
                org.lwjgl.opengl.GL31.GL_COPY_READ_BUFFER,
                GL43.GL_SHADER_STORAGE_BUFFER,
                0,
                0,
                oldBytes);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL31.GL_COPY_READ_BUFFER, 0);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        GL43.glDeleteBuffers(bufferId);
        return newBuffer;
    }

    private void ensureParticleGpuBufferCapacity(int bufferId, int activeSlots) {
        if (activeSlots <= 0 || bufferId < 0) {
            return;
        }
        int bytes = activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        ensureGpuBuffers();
        if (queryBufferSizeBytes(bufferId) >= bytes) {
            return;
        }
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, bufferId);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    private int queryBufferSizeBytes(int bufferId) {
        if (bufferId < 0) {
            return 0;
        }
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, bufferId);
        GL43.glGetBufferParameteriv(GL43.GL_SHADER_STORAGE_BUFFER, GL43.GL_BUFFER_SIZE, scratchInt1);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        return scratchInt1.get(0);
    }

    private void invalidateParticleGpuBuffers() {
        if (particleSsboA >= 0) {
            GL43.glDeleteBuffers(particleSsboA);
            particleSsboA = -1;
        }
        if (particleSsboB >= 0) {
            GL43.glDeleteBuffers(particleSsboB);
            particleSsboB = -1;
        }
        if (drawIndexSsbo >= 0) {
            GL43.glDeleteBuffers(drawIndexSsbo);
            drawIndexSsbo = -1;
        }
        if (visibleCounterSsbo >= 0) {
            GL43.glDeleteBuffers(visibleCounterSsbo);
            visibleCounterSsbo = -1;
        }
        if (indirectDrawBuffer >= 0) {
            GL43.glDeleteBuffers(indirectDrawBuffer);
            indirectDrawBuffer = -1;
        }
    }

    private void ensureGpuBuffers() {
        if (particleSsboA < 0) {
            particleSsboA = GL43.glGenBuffers();
        }
        if (pingPongEnabled() && particleSsboB < 0) {
            particleSsboB = GL43.glGenBuffers();
        }
        if (drawIndexSsbo < 0) {
            drawIndexSsbo = GL43.glGenBuffers();
        }
        if (visibleCounterSsbo < 0) {
            visibleCounterSsbo = GL43.glGenBuffers();
        }
        if (indirectDrawBuffer < 0) {
            indirectDrawBuffer = GL43.glGenBuffers();
            resetIndirectDrawCommand();
        }
    }
}
