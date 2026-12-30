// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL44;
import org.lwjgl.system.MemoryUtil;

/** Persistent mapped buffer 探测与上传（P0-4）；不支持或 Iris 光影下回退 glBufferData。 */
public final class VicGpuBufferStorage {

    private static final int STORAGE_FLAGS =
            GL44.GL_MAP_WRITE_BIT | GL44.GL_MAP_PERSISTENT_BIT | GL44.GL_MAP_COHERENT_BIT;
    private static final int MAP_FLAGS = STORAGE_FLAGS;

    private static Boolean persistentSupported;
    private static final Int2ObjectMap<PersistentBinding> BINDINGS = new Int2ObjectOpenHashMap<>();
    private static final IntOpenHashSet IMMUTABLE_VBOS = new IntOpenHashSet();

    private VicGpuBufferStorage() {}

    public static boolean isPersistentSupported() {
        if (persistentSupported == null) {
            persistentSupported =
                    GL.getCapabilities().OpenGL44 && GL.getCapabilities().GL_ARB_buffer_storage;
        }
        return persistentSupported;
    }

    /** Iris 光影会劫持 GL 状态，PMB 每帧 map 会刷屏 GL_INVALID_VALUE；P6-6 opt-in 可试验。 */
    public static boolean isPersistentUsable() {
        if (!isPersistentSupported()) {
            return false;
        }
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return true;
        }
        return VicGpuComputeConfig.enableIrisPmbExperimental();
    }

    /**
     * 上传 ARRAY_BUFFER 数据。
     *
     * @return 实际使用的 VBO id（光影切换后 immutable VBO 会被删除并重建）
     */
    static int uploadArrayBuffer(int vbo, ByteBuffer source, int byteCount) {
        if (byteCount <= 0) {
            return vbo;
        }
        if (!isPersistentUsable()) {
            vbo = recreateIfImmutable(vbo);
            GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL33.GL_ARRAY_BUFFER, source, GL33.GL_DYNAMIC_DRAW);
            return vbo;
        }
        PersistentBinding binding = BINDINGS.computeIfAbsent(vbo, PersistentBinding::new);
        try {
            vbo = binding.upload(source, byteCount);
            IMMUTABLE_VBOS.add(vbo);
        } catch (RuntimeException ex) {
            binding.destroy();
            BINDINGS.remove(vbo);
            IMMUTABLE_VBOS.remove(vbo);
            vbo = GL33.glGenBuffers();
            GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL33.GL_ARRAY_BUFFER, source, GL33.GL_DYNAMIC_DRAW);
        }
        return vbo;
    }

    static void releaseArrayBuffer(int vbo) {
        PersistentBinding binding = BINDINGS.remove(vbo);
        if (binding != null) {
            binding.destroy();
        }
        IMMUTABLE_VBOS.remove(vbo);
    }

    static void invalidatePersistentBindings() {
        for (PersistentBinding binding : BINDINGS.values()) {
            binding.destroy();
        }
        for (int vbo : IMMUTABLE_VBOS.toIntArray()) {
            GL33.glDeleteBuffers(vbo);
        }
        BINDINGS.clear();
        IMMUTABLE_VBOS.clear();
    }

    /** glCopyBufferSubData 目标须为可写 VBO；immutable/PMB 须先重建。 */
    static int prepareArrayBufferForCopy(int vbo, int byteCount) {
        if (byteCount <= 0) {
            return vbo;
        }
        vbo = recreateIfImmutable(vbo);
        if (vbo < 0) {
            vbo = GL33.glGenBuffers();
        }
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL33.GL_ARRAY_BUFFER, byteCount, GL15.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, 0);
        return vbo;
    }

    private static int recreateIfImmutable(int vbo) {
        if (vbo < 0) {
            return GL33.glGenBuffers();
        }
        if (!BINDINGS.containsKey(vbo) && !IMMUTABLE_VBOS.contains(vbo)) {
            return vbo;
        }
        releaseArrayBuffer(vbo);
        GL33.glDeleteBuffers(vbo);
        return GL33.glGenBuffers();
    }

    private static final class PersistentBinding {
        private final int vbo;
        private VicGpuTripleBuffer triple;
        private ByteBuffer mapped;
        private int capacityBytes;

        private PersistentBinding(int vbo) {
            this.vbo = vbo;
        }

        int upload(ByteBuffer source, int byteCount) {
            if (VicGpuComputeConfig.enableTripleBuffer()) {
                if (triple == null) {
                    triple = new VicGpuTripleBuffer();
                }
                return triple.upload(source, byteCount);
            }
            uploadSingle(source, byteCount);
            return vbo;
        }

        private void uploadSingle(ByteBuffer source, int byteCount) {
            ensureMapped(byteCount);
            mapped.position(0);
            mapped.limit(byteCount);
            MemoryUtil.memCopy(source, mapped);
            mapped.position(0);
            mapped.limit(byteCount);
        }

        void destroy() {
            if (triple != null) {
                triple.destroy();
                triple = null;
            }
            if (mapped != null) {
                GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbo);
                GL33.glUnmapBuffer(GL33.GL_ARRAY_BUFFER);
                mapped = null;
                capacityBytes = 0;
            }
        }

        private void ensureMapped(int byteCount) {
            if (mapped != null && byteCount <= capacityBytes) {
                return;
            }
            destroy();
            int newCapacity = Math.max(byteCount, Math.max(capacityBytes * 2, 4096));
            GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vbo);
            GL44.glBufferStorage(GL33.GL_ARRAY_BUFFER, newCapacity, STORAGE_FLAGS);
            mapped = GL33.glMapBufferRange(GL33.GL_ARRAY_BUFFER, 0, newCapacity, MAP_FLAGS);
            if (mapped == null) {
                destroy();
                throw new IllegalStateException("glMapBufferRange failed for persistent VBO");
            }
            capacityBytes = newCapacity;
        }
    }
}
