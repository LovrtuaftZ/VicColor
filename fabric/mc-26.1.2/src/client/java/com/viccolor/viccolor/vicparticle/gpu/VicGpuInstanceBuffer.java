// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.opengl.GlStateManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

/** CPU 并行填充实例数据并上传至 GPU 实例 VBO。 */
final class VicGpuInstanceBuffer {

    /** 字节步长：center(12) + scale(4) + color(16) + light(8) = 40 */
    static final int INSTANCE_STRIDE = 40;
    private static final int FLOATS_PER_INSTANCE = 8;
    private static final int INITIAL_CAPACITY = 4096;

    private ByteBuffer buffer = VicGpuDirectBufferPool.acquire(INITIAL_CAPACITY * INSTANCE_STRIDE);
    private float[] floatScratch;
    private int[] lightScratch;
    private int instanceVbo = -1;
    private int capacityInstances = INITIAL_CAPACITY;

    VicGpuInstanceBuffer() {
        buffer.order(ByteOrder.nativeOrder());
    }

    int vboId() {
        ensureGpuBuffer();
        return instanceVbo;
    }

    void ensureGpuBuffer() {
        if (instanceVbo >= 0) {
            return;
        }
        instanceVbo = GL33.glGenBuffers();
    }

    void upload(List<VicGpuParticleInstance> instances, Camera camera, float partialTick) {
        int count = fillStagingFromInstances(instances, camera, partialTick);
        uploadStaging(count);
    }

    int fillStagingFromInstances(
            List<VicGpuParticleInstance> instances, Camera camera, float partialTick) {
        int count = instances.size();
        ensureCapacity(count);

        VicGpuTickExecutor.parallelForIndices(
                count,
                index -> {
                    VicGpuParticleInstance inst = instances.get(index);
                    double cx = inst.renderX(partialTick) - VicGpuGlCompat.camX(camera);
                    double cy = inst.renderY(partialTick) - VicGpuGlCompat.camY(camera);
                    double cz = inst.renderZ(partialTick) - VicGpuGlCompat.camZ(camera);
                    int base = index * FLOATS_PER_INSTANCE;
                    floatScratch[base] = (float) cx;
                    floatScratch[base + 1] = (float) cy;
                    floatScratch[base + 2] = (float) cz;
                    floatScratch[base + 3] = inst.quadSize;
                    floatScratch[base + 4] = inst.r;
                    floatScratch[base + 5] = inst.g;
                    floatScratch[base + 6] = inst.b;
                    floatScratch[base + 7] = inst.a;

                    int light =
                            VicGpuShaderPackCompat.isShaderPackInUse()
                                            && VicGpuComputeConfig.enableIrisInstanced()
                                    ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT
                                    : inst.packedLight;
                    int lightBase = index * 2;
                    lightScratch[lightBase] = light & 0xFFFF;
                    lightScratch[lightBase + 1] = (light >>> 16) & 0xFFFF;
                });

        writeStagingBytes(count);
        return count;
    }

    void uploadFromWorkerPack(
            float[] worldInstances,
            int[] packedLights,
            int count,
            Camera camera,
            float partialTick) {
        int filled = fillStagingFromWorkerPack(worldInstances, packedLights, count, camera, partialTick);
        uploadStaging(filled);
    }

    int fillStagingFromWorkerPack(
            float[] worldInstances,
            int[] packedLights,
            int count,
            Camera camera,
            float partialTick) {
        if (count <= 0) {
            return 0;
        }
        ensureCapacity(count);

        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);

        VicGpuTickExecutor.parallelForIndices(
                count,
                index -> {
                    int base = index * FLOATS_PER_INSTANCE;
                    int worldBase = index * 8;
                    floatScratch[base] = (float) (worldInstances[worldBase] - camX);
                    floatScratch[base + 1] = (float) (worldInstances[worldBase + 1] - camY);
                    floatScratch[base + 2] = (float) (worldInstances[worldBase + 2] - camZ);
                    floatScratch[base + 3] = worldInstances[worldBase + 3];
                    floatScratch[base + 4] = worldInstances[worldBase + 4];
                    floatScratch[base + 5] = worldInstances[worldBase + 5];
                    floatScratch[base + 6] = worldInstances[worldBase + 6];
                    floatScratch[base + 7] = worldInstances[worldBase + 7];

                    int light =
                            VicGpuShaderPackCompat.isShaderPackInUse()
                                            && VicGpuComputeConfig.enableIrisInstanced()
                                    ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT
                                    : packedLights[index];
                    int lightBase = index * 2;
                    lightScratch[lightBase] = light & 0xFFFF;
                    lightScratch[lightBase + 1] = (light >>> 16) & 0xFFFF;
                });

