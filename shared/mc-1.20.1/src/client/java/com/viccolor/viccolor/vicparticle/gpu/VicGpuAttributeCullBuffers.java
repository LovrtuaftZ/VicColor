// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;

/** P3：Attribute-instanced GPU cull 专用 SSBO / 间接绘制缓冲。 */
final class VicGpuAttributeCullBuffers {

    static final int WORLD_SSBO_BINDING = 0;
    static final int DRAW_INDEX_SSBO_BINDING = 1;
    static final int VISIBLE_COUNTER_SSBO_BINDING = 2;
    static final int SOURCE_INSTANCE_SSBO_BINDING = 0;

    private static final int INITIAL_CAPACITY = 4096;
    private static final int INDIRECT_COMMAND_BYTES = 5 * Integer.BYTES;

    private int worldSsbo = -1;
    private int sourceInstanceSsbo = -1;
    private int drawIndexSsbo = -1;
    private int visibleCounterSsbo = -1;
    private int destInstanceSsbo = -1;
    private int indirectDrawBuffer = -1;

    private ByteBuffer worldUploadBuffer =
            VicGpuDirectBufferPool.acquire(INITIAL_CAPACITY * 4 * Float.BYTES);
    private ByteBuffer sourceUploadBuffer =
            VicGpuDirectBufferPool.acquire(INITIAL_CAPACITY * VicGpuInstanceBuffer.INSTANCE_STRIDE);
    private final java.nio.IntBuffer scratchInt1 = MemoryUtil.memAllocInt(1);
    private final java.nio.IntBuffer scratchInt5 = MemoryUtil.memAllocInt(5);
    private int capacityInstances = INITIAL_CAPACITY;

    VicGpuAttributeCullBuffers() {
        worldUploadBuffer.order(ByteOrder.nativeOrder());
        sourceUploadBuffer.order(ByteOrder.nativeOrder());
    }

    void ensureCapacity(int count) {
        if (count <= capacityInstances) {
            return;
        }
        int newCap = Math.max(count, capacityInstances + (capacityInstances >> 1) + 1024);
        long perInstance =
                VicGpuInstanceBuffer.INSTANCE_STRIDE + 4L * Float.BYTES + VicGpuInstanceBuffer.INSTANCE_STRIDE;
        long projected =
                VicGpuMemoryManager.estimateTotalVramBytes()
                        - estimatedVramBytes()
                        + newCap * perInstance * 3L;
        VicGpuMemoryManager.beforeBufferGrowth(projected);
        worldUploadBuffer = VicGpuDirectBufferPool.grow(worldUploadBuffer, newCap * 4 * Float.BYTES);
        sourceUploadBuffer =
                VicGpuDirectBufferPool.grow(
                        sourceUploadBuffer, newCap * VicGpuInstanceBuffer.INSTANCE_STRIDE);
        capacityInstances = newCap;
        deleteGpuBuffers();
    }

