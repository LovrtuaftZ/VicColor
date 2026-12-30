// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import org.lwjgl.system.MemoryUtil;

/** P4-7 / P6-2：DirectBuffer 与 scratch 数组复用池，减少热路径 {@code memAlloc}/{@code memFree} 抖动。 */
public final class VicGpuDirectBufferPool {

    private static final ArrayDeque<ByteBuffer> POOL = new ArrayDeque<>();
    private static final ArrayDeque<float[]> FLOAT_POOL = new ArrayDeque<>();
    private static final ArrayDeque<int[]> INT_POOL = new ArrayDeque<>();
    private static final int MAX_POOLED_BUFFERS = 16;
    private static final int MAX_POOLED_ARRAYS = 12;

    private static int poolHits;
    private static int poolMisses;
    private static int floatPoolHits;
    private static int floatPoolMisses;
    private static int intPoolHits;
    private static int intPoolMisses;

    private VicGpuDirectBufferPool() {}

    public static int poolHits() {
        return poolHits;
    }

    public static int poolMisses() {
        return poolMisses;
    }

    public static int pooledCount() {
        return POOL.size();
    }

    public static int floatPoolHits() {
        return floatPoolHits;
    }

    public static int floatPoolMisses() {
        return floatPoolMisses;
    }

    public static int intPoolHits() {
        return intPoolHits;
    }

    public static int intPoolMisses() {
        return intPoolMisses;
    }

    public static ByteBuffer acquire(int bytes) {
        ByteBuffer pooled = POOL.poll();
        if (pooled != null && pooled.capacity() >= bytes) {
            poolHits++;
            pooled.clear();
            pooled.limit(bytes);
            return pooled;
        }
        if (pooled != null) {
            MemoryUtil.memFree(pooled);
        }
        poolMisses++;
        ByteBuffer buffer = MemoryUtil.memAlloc(bytes);
        buffer.limit(bytes);
        return buffer;
    }

    /** 扩容：释放旧缓冲到池（或 free），再 acquire 新容量。 */
    public static ByteBuffer grow(ByteBuffer current, int bytes) {
        if (current != null) {
            if (current.capacity() >= bytes) {
                current.clear();
                current.limit(bytes);
                return current;
            }
            release(current);
        }
        ByteBuffer next = acquire(bytes);
        next.order(ByteOrder.nativeOrder());
        return next;
    }

    public static void release(ByteBuffer buffer) {
        if (buffer == null) {
            return;
        }
        if (POOL.size() >= MAX_POOLED_BUFFERS) {
            MemoryUtil.memFree(buffer);
            return;
        }
        buffer.clear();
        POOL.addLast(buffer);
    }

    public static float[] acquireFloats(int count) {
        float[] pooled = FLOAT_POOL.poll();
        if (pooled != null && pooled.length >= count) {
            floatPoolHits++;
            return pooled;
        }
        floatPoolMisses++;
        return new float[Math.max(count, count + (count >> 2))];
    }

    public static void releaseFloats(float[] array) {
        if (array == null) {
            return;
        }
        if (FLOAT_POOL.size() >= MAX_POOLED_ARRAYS) {
            return;
        }
        FLOAT_POOL.addLast(array);
    }

    public static int[] acquireInts(int count) {
        int[] pooled = INT_POOL.poll();
        if (pooled != null && pooled.length >= count) {
            intPoolHits++;
            return pooled;
        }
        intPoolMisses++;
        return new int[Math.max(count, count + (count >> 2))];
    }

    public static void releaseInts(int[] array) {
        if (array == null) {
            return;
        }
        if (INT_POOL.size() >= MAX_POOLED_ARRAYS) {
            return;
        }
        INT_POOL.addLast(array);
    }

    public static void clear() {
        ByteBuffer buffer;
        while ((buffer = POOL.poll()) != null) {
            MemoryUtil.memFree(buffer);
        }
        FLOAT_POOL.clear();
        INT_POOL.clear();
        poolHits = 0;
        poolMisses = 0;
        floatPoolHits = 0;
        floatPoolMisses = 0;
        intPoolHits = 0;
        intPoolMisses = 0;
    }
}
