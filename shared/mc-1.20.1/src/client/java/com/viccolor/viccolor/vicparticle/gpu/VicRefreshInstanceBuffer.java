// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.LightTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;

/** Refresh 点云 → GPU 实例 VBO（layout 与 {@link VicGpuInstanceBuffer} 一致）。 */
public final class VicRefreshInstanceBuffer {

    /** packed: x,y,z,r,g,b,a,sizeScale（8 floats） */
    public static final int FLOATS_PER_PACKED_POINT = 8;

    private ByteBuffer buffer = MemoryUtil.memAlloc(VicGpuInstanceBuffer.INSTANCE_STRIDE * 4096);
    private int instanceVbo = -1;
    private int capacityInstances = 4096;
    /** VBO 已 glBufferData 的字节容量（copyFromSsbo 依赖此项）。 */
    private int gpuCapacityBytes;
    private long lastUploadNs;

    VicRefreshInstanceBuffer() {
        buffer.order(ByteOrder.nativeOrder());
    }

    int vboId() {
        ensureGpuBuffer();
        return instanceVbo;
    }

    long lastUploadNanos() {
        return lastUploadNs;
    }

    void uploadFromPacked(float[] packed, int pointCount, float baseQuadSize) {
        if (pointCount <= 0) {
            return;
        }
        long uploadStart = System.nanoTime();
        ensureCapacity(pointCount);

        buffer.clear();
        int fullBright = LightTexture.FULL_BRIGHT;
        int blockLight = fullBright & 0xFFFF;
        int skyLight = (fullBright >>> 16) & 0xFFFF;

        for (int index = 0; index < pointCount; index++) {
            int packedBase = index * FLOATS_PER_PACKED_POINT;
            buffer.putFloat(packed[packedBase]);
            buffer.putFloat(packed[packedBase + 1]);
            buffer.putFloat(packed[packedBase + 2]);
            buffer.putFloat(baseQuadSize * packed[packedBase + 7]);
            buffer.putFloat(packed[packedBase + 3]);
            buffer.putFloat(packed[packedBase + 4]);
            buffer.putFloat(packed[packedBase + 5]);
            buffer.putFloat(packed[packedBase + 6]);
            buffer.putInt(blockLight);
            buffer.putInt(skyLight);
        }
        buffer.flip();

        ensureGpuBuffer();
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);
        instanceVbo =
                VicGpuBufferStorage.uploadArrayBuffer(instanceVbo, buffer, buffer.capacity());
        gpuCapacityBytes = buffer.capacity();
        lastUploadNs = System.nanoTime() - uploadStart;
    }

    /** P5：从 Refresh compute 输出 SSBO 拷贝到 instance VBO（须先保证 VBO 容量）。 */
    boolean copyFromSsbo(int ssboId, int pointCount) {
        if (pointCount <= 0 || ssboId < 0) {
            return false;
        }
        long uploadStart = System.nanoTime();
        ensureCapacity(pointCount);
        ensureGpuBuffer();
        int bytes = pointCount * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        if (!ensureGpuCapacity(bytes)) {
            return false;
        }
        GlStateManager._glBindBuffer(GL43.GL_COPY_READ_BUFFER, ssboId);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);
        GL43.glCopyBufferSubData(GL43.GL_COPY_READ_BUFFER, GL33.GL_ARRAY_BUFFER, 0, 0, bytes);
        GlStateManager._glBindBuffer(GL43.GL_COPY_READ_BUFFER, 0);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, 0);
        if (GL11.glGetError() != GL11.GL_NO_ERROR) {
            gpuCapacityBytes = 0;
            return false;
        }
        lastUploadNs = System.nanoTime() - uploadStart;
        return true;
    }

    void uploadFromPackedWorld(
            float[] packedWorld, int pointCount, double camX, double camY, double camZ, float baseQuadSize) {
        if (pointCount <= 0) {
            return;
        }
        long uploadStart = System.nanoTime();
        ensureCapacity(pointCount);

        buffer.clear();
        int fullBright = LightTexture.FULL_BRIGHT;
        int blockLight = fullBright & 0xFFFF;
        int skyLight = (fullBright >>> 16) & 0xFFFF;

        for (int index = 0; index < pointCount; index++) {
            int packedBase = index * FLOATS_PER_PACKED_POINT;
            buffer.putFloat(packedWorld[packedBase] - (float) camX);
            buffer.putFloat(packedWorld[packedBase + 1] - (float) camY);
            buffer.putFloat(packedWorld[packedBase + 2] - (float) camZ);
            buffer.putFloat(baseQuadSize * packedWorld[packedBase + 7]);
            buffer.putFloat(packedWorld[packedBase + 3]);
            buffer.putFloat(packedWorld[packedBase + 4]);
            buffer.putFloat(packedWorld[packedBase + 5]);
            buffer.putFloat(packedWorld[packedBase + 6]);
            buffer.putInt(blockLight);
            buffer.putInt(skyLight);
        }
        buffer.flip();

        ensureGpuBuffer();
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);
        instanceVbo =
                VicGpuBufferStorage.uploadArrayBuffer(instanceVbo, buffer, buffer.capacity());
        gpuCapacityBytes = buffer.capacity();
        lastUploadNs = System.nanoTime() - uploadStart;
    }

    void resetGpuBuffer() {
        releaseGpuBuffer();
    }

    boolean hasPeakCapacity() {
        return capacityInstances > 4096;
    }

    long estimatedVramBytes() {
        long staging = (long) capacityInstances * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        long vbo = Math.max(staging, gpuCapacityBytes);
        return staging + vbo;
    }

    void shrinkToFit(int requiredInstances) {
        int headroom = Math.max(256, requiredInstances >> 2);
        int target = Math.max(4096, requiredInstances + headroom);
        if (capacityInstances <= target && gpuCapacityBytes <= (long) target * VicGpuInstanceBuffer.INSTANCE_STRIDE) {
            return;
        }
        releaseGpuBuffer();
        MemoryUtil.memFree(buffer);
        buffer = MemoryUtil.memAlloc(target * VicGpuInstanceBuffer.INSTANCE_STRIDE);
        buffer.order(ByteOrder.nativeOrder());
        capacityInstances = target;
        gpuCapacityBytes = 0;
    }

    void shrinkToInitial() {
        if (capacityInstances <= 4096) {
            return;
        }
        releaseGpuBuffer();
        MemoryUtil.memFree(buffer);
        buffer = MemoryUtil.memAlloc(VicGpuInstanceBuffer.INSTANCE_STRIDE * 4096);
        buffer.order(ByteOrder.nativeOrder());
        capacityInstances = 4096;
    }

    private void releaseGpuBuffer() {
        if (instanceVbo >= 0) {
            VicGpuBufferStorage.releaseArrayBuffer(instanceVbo);
            GL33.glDeleteBuffers(instanceVbo);
            instanceVbo = -1;
        }
        gpuCapacityBytes = 0;
    }

    /** 为 glCopyBufferSubData 预分配 VBO 存储（uploadArrayBuffer 路径会自动做，copy 路径须显式调用）。 */
    private boolean ensureGpuCapacity(int byteCount) {
        if (byteCount <= 0) {
            return false;
        }
        if (gpuCapacityBytes >= byteCount) {
            return true;
        }
        int newBytes =
                Math.max(
                        byteCount,
                        Math.max(gpuCapacityBytes + (gpuCapacityBytes >> 1), capacityInstances * VicGpuInstanceBuffer.INSTANCE_STRIDE));
        instanceVbo = VicGpuBufferStorage.prepareArrayBufferForCopy(instanceVbo, newBytes);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, 0);
        if (GL11.glGetError() != GL11.GL_NO_ERROR) {
            gpuCapacityBytes = 0;
            return false;
        }
        gpuCapacityBytes = newBytes;
        return true;
    }

    void destroy() {
        releaseGpuBuffer();
        if (buffer != null) {
            MemoryUtil.memFree(buffer);
            buffer = null;
        }
    }

    private void ensureGpuBuffer() {
        if (instanceVbo >= 0) {
            return;
        }
        instanceVbo = GL33.glGenBuffers();
    }

    private void ensureCapacity(int count) {
        if (count <= capacityInstances) {
            return;
        }
        int newCapacity = Math.max(count, capacityInstances * 2);
        long projected =
                VicGpuMemoryManager.estimateTotalVramBytes()
                        - estimatedVramBytes()
                        + (long) newCapacity * VicGpuInstanceBuffer.INSTANCE_STRIDE * 2L;
        VicGpuMemoryManager.beforeBufferGrowth(projected);
        MemoryUtil.memFree(buffer);
        buffer = MemoryUtil.memAlloc(newCapacity * VicGpuInstanceBuffer.INSTANCE_STRIDE);
        buffer.order(ByteOrder.nativeOrder());
        capacityInstances = newCapacity;
    }
}