        writeStagingBytes(count);
        return count;
    }

    ByteBuffer stagingBufferSnapshot(int count) {
        int bytes = count * INSTANCE_STRIDE;
        ByteBuffer snapshot = VicGpuDirectBufferPool.acquire(bytes);
        snapshot.order(ByteOrder.nativeOrder());
        buffer.limit(bytes);
        buffer.position(0);
        snapshot.put(buffer);
        snapshot.flip();
        buffer.position(0);
        return snapshot;
    }

    void uploadStaging(int count) {
        if (count <= 0) {
            return;
        }
        int bytes = count * INSTANCE_STRIDE;
        buffer.limit(bytes);
        buffer.position(0);

        ensureGpuBuffer();
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);
        instanceVbo =
                VicGpuBufferStorage.uploadArrayBuffer(instanceVbo, buffer, buffer.capacity());
    }

    /**
     * GPU cull + indirect draw 跳过 {@link #uploadStaging(int)} 时，仍须保证实例 VBO 能容纳 compact
     * 结果；否则 {@code glCopyBufferSubData} 会触发 GL_INVALID_VALUE 并可能导致驱动崩溃。
     */
    void ensureGpuCapacityForInstances(int instanceCount) {
        if (instanceCount <= 0) {
            return;
        }
        ensureCapacity(instanceCount);
        int bytes = instanceCount * INSTANCE_STRIDE;
        ensureGpuBuffer();
        // GPU compact 路径由 copyDestToInstanceVbo 写入；此处仅预分配容量，避免 triple-buffer 上传空数据残留脏实例。
        VicGpuBufferStorage.releaseArrayBuffer(instanceVbo);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);
        GL33.glBufferData(GL33.GL_ARRAY_BUFFER, bytes, GL33.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, 0);
    }

    private void writeStagingBytes(int count) {
        buffer.clear();
        for (int i = 0; i < count; i++) {
            int fb = i * FLOATS_PER_INSTANCE;
            int lb = i * 2;
            buffer.putFloat(floatScratch[fb]);
            buffer.putFloat(floatScratch[fb + 1]);
            buffer.putFloat(floatScratch[fb + 2]);
            buffer.putFloat(floatScratch[fb + 3]);
            buffer.putFloat(floatScratch[fb + 4]);
            buffer.putFloat(floatScratch[fb + 5]);
            buffer.putFloat(floatScratch[fb + 6]);
            buffer.putFloat(floatScratch[fb + 7]);
            buffer.putInt(lightScratch[lb]);
            buffer.putInt(lightScratch[lb + 1]);
        }
        buffer.flip();
    }

    boolean hasPeakCapacity() {
        return capacityInstances > INITIAL_CAPACITY;
    }

    long estimatedVramBytes() {
        long staging = (long) capacityInstances * INSTANCE_STRIDE;
        long vbo = instanceVbo >= 0 ? staging : 0L;
        return staging + vbo;
    }

    void shrinkToFit(int requiredInstances) {
        int headroom = Math.max(512, requiredInstances >> 2);
        int target = Math.max(INITIAL_CAPACITY, requiredInstances + headroom);
        if (capacityInstances <= target) {
            return;
        }
        releaseGpuBuffer();
        buffer = VicGpuDirectBufferPool.grow(buffer, target * INSTANCE_STRIDE);
        buffer.order(ByteOrder.nativeOrder());
        capacityInstances = target;
        floatScratch = null;
        lightScratch = null;
    }

    void shrinkToInitial() {
        if (capacityInstances <= INITIAL_CAPACITY) {
            return;
        }
        releaseGpuBuffer();
        buffer = VicGpuDirectBufferPool.grow(buffer, INITIAL_CAPACITY * INSTANCE_STRIDE);
        buffer.order(ByteOrder.nativeOrder());
        capacityInstances = INITIAL_CAPACITY;
        floatScratch = null;
        lightScratch = null;
    }

    void destroy() {
        releaseGpuBuffer();
        if (buffer != null) {
            VicGpuDirectBufferPool.release(buffer);
            buffer = null;
        }
    }

    private void releaseGpuBuffer() {
        if (instanceVbo >= 0) {
            VicGpuBufferStorage.releaseArrayBuffer(instanceVbo);
            GL33.glDeleteBuffers(instanceVbo);
            instanceVbo = -1;
        }
    }

    private void ensureCapacity(int count) {
        if (count > capacityInstances) {
            int newCapacity = Math.max(count, capacityInstances * 2);
            long projected =
                    VicGpuMemoryManager.estimateTotalVramBytes()
                            - estimatedVramBytes()
                            + (long) newCapacity * INSTANCE_STRIDE * 2L;
            VicGpuMemoryManager.beforeBufferGrowth(projected);
            buffer = VicGpuDirectBufferPool.grow(buffer, newCapacity * INSTANCE_STRIDE);
            buffer.order(ByteOrder.nativeOrder());
            capacityInstances = newCapacity;
        }
        if (floatScratch == null || floatScratch.length < count * FLOATS_PER_INSTANCE) {
            floatScratch = new float[Math.max(count * FLOATS_PER_INSTANCE, INITIAL_CAPACITY * FLOATS_PER_INSTANCE)];
        }
        if (lightScratch == null || lightScratch.length < count * 2) {
            lightScratch = new int[Math.max(count * 2, INITIAL_CAPACITY * 2)];
        }
    }
}