    void uploadWorldPositions(float[] wx, float[] wy, float[] wz, float[] radii, int count) {
        ensureCapacity(count);
        ensureGpuBuffers();
        worldUploadBuffer.clear();
        for (int i = 0; i < count; i++) {
            worldUploadBuffer.putFloat(wx[i]);
            worldUploadBuffer.putFloat(wy[i]);
            worldUploadBuffer.putFloat(wz[i]);
            worldUploadBuffer.putFloat(radii[i]);
        }
        worldUploadBuffer.flip();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, worldSsbo);
        GL43.glBufferData(
                GL43.GL_SHADER_STORAGE_BUFFER,
                worldUploadBuffer,
                GL43.GL_STREAM_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    void uploadSourceInstances(ByteBuffer instanceData, int count) {
        ensureCapacity(count);
        ensureGpuBuffers();
        int bytes = count * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        instanceData.limit(bytes);
        instanceData.position(0);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, sourceInstanceSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, instanceData, GL43.GL_STREAM_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    /** P6-3：instance VBO → source SSBO，跳过 CPU staging snapshot。 */
    void uploadSourceFromInstanceVbo(int instanceVbo, int count) {
        if (instanceVbo < 0 || count <= 0) {
            return;
        }
        ensureCapacity(count);
        ensureGpuBuffers();
        long bytes = (long) count * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, sourceInstanceSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, GL43.GL_STREAM_DRAW);
        GlStateManager._glBindBuffer(GL31.GL_COPY_READ_BUFFER, instanceVbo);
        GL43.glCopyBufferSubData(
                GL31.GL_COPY_READ_BUFFER, GL43.GL_SHADER_STORAGE_BUFFER, 0, 0, bytes);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        GlStateManager._glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
    }

    void resetCullState(int activeCount) {
        ensureGpuBufferCapacity(activeCount);
        resetVisibleCounter();
        resetIndirectDrawCommand();
    }

    /** 与 {@link VicGpuParticleSsbo#resetVisibleCounter()} 一致：须先 glBufferData 再 atomicAdd。 */
    void resetVisibleCounter() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, visibleCounterSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, 4, GL43.GL_DYNAMIC_DRAW);
        scratchInt1.put(0, 0);
        GL43.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, scratchInt1);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    void resetIndirectDrawCommand() {
        ensureGpuBuffers();
        scratchInt5.put(0, 6);
        scratchInt5.put(1, 0);
        scratchInt5.put(2, 0);
        scratchInt5.put(3, 0);
        scratchInt5.put(4, 0);
        scratchInt5.limit(5);
        scratchInt5.position(0);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, indirectDrawBuffer);
        GL43.glBufferData(
                org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, scratchInt5, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, 0);
    }

    void bindForAttributeCull() {
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, WORLD_SSBO_BINDING, worldSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, drawIndexSsbo);
        GL43.glBindBufferBase(
                GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, visibleCounterSsbo);
    }

    void bindForAttributeCompact() {
        ensureGpuBuffers();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 0, sourceInstanceSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 1, drawIndexSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 2, visibleCounterSsbo);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 3, destInstanceSsbo);
    }

    void bindForFinalize() {
        ensureGpuBuffers();
        GL43.glBindBufferBase(
                GL43.GL_SHADER_STORAGE_BUFFER, VicGpuParticleSsbo.VISIBLE_COUNTER_SSBO_BINDING,
                visibleCounterSsbo);
        GL43.glBindBufferBase(
                GL43.GL_SHADER_STORAGE_BUFFER, VicGpuParticleSsbo.INDIRECT_SSBO_BINDING,
                indirectDrawBuffer);
    }

    void copyDestToInstanceVbo(int instanceVbo, int scannedCount) {
        if (instanceVbo < 0 || scannedCount <= 0) {
            return;
        }
        ensureGpuBuffers();
        long bytes = (long) scannedCount * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, destInstanceSsbo);
        GlStateManager._glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, instanceVbo);
        GL43.glCopyBufferSubData(
                GL43.GL_SHADER_STORAGE_BUFFER, GL31.GL_COPY_WRITE_BUFFER, 0, 0, bytes);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        GlStateManager._glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    void bindIndirectDraw() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(
                org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, indirectDrawBuffer);
    }

    void unbindIndirectDraw() {
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, 0);
    }

    void unbindAll() {
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, WORLD_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, DRAW_INDEX_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, VISIBLE_COUNTER_SSBO_BINDING, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 3, 0);
    }

    int readVisibleCountForStats() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, visibleCounterSsbo);
        GL43.glGetBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0, scratchInt1);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        return scratchInt1.get(0);
    }

    /** finalize 后 indirect 命令中的 instanceCount，与 drawIndirect 一致。 */
    int readIndirectInstanceCount() {
        ensureGpuBuffers();
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, indirectDrawBuffer);
        GL43.glGetBufferSubData(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, Integer.BYTES, scratchInt1);
        GlStateManager._glBindBuffer(org.lwjgl.opengl.GL42.GL_DRAW_INDIRECT_BUFFER, 0);
        return Math.max(0, scratchInt1.get(0));
    }

    boolean hasPeakCapacity() {
        return capacityInstances > INITIAL_CAPACITY;
    }

    long estimatedVramBytes() {
        long perInstance =
                VicGpuInstanceBuffer.INSTANCE_STRIDE + 4L * Float.BYTES + VicGpuInstanceBuffer.INSTANCE_STRIDE;
        long gpuSsbo = (long) capacityInstances * perInstance * 3L;
        long staging =
                (long) capacityInstances * (4L * Float.BYTES + VicGpuInstanceBuffer.INSTANCE_STRIDE);
        return gpuSsbo + staging + 64L;
    }

    void shrinkToFit(int requiredInstances) {
        int headroom = Math.max(512, requiredInstances >> 2);
        int target = Math.max(INITIAL_CAPACITY, requiredInstances + headroom);
        if (capacityInstances <= target) {
            return;
        }
        unbindAll();
        deleteGpuBuffers();
        VicGpuDirectBufferPool.release(worldUploadBuffer);
        VicGpuDirectBufferPool.release(sourceUploadBuffer);
        worldUploadBuffer = VicGpuDirectBufferPool.acquire(target * 4 * Float.BYTES);
        sourceUploadBuffer =
                VicGpuDirectBufferPool.acquire(target * VicGpuInstanceBuffer.INSTANCE_STRIDE);
        worldUploadBuffer.order(ByteOrder.nativeOrder());
        sourceUploadBuffer.order(ByteOrder.nativeOrder());
        capacityInstances = target;
    }

    void shrinkToInitial() {
        if (capacityInstances <= INITIAL_CAPACITY) {
            return;
        }
        unbindAll();
        deleteGpuBuffers();
        VicGpuDirectBufferPool.release(worldUploadBuffer);
        VicGpuDirectBufferPool.release(sourceUploadBuffer);
        worldUploadBuffer = VicGpuDirectBufferPool.acquire(INITIAL_CAPACITY * 4 * Float.BYTES);
        sourceUploadBuffer =
                VicGpuDirectBufferPool.acquire(INITIAL_CAPACITY * VicGpuInstanceBuffer.INSTANCE_STRIDE);
        worldUploadBuffer.order(ByteOrder.nativeOrder());
        sourceUploadBuffer.order(ByteOrder.nativeOrder());
        capacityInstances = INITIAL_CAPACITY;
    }

    void destroy() {
        unbindAll();
        deleteGpuBuffers();
        if (worldUploadBuffer != null) {
            VicGpuDirectBufferPool.release(worldUploadBuffer);
            worldUploadBuffer = null;
        }
        if (sourceUploadBuffer != null) {
            VicGpuDirectBufferPool.release(sourceUploadBuffer);
            sourceUploadBuffer = null;
        }
        MemoryUtil.memFree(scratchInt1);
        MemoryUtil.memFree(scratchInt5);
    }

    private void deleteGpuBuffers() {
        if (worldSsbo >= 0) {
            GL43.glDeleteBuffers(worldSsbo);
            worldSsbo = -1;
        }
        if (sourceInstanceSsbo >= 0) {
            GL43.glDeleteBuffers(sourceInstanceSsbo);
            sourceInstanceSsbo = -1;
        }
        if (drawIndexSsbo >= 0) {
            GL43.glDeleteBuffers(drawIndexSsbo);
            drawIndexSsbo = -1;
        }
        if (visibleCounterSsbo >= 0) {
            GL43.glDeleteBuffers(visibleCounterSsbo);
            visibleCounterSsbo = -1;
        }
        if (destInstanceSsbo >= 0) {
            GL43.glDeleteBuffers(destInstanceSsbo);
            destInstanceSsbo = -1;
        }
        if (indirectDrawBuffer >= 0) {
            GL43.glDeleteBuffers(indirectDrawBuffer);
            indirectDrawBuffer = -1;
        }
    }

    private void ensureGpuBufferCapacity(int activeCount) {
        ensureGpuBuffers();
        if (activeCount <= 0) {
            return;
        }
        long indexBytes = (long) activeCount * Integer.BYTES;
        long instanceBytes = (long) activeCount * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, drawIndexSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, indexBytes, GL43.GL_STREAM_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, destInstanceSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, instanceBytes, GL43.GL_STREAM_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    private void ensureGpuBuffers() {
        if (worldSsbo < 0) {
            worldSsbo = GL43.glGenBuffers();
        }
        if (sourceInstanceSsbo < 0) {
            sourceInstanceSsbo = GL43.glGenBuffers();
        }
        if (drawIndexSsbo < 0) {
            drawIndexSsbo = GL43.glGenBuffers();
        }
        if (visibleCounterSsbo < 0) {
            visibleCounterSsbo = GL43.glGenBuffers();
        }
        if (destInstanceSsbo < 0) {
            destInstanceSsbo = GL43.glGenBuffers();
        }
        if (indirectDrawBuffer < 0) {
            indirectDrawBuffer = GL43.glGenBuffers();
            resetIndirectDrawCommand();
        }
    }
}
