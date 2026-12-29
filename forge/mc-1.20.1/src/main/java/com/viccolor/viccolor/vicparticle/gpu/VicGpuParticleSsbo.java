package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;

/**
 * 粒子 SSBO：Compute 与 Instancing 顶点着色器共用同一块显存（binding 0）。
 * binding 1 = 绘制索引；binding 2 = 可见计数（atomic）；另含间接绘制命令缓冲。
 */
@OnlyIn(Dist.CLIENT)
final class VicGpuParticleSsbo {

    static final int PARTICLE_SSBO_BINDING = 0;
    static final int DRAW_INDEX_SSBO_BINDING = 1;
    static final int VISIBLE_COUNTER_SSBO_BINDING = 2;

    /** {@link org.lwjgl.opengl.GL42#GL_DRAW_INDIRECT_BUFFER} 命令：count, instanceCount, firstIndex, baseVertex, baseInstance */
    private static final int INDIRECT_COMMAND_BYTES = 5 * Integer.BYTES;

    private static final int INITIAL_SLOTS = 4096;

    private int particleSsbo = -1;
    private int drawIndexSsbo = -1;
    private int visibleCounterSsbo = -1;
    private int indirectDrawBuffer = -1;
    private ByteBuffer particleCpuBuffer =
            MemoryUtil.memAlloc(INITIAL_SLOTS * VicGpuParticleRecordLayout.RECORD_BYTES);
    private ByteBuffer indexCpuBuffer = MemoryUtil.memAlloc(INITIAL_SLOTS * Integer.BYTES);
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
        int oldParticleBytes = slotCapacity * VicGpuParticleRecordLayout.RECORD_BYTES;
        int oldIndexBytes = slotCapacity * Integer.BYTES;
        ByteBuffer oldParticle = particleCpuBuffer;
        ByteBuffer oldIndex = indexCpuBuffer;
        particleCpuBuffer = MemoryUtil.memAlloc(newCap * VicGpuParticleRecordLayout.RECORD_BYTES);
        indexCpuBuffer = MemoryUtil.memAlloc(newCap * Integer.BYTES);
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
        MemoryUtil.memFree(oldParticle);
        MemoryUtil.memFree(oldIndex);
        slotCapacity = newCap;
        if (particleSsbo >= 0) {
            GL43.glDeleteBuffers(particleSsbo);
            particleSsbo = -1;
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

    long estimatedVramBytes(int activeSlots) {
        long particleBytes = (long) activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        long indexBytes = (long) activeSlots * Integer.BYTES;
        return particleBytes + indexBytes + INDIRECT_COMMAND_BYTES + 16L;
    }

    void resetVisibleCounter() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, visibleCounterSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, 4, GL43.GL_DYNAMIC_DRAW);
        int zero = 0;
        java.nio.IntBuffer one = org.lwjgl.system.MemoryUtil.memAllocInt(1);
        one.put(0, 0);
        GL43.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, one);
        org.lwjgl.system.MemoryUtil.memFree(one);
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

    int readVisibleCount() {
        ensureGpuBuffers();
        java.nio.IntBuffer buf = org.lwjgl.system.MemoryUtil.memAllocInt(1);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, visibleCounterSsbo);
        GL43.glGetBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, buf);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        int count = buf.get(0);
        org.lwjgl.system.MemoryUtil.memFree(buf);
        return count;
    }

    void writeIndirectInstanceCount(int instanceCount) {
        ensureGpuBuffers();
        if (indirectDrawBuffer < 0) {
            indirectDrawBuffer = GL43.glGenBuffers();
        }
        java.nio.IntBuffer cmd = org.lwjgl.system.MemoryUtil.memAllocInt(5);
        cmd.put(0, 6);
        cmd.put(1, Math.max(0, instanceCount));
        cmd.put(2, 0);
        cmd.put(3, 0);
        cmd.put(4, 0);
        cmd.flip();
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, indirectDrawBuffer);
        GL43.glBufferData(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, cmd, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, 0);
        org.lwjgl.system.MemoryUtil.memFree(cmd);
    }

    void bindForCull() {
        bindForCompute();
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, drawIndexSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, visibleCounterSsbo);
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

    void uploadParticleBuffer(int activeSlots) {
        ensureGpuBuffers();
        int bytes = activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        particleCpuBuffer.limit(bytes);
        particleCpuBuffer.position(0);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, particleSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, particleCpuBuffer, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    /** Compute 完成后将 SSBO 读回 CPU  staging，供实例同步与死亡压实。 */
    void downloadParticleBuffer(int activeSlots) {
        if (activeSlots <= 0) {
            return;
        }
        ensureGpuBuffers();
        int bytes = activeSlots * VicGpuParticleRecordLayout.RECORD_BYTES;
        particleCpuBuffer.clear();
        particleCpuBuffer.limit(bytes);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, particleSsbo);
        GL43.glGetBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, particleCpuBuffer);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        particleCpuBuffer.position(0);
        particleCpuBuffer.limit(bytes);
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

    void bindForCompute() {
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_BINDING, particleSsbo);
    }

    void bindForDraw() {
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_BINDING, particleSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, drawIndexSsbo);
    }

    void unbindAll() {
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, PARTICLE_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, 0);
    }

    void destroy() {
        unbindAll();
        if (particleSsbo >= 0) {
            GL43.glDeleteBuffers(particleSsbo);
            particleSsbo = -1;
        }
        if (drawIndexSsbo >= 0) {
            GL43.glDeleteBuffers(drawIndexSsbo);
            drawIndexSsbo = -1;
        }
        if (particleCpuBuffer != null) {
            MemoryUtil.memFree(particleCpuBuffer);
            particleCpuBuffer = null;
        }
        if (indexCpuBuffer != null) {
            MemoryUtil.memFree(indexCpuBuffer);
            indexCpuBuffer = null;
        }
    }

    private void ensureGpuBuffers() {
        if (particleSsbo < 0) {
            particleSsbo = GL43.glGenBuffers();
        }
        if (drawIndexSsbo < 0) {
            drawIndexSsbo = GL43.glGenBuffers();
        }
        if (visibleCounterSsbo < 0) {
            visibleCounterSsbo = GL43.glGenBuffers();
        }
        if (indirectDrawBuffer < 0) {
            indirectDrawBuffer = GL43.glGenBuffers();
            writeIndirectInstanceCount(0);
        }
    }
}
