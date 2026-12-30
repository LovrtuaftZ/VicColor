// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL44;
import org.lwjgl.system.MemoryUtil;

/**
 * P2：PMB 三重缓冲 + {@code glFenceSync}，CPU 写入与 GPU 读取错开 VBO 槽位，降低 upload stall。
 * 仅在 {@link VicGpuBufferStorage#isPersistentUsable()} 为 true 时使用。
 */
final class VicGpuTripleBuffer {

    private static final int SLOT_COUNT = 3;
    private static final int STORAGE_FLAGS =
            GL44.GL_MAP_WRITE_BIT | GL44.GL_MAP_PERSISTENT_BIT | GL44.GL_MAP_COHERENT_BIT;
    private static final int MAP_FLAGS = STORAGE_FLAGS;

    private static int fenceWaitCount;
    private static int fenceImmediateCount;
    private static int fenceTimeoutCount;

    static int fenceWaitCount() {
        return fenceWaitCount;
    }

    static int fenceImmediateCount() {
        return fenceImmediateCount;
    }

    static int fenceTimeoutCount() {
        return fenceTimeoutCount;
    }

    private final int[] vbos = new int[SLOT_COUNT];
    private final ByteBuffer[] mapped = new ByteBuffer[SLOT_COUNT];
    private final int[] capacities = new int[SLOT_COUNT];
    private final long[] fences = new long[SLOT_COUNT];
    private int writeSlot = -1;

    /** @return 本帧写入并用于 draw 的 VBO id */
    int upload(ByteBuffer source, int byteCount) {
        writeSlot = (writeSlot + 1) % SLOT_COUNT;
        waitForSlot(writeSlot);
        ensureMapped(writeSlot, byteCount);
        ByteBuffer target = mapped[writeSlot];
        target.position(0);
        target.limit(byteCount);
        MemoryUtil.memCopy(source, target);
        target.position(0);
        target.limit(byteCount);
        signalSlot(writeSlot);
        return vbos[writeSlot];
    }

    void destroy() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            waitForSlot(slot);
            if (mapped[slot] != null) {
                GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbos[slot]);
                GL33.glUnmapBuffer(GL33.GL_ARRAY_BUFFER);
                mapped[slot] = null;
                capacities[slot] = 0;
            }
            if (vbos[slot] != 0) {
                GL33.glDeleteBuffers(vbos[slot]);
                vbos[slot] = 0;
            }
        }
        writeSlot = -1;
    }

    private void waitForSlot(int slot) {
        long fence = fences[slot];
        if (fence == 0L) {
            return;
        }
        int status = GL32.glClientWaitSync(fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 0L);
        if (status == GL32.GL_ALREADY_SIGNALED || status == GL32.GL_CONDITION_SATISFIED) {
            fenceImmediateCount++;
        } else if (status == GL32.GL_TIMEOUT_EXPIRED || status == GL32.GL_WAIT_FAILED) {
            fenceTimeoutCount++;
            GL32.glClientWaitSync(fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 1_000_000_000L);
        } else {
            fenceWaitCount++;
        }
        GL32.glDeleteSync(fence);
        fences[slot] = 0L;
    }

    private void signalSlot(int slot) {
        fences[slot] = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    }

    private void ensureMapped(int slot, int byteCount) {
        if (mapped[slot] != null && byteCount <= capacities[slot]) {
            return;
        }
        if (mapped[slot] != null) {
            GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbos[slot]);
            GL33.glUnmapBuffer(GL33.GL_ARRAY_BUFFER);
            mapped[slot] = null;
        }
        if (vbos[slot] == 0) {
            vbos[slot] = GL33.glGenBuffers();
        }
        int newCapacity = Math.max(byteCount, Math.max(capacities[slot] * 2, 4096));
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbos[slot]);
        GL44.glBufferStorage(GL33.GL_ARRAY_BUFFER, newCapacity, STORAGE_FLAGS);
        mapped[slot] = GL33.glMapBufferRange(GL33.GL_ARRAY_BUFFER, 0, newCapacity, MAP_FLAGS);
        if (mapped[slot] == null) {
            throw new IllegalStateException("glMapBufferRange failed for triple-buffer slot " + slot);
        }
        capacities[slot] = newCapacity;
    }
}
