// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import org.lwjgl.system.MemoryUtil;

import static org.lwjgl.opengl.GL32C.*;

/** Packed view-space vertices. Sort only the transparent index stream, never the geometry. */
final class FxGpuBatch implements FxMesh.Sink {
    private static final int STRIDE = 24;
    private final boolean ordered;
    private long[] depth = new long[0];
    private ByteBuffer vertices;
    private IntBuffer elements;
    private int vao, vbo, ebo, quads;
    private float zSum;
    private boolean dirty;

    FxGpuBatch(boolean ordered) { this.ordered = ordered; }

    void begin() {
        quads = 0;
        zSum = 0;
        dirty = true;
        if (vertices != null) vertices.clear();
    }

    int count() { return quads; }

    @Override public void vertex(float x, float y, float z, float u, float v, int color) {
        if (vertices == null) vertices = MemoryUtil.memAlloc(STRIDE*4*256);
        if (vertices.remaining() < STRIDE) vertices = MemoryUtil.memRealloc(vertices, vertices.capacity()*2);
        vertices.putFloat(x).putFloat(y).putFloat(z).putFloat(u).putFloat(v)
                .put((byte)(color>>16)).put((byte)(color>>8)).put((byte)color).put((byte)(color>>>24));
        zSum += z;
        if (vertices.position() != (quads+1)*4*STRIDE) return;
        if (ordered) {
            if (quads >= depth.length) depth = Arrays.copyOf(depth, Math.max(256, 2*depth.length));
            int bits = Float.floatToIntBits(zSum);
            int key = bits ^ ((bits >> 31) & 0x7fffffff);
            depth[quads] = ((long)key << 32) | quads;
        }
        quads++;
        zSum = 0;
    }

    void draw(int program, int texture, boolean add) {
        if (quads == 0) return;
        if (vao == 0) init(program);
        glBindVertexArray(vao);
        if (dirty) {
            if (ordered) Arrays.sort(depth, 0, quads);
            if (elements == null || elements.capacity() < quads*6) {
                if (elements != null) MemoryUtil.memFree(elements);
                elements = MemoryUtil.memAllocInt(vertices.capacity() / (STRIDE*4) * 6);
            }
            elements.clear();
            for (int i = 0; i < quads; i++) {
                int k = (ordered ? (int)depth[i] : i)*4;
                elements.put(k).put(k+1).put(k+2).put(k+2).put(k+3).put(k);
            }
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferData(GL_ARRAY_BUFFER, vertices.flip(), GL_STREAM_DRAW);
            glBufferData(GL_ELEMENT_ARRAY_BUFFER, elements.flip(), GL_STREAM_DRAW);
            dirty = false;
        }
        glBindTexture(GL_TEXTURE_2D, texture);
        glBlendFuncSeparate(GL_SRC_ALPHA, add ? GL_ONE : GL_ONE_MINUS_SRC_ALPHA, GL_ZERO, GL_ONE);
        glDrawElements(GL_TRIANGLES, quads * 6, GL_UNSIGNED_INT, 0L);
    }

    private void init(int program) {
        vao = glGenVertexArrays();
        vbo = glGenBuffers();
        ebo = glGenBuffers();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
        attribute(program, "Position", 3, GL_FLOAT, false, 0);
        attribute(program, "UV0", 2, GL_FLOAT, false, 12);
        attribute(program, "Color", 4, GL_UNSIGNED_BYTE, true, 20);
    }

    private static void attribute(int program, String name, int size, int type, boolean normalized, int offset) {
        int location = glGetAttribLocation(program, name);
        glEnableVertexAttribArray(location);
        glVertexAttribPointer(location, size, type, normalized, STRIDE, offset);
    }

    void clear() {
        if (vao != 0) glDeleteVertexArrays(vao);
        if (vbo != 0) glDeleteBuffers(vbo);
        if (ebo != 0) glDeleteBuffers(ebo);
        if (vertices != null) MemoryUtil.memFree(vertices);
        if (elements != null) MemoryUtil.memFree(elements);
        vao = vbo = ebo = quads = 0;
        vertices = null;
        elements = null;
        depth = new long[0];
    }
}
