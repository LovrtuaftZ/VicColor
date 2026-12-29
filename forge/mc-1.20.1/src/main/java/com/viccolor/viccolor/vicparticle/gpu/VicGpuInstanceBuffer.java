package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

/** CPU 并行填充实例数据并上传至 GPU 实例 VBO。 */
@OnlyIn(Dist.CLIENT)
final class VicGpuInstanceBuffer {

    /** 字节步长：center(12) + scale(4) + color(16) + light(8) = 40 */
    static final int INSTANCE_STRIDE = 40;
    private static final int FLOATS_PER_INSTANCE = 8;
    private static final int INITIAL_CAPACITY = 4096;

    private ByteBuffer buffer = MemoryUtil.memAlloc(INITIAL_CAPACITY * INSTANCE_STRIDE);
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
        int count = instances.size();
        ensureCapacity(count);

        VicGpuTickExecutor.parallelForIndices(
                count,
                index -> {
                    VicGpuParticleInstance inst = instances.get(index);
                    double cx =
                            Mth.lerp(partialTick, inst.xo, inst.x) - camera.getPosition().x;
                    double cy =
                            Mth.lerp(partialTick, inst.yo, inst.y) - camera.getPosition().y;
                    double cz =
                            Mth.lerp(partialTick, inst.zo, inst.z) - camera.getPosition().z;
                    int base = index * FLOATS_PER_INSTANCE;
                    floatScratch[base] = (float) cx;
                    floatScratch[base + 1] = (float) cy;
                    floatScratch[base + 2] = (float) cz;
                    floatScratch[base + 3] = inst.quadSize;
                    floatScratch[base + 4] = inst.r;
                    floatScratch[base + 5] = inst.g;
                    floatScratch[base + 6] = inst.b;
                    floatScratch[base + 7] = inst.a;

                    int light = inst.packedLight;
                    int lightBase = index * 2;
                    lightScratch[lightBase] = light & 0xFFFF;
                    lightScratch[lightBase + 1] = (light >>> 16) & 0xFFFF;
                });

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

        ensureGpuBuffer();
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);
        GlStateManager._glBufferData(GL33.GL_ARRAY_BUFFER, buffer, GL33.GL_DYNAMIC_DRAW);
    }

    void destroy() {
        if (instanceVbo >= 0) {
            GL33.glDeleteBuffers(instanceVbo);
            instanceVbo = -1;
        }
        if (buffer != null) {
            MemoryUtil.memFree(buffer);
            buffer = null;
        }
    }

    private void ensureCapacity(int count) {
        if (count > capacityInstances) {
            int newCapacity = Math.max(count, capacityInstances * 2);
            MemoryUtil.memFree(buffer);
            buffer = MemoryUtil.memAlloc(newCapacity * INSTANCE_STRIDE);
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
