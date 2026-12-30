// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

/** 静态 billboard 四边形 VAO/VBO/EBO，配合实例 VBO 做 instanced draw。 */
final class VicGpuInstancedMesh {

    private static final float[] LOCAL_CORNERS = {
        -1f, -1f, 0f,
        -1f, 1f, 0f,
        1f, 1f, 0f,
        1f, -1f, 0f
    };

    private static final int[] INDICES = {0, 1, 2, 0, 2, 3};
    private static final int FLOATS_PER_VERTEX = 5;
    private static final int BYTES_PER_VERTEX = FLOATS_PER_VERTEX * 4;

    private int vao = -1;
    private int vertexVbo = -1;
    private int indexEbo = -1;
    private int linkedInstanceVbo = -1;
    private float[] vertexData = new float[LOCAL_CORNERS.length / 3 * FLOATS_PER_VERTEX];
    private FloatBuffer vertexUploadBuffer;
    private IntBuffer indexUploadBuffer;

    void init() {
        if (vao >= 0) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            int base = i * FLOATS_PER_VERTEX;
            vertexData[base] = LOCAL_CORNERS[i * 3];
            vertexData[base + 1] = LOCAL_CORNERS[i * 3 + 1];
            vertexData[base + 2] = LOCAL_CORNERS[i * 3 + 2];
        }

        vao = GL33.glGenVertexArrays();
        vertexVbo = GL33.glGenBuffers();
        indexEbo = GL33.glGenBuffers();

        GlStateManager._glBindVertexArray(vao);

        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vertexVbo);
        vertexUploadBuffer = MemoryUtil.memAllocFloat(vertexData.length);
        vertexUploadBuffer.put(vertexData);
        vertexUploadBuffer.flip();
        GL33.glBufferData(GL33.GL_ARRAY_BUFFER, vertexUploadBuffer, GL33.GL_STATIC_DRAW);

        GlStateManager._glBindBuffer(GL33.GL_ELEMENT_ARRAY_BUFFER, indexEbo);
        indexUploadBuffer = MemoryUtil.memAllocInt(INDICES.length);
        indexUploadBuffer.put(INDICES);
        indexUploadBuffer.flip();
        GL33.glBufferData(GL33.GL_ELEMENT_ARRAY_BUFFER, indexUploadBuffer, GL33.GL_STATIC_DRAW);

        GL33.glEnableVertexAttribArray(0);
        GL33.glVertexAttribPointer(0, 3, GL33.GL_FLOAT, false, BYTES_PER_VERTEX, 0L);

        GL33.glEnableVertexAttribArray(1);
        GL33.glVertexAttribPointer(1, 2, GL33.GL_FLOAT, false, BYTES_PER_VERTEX, 12L);

        GlStateManager._glBindVertexArray(0);
    }

    void linkInstanceBuffer(int instanceVbo) {
        init();
        if (instanceVbo < 0) {
            return;
        }
        if (linkedInstanceVbo == instanceVbo) {
            return;
        }

        GlStateManager._glBindVertexArray(vao);
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, instanceVbo);

        VicGpuDivisor divisor = VicGpuDivisor.current();
        GL33.glEnableVertexAttribArray(2);
        GL33.glVertexAttribPointer(
                2, 3, GL33.GL_FLOAT, false, VicGpuInstanceBuffer.INSTANCE_STRIDE, 0L);
        divisor.perInstance(2);

        GL33.glEnableVertexAttribArray(3);
        GL33.glVertexAttribPointer(
                3, 1, GL33.GL_FLOAT, false, VicGpuInstanceBuffer.INSTANCE_STRIDE, 12L);
        divisor.perInstance(3);

        GL33.glEnableVertexAttribArray(4);
        GL33.glVertexAttribPointer(
                4, 4, GL33.GL_FLOAT, false, VicGpuInstanceBuffer.INSTANCE_STRIDE, 16L);
        divisor.perInstance(4);

        GL33.glEnableVertexAttribArray(5);
        GL33.glVertexAttribIPointer(
                5, 2, GL33.GL_INT, VicGpuInstanceBuffer.INSTANCE_STRIDE, 32L);
        divisor.perInstance(5);

        GlStateManager._glBindVertexArray(0);
        linkedInstanceVbo = instanceVbo;
    }

    void updateSpriteUvs(float[] cornerUvs) {
        init();
        for (int i = 0; i < 4; i++) {
            int base = i * FLOATS_PER_VERTEX;
            vertexData[base + 3] = cornerUvs[i * 2];
            vertexData[base + 4] = cornerUvs[i * 2 + 1];
        }
        GlStateManager._glBindBuffer(GL33.GL_ARRAY_BUFFER, vertexVbo);
        vertexUploadBuffer.clear();
        vertexUploadBuffer.put(vertexData);
        vertexUploadBuffer.flip();
        GL33.glBufferSubData(GL33.GL_ARRAY_BUFFER, 0, vertexUploadBuffer);
    }

    void bind() {
        init();
        GlStateManager._glBindVertexArray(vao);
    }

    void unbind() {
        GlStateManager._glBindVertexArray(0);
    }

    void drawInstanced(int instanceCount) {
        if (instanceCount <= 0) {
            return;
        }
        GL33.glDrawElementsInstanced(
                GL33.GL_TRIANGLES, INDICES.length, GL33.GL_UNSIGNED_INT, 0L, instanceCount);
    }

    /** Phase 6：从 {@link VicGpuParticleSsbo} 间接命令缓冲读取 instanceCount 绘制。 */
    void drawIndirect() {
        if (!VicGpuGlCapabilities.isIndirectDrawSupported()) {
            return;
        }
        org.lwjgl.opengl.GL42.glDrawElementsIndirect(
                GL33.GL_TRIANGLES, GL33.GL_UNSIGNED_INT, 0L);
    }

    void destroy() {
        linkedInstanceVbo = -1;
        if (indexUploadBuffer != null) {
            MemoryUtil.memFree(indexUploadBuffer);
            indexUploadBuffer = null;
        }
        if (vertexUploadBuffer != null) {
            MemoryUtil.memFree(vertexUploadBuffer);
            vertexUploadBuffer = null;
        }
        if (indexEbo >= 0) {
            GL33.glDeleteBuffers(indexEbo);
            indexEbo = -1;
        }
        if (vertexVbo >= 0) {
            GL33.glDeleteBuffers(vertexVbo);
            vertexVbo = -1;
        }
        if (vao >= 0) {
            GlStateManager._glBindVertexArray(0);
            GL33.glDeleteVertexArrays(vao);
            vao = -1;
        }
    }
}
