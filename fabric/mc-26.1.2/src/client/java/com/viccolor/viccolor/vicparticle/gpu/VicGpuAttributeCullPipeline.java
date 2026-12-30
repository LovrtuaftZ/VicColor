// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import com.viccolor.viccolor.scriptengine.ScriptEmitter;
import com.viccolor.viccolor.scriptengine.ScriptEmitterManager;
import com.viccolor.viccolor.vicparticle.ModelParticleGroup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import net.minecraft.client.Camera;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL43;
import org.slf4j.Logger;

/**
 * P3：Billboard attribute-instanced 路径 GPU 视锥剔除 + compact + indirect 零读回 draw。
 */
public final class VicGpuAttributeCullPipeline {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static VicGpuBoundAttributeCullProgram cullProgram;
    private static VicGpuBoundAttributeCompactProgram compactProgram;
    private static VicGpuCullFinalizeProgram finalizeProgram;
    private static VicGpuAttributeCullBuffers buffers;
    private static boolean runtimeEnabled;

    private VicGpuAttributeCullPipeline() {}

    public static boolean isRuntimeEnabled() {
        return runtimeEnabled
                && cullProgram != null
                && cullProgram.isValid()
                && compactProgram != null
                && compactProgram.isValid()
                && finalizeProgram != null
                && finalizeProgram.isValid();
    }

    /** 小批量（如 lone single）视锥剔除易在 shrink/混场后误杀，跳过 CPU/GPU cull 全量 draw。 */
    private static final int FRUSTUM_CULL_MIN_COUNT = 8;

    public static boolean shouldBypassFrustumCull(int count) {
        return count > 0 && count < FRUSTUM_CULL_MIN_COUNT;
    }

    /** 小批量、相机在特效体积内、或处于点云包围中时跳过视锥剔除。 */
    public static boolean shouldBypassFrustumCull(int count, Camera camera) {
        if (shouldBypassFrustumCull(count)) {
            return true;
        }
        return camera != null && shouldBypassFrustumCullNearEffect(camera);
    }

    public static boolean shouldBypassFrustumCull(
            int count, Camera camera, float[] relX, float[] relY, float[] relZ) {
        if (shouldBypassFrustumCull(count, camera)) {
            return true;
        }
        return shouldBypassFrustumCullInsideCloud(relX, relY, relZ, count);
    }

    /** 相机距任一 Script 发射器或 model 组锚点 ≤ bounds 时视为在特效内部。 */
    public static boolean shouldBypassFrustumCullNearEffect(Camera camera) {
        float bounds = VicGpuComputeConfig.effectLodBoundsRadius();
        double limitSq = bounds * bounds;
        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        for (ScriptEmitter emitter : ScriptEmitterManager.getInstance().view()) {
            if (isWithinBoundsSq(
                    camX, camY, camZ, emitter.originX(), emitter.originY(), emitter.originZ(), limitSq)) {
                return true;
            }
        }
        for (ModelParticleGroup group : VicParticleManager.modelGroupsView()) {
            if (isWithinBoundsSq(
                    camX, camY, camZ, group.originX(), group.originY(), group.originZ(), limitSq)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWithinBoundsSq(
            double camX,
            double camY,
            double camZ,
            double originX,
            double originY,
            double originZ,
            double limitSq) {
        double dx = originX - camX;
        double dy = originY - camY;
        double dz = originZ - camZ;
        return dx * dx + dy * dy + dz * dz <= limitSq;
    }

    /**
     * 相机相对坐标下，若邻近粒子覆盖多个象限则视为处于点云内部（公式 model 组）。
     *
     * <p>点云内部时中心点视锥测试会误杀 90%+ 粒子（斜向视角尤甚）。
     */
    public static boolean shouldBypassFrustumCullInsideCloud(
            float[] relX, float[] relY, float[] relZ, int count) {
        if (count <= 0 || relX == null || relY == null || relZ == null) {
            return false;
        }
        int samples = Math.min(count, 64);
        int within = 0;
        int octantMask = 0;
        float arm = Math.max(VicGpuComputeConfig.effectLodBoundsRadius(), 3.5f);
        float armSq = arm * arm;
        for (int s = 0; s < samples; s++) {
            int i = s * count / samples;
            float x = relX[i];
            float y = relY[i];
            float z = relZ[i];
            float d2 = x * x + y * y + z * z;
            if (d2 <= armSq) {
                within++;
                int oct = (x >= 0 ? 1 : 0) | (y >= 0 ? 2 : 0) | (z >= 0 ? 4 : 0);
                octantMask |= (1 << oct);
            }
        }
        return within >= Math.max(8, samples / 8) && Integer.bitCount(octantMask) >= 5;
    }

    /** @deprecated 使用 {@link #shouldBypassFrustumCull(int)} */
    @Deprecated
    public static boolean shouldBypassGpuCull(int count) {
        return shouldBypassFrustumCull(count);
    }

    public static boolean shouldRunCull() {
        return isRuntimeEnabled() && VicGpuComputeConfig.useFrustumCull();
    }

    public static void initShaders(ResourceProvider provider) {
        if (!VicGpuComputeConfig.enableGpuCull() || !VicGpuGlCapabilities.isComputeSupported()) {
            destroy();
            return;
        }
        cullProgram = VicGpuBoundAttributeCullProgram.load(provider);
        compactProgram = VicGpuBoundAttributeCompactProgram.load(provider);
        finalizeProgram = VicGpuCullFinalizeProgram.load(provider);
        if (buffers == null) {
            buffers = new VicGpuAttributeCullBuffers();
        }
        runtimeEnabled =
                cullProgram.isValid() && compactProgram.isValid() && finalizeProgram.isValid();
    }

    public static void clear() {
        destroy();
    }

    /** clear 后回收 cull SSBO 峰值，保留已编译 program。 */
    public static void shrinkAfterClear() {
        if (buffers != null) {
            buffers.shrinkToInitial();
        }
    }

    public static boolean hasPeakBuffers() {
        return buffers != null && buffers.hasPeakCapacity();
    }

    public static long estimatedVramBytes() {
        return buffers != null ? buffers.estimatedVramBytes() : 0L;
    }

    public static void shrinkToFit(int requiredInstances) {
        if (buffers != null) {
            buffers.shrinkToFit(requiredInstances);
        }
    }

    /**
     * 对 attribute 实例执行 GPU cull → compact → finalize，并将结果复制到 instance VBO。
     *
     * @return {@code -1} 未执行；{@code -2} 应 {@code drawIndirect}；否则为 visibleCount
     */
    public static int cullAndCompactInstances(
            ByteBuffer instanceData,
            float[] worldX,
            float[] worldY,
            float[] worldZ,
            float[] radii,
            int count,
            int instanceVbo,
            Matrix4f projection,
            Matrix4f modelView) {
        if (!shouldRunCull() || count <= 0 || instanceVbo < 0) {
            return -1;
        }
        if (shouldBypassFrustumCull(count)
                || shouldBypassFrustumCullInsideCloud(worldX, worldY, worldZ, count)) {
            return -1;
        }

        if (instanceData != null) {
            buffers.uploadSourceInstances(instanceData, count);
        } else if (!VicGpuComputeConfig.enableAttributeCullSsboInput()) {
            return -1;
        }
        buffers.uploadWorldPositions(worldX, worldY, worldZ, radii, count);
        buffers.resetCullState(count);

        Matrix4f clipMat = VicGpuFrustum.clipMatrix(projection, modelView);
        float[] clipFlat = VicGpuFrustum.clipMatrixFlat(projection, modelView);

        cullProgram.bind();
        buffers.bindForAttributeCull();
        cullProgram.setActiveCount(count);
        cullProgram.setClipMatrix(clipFlat);
        int groups = (count + 63) / 64;
        GL43.glDispatchCompute(groups, 1, 1);
        GL43.glMemoryBarrier(
                GL43.GL_SHADER_STORAGE_BARRIER_BIT | GL43.GL_ATOMIC_COUNTER_BARRIER_BIT);
        VicGpuSyncAudit.onCullMemoryBarrier();
        cullProgram.unbind();
        buffers.unbindAll();

        int visibleAfterCull = buffers.readVisibleCountForStats();
        if (VicGpuComputeConfig.debug()
                && visibleAfterCull == 0
                && count > 0
                && anyCenterVisibleInClip(worldX, worldY, worldZ, count, clipMat)) {
            LOGGER.error(
                    "VicColor attribute GPU cull false negative (0/{}) — check visibleCounter SSBO",
                    count);
        }

        compactProgram.bind();
        buffers.bindForAttributeCompact();
        GL43.glDispatchCompute(groups, 1, 1);
        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
        VicGpuSyncAudit.onCullMemoryBarrier();
        compactProgram.unbind();
        buffers.unbindAll();

        buffers.bindForFinalize();
        finalizeProgram.dispatch();
        GL43.glMemoryBarrier(
                GL43.GL_SHADER_STORAGE_BARRIER_BIT | GL43.GL_COMMAND_BARRIER_BIT);
        VicGpuSyncAudit.onCullMemoryBarrier();
        buffers.unbindAll();

        int drawInstanceCount = buffers.readIndirectInstanceCount();
        if (drawInstanceCount <= 0 && visibleAfterCull > 0) {
            drawInstanceCount = visibleAfterCull;
        }
        drawInstanceCount = Math.min(drawInstanceCount, count);

        if (drawInstanceCount <= 0 && count > 0 && anyCenterVisibleInClip(worldX, worldY, worldZ, count, clipMat)) {
            VicGpuPerformanceMonitor.recordCull(count, count, 0);
            VicGpuPerformanceMonitor.recordIndirectDraw(0);
            return -1;
        }

        buffers.copyDestToInstanceVbo(instanceVbo, drawInstanceCount);

        int culled = Math.max(0, count - drawInstanceCount);
        VicGpuPerformanceMonitor.recordCull(count, drawInstanceCount, culled);
        VicGpuPerformanceMonitor.recordIndirectDraw(
                VicGpuComputeConfig.enableIndirectDraw() ? drawInstanceCount : 0);

        if (VicGpuComputeConfig.enableIndirectDraw()) {
            return -2;
        }
        return drawInstanceCount;
    }

    public static void bindIndirectDraw() {
        if (buffers != null) {
            buffers.bindIndirectDraw();
        }
    }

    /** P6-3：VBO → cull source SSBO（由 {@link VicGpuInstancedDrawer} 在 uploadStaging 后调用）。 */
    static void uploadSourceFromInstanceVbo(int instanceVbo, int count) {
        if (buffers != null) {
            buffers.uploadSourceFromInstanceVbo(instanceVbo, count);
        }
    }

    public static void unbindIndirectDraw() {
        if (buffers != null) {
            buffers.unbindIndirectDraw();
        }
    }

    private static boolean anyCenterVisibleInClip(
            float[] wx, float[] wy, float[] wz, int count, Matrix4f clipMat) {
        int samples = Math.min(count, 16);
        for (int s = 0; s < samples; s++) {
            int idx = s * count / samples;
            if (VicGpuFrustum.isCenterVisibleInClip(wx[idx], wy[idx], wz[idx], clipMat)) {
                return true;
            }
        }
        return false;
    }

    /** 从 Worker pack 提取相机相对坐标与半径，供 GPU cull 使用。 */
    public static void extractWorldFromWorkerPack(
            float[] worldInstances,
            int count,
            Camera camera,
            float[] wx,
            float[] wy,
            float[] wz,
            float[] radii) {
        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        for (int i = 0; i < count; i++) {
            int base = i * 8;
            wx[i] = (float) (worldInstances[base] - camX);
            wy[i] = (float) (worldInstances[base + 1] - camY);
            wz[i] = (float) (worldInstances[base + 2] - camZ);
            radii[i] = worldInstances[base + 3];
        }
    }

    /** 从 CPU 实例列表提取相机相对坐标。 */
    public static void extractWorldFromInstances(
            java.util.List<VicGpuParticleInstance> instances,
            Camera camera,
            float partialTick,
            float[] wx,
            float[] wy,
            float[] wz,
            float[] radii) {
        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        for (int i = 0, n = instances.size(); i < n; i++) {
            VicGpuParticleInstance inst = instances.get(i);
            wx[i] = (float) (inst.renderX(partialTick) - camX);
            wy[i] = (float) (inst.renderY(partialTick) - camY);
            wz[i] = (float) (inst.renderZ(partialTick) - camZ);
            radii[i] = inst.quadSize;
        }
    }

    private static void destroy() {
        if (cullProgram != null) {
            cullProgram.destroy();
            cullProgram = null;
        }
        if (compactProgram != null) {
            compactProgram.destroy();
            compactProgram = null;
        }
        if (finalizeProgram != null) {
            finalizeProgram.destroy();
            finalizeProgram = null;
        }
        if (buffers != null) {
            buffers.destroy();
            buffers = null;
        }
        runtimeEnabled = false;
    }

    /** Attribute 视锥剔除 Compute。 */
    static final class VicGpuBoundAttributeCullProgram {

        private static final Identifier SOURCE =
                Identifier.fromNamespaceAndPath("viccolor", "shaders/core/vic_attribute_cull.comp");

        private int programId = -1;
        private int activeCountLoc = -1;
        private int clipMatLoc = -1;

        boolean isValid() {
            return programId >= 0;
        }

        static VicGpuBoundAttributeCullProgram load(ResourceProvider provider) {
            VicGpuBoundAttributeCullProgram program = new VicGpuBoundAttributeCullProgram();
            try {
                program.programId = linkCompute(readResource(provider, SOURCE));
                program.cacheUniforms();
                LOGGER.info("VicColor attribute cull compute shader loaded");
            } catch (Exception ex) {
                program.destroy();
                LOGGER.error("Failed to load VicColor attribute cull compute shader", ex);
            }
            return program;
        }

        void bind() {
            if (programId >= 0) {
                GlStateManager._glUseProgram(programId);
            }
        }

        void unbind() {
            GlStateManager._glUseProgram(0);
        }

        void setActiveCount(int count) {
            if (activeCountLoc >= 0) {
                GL43.glUniform1ui(activeCountLoc, count);
            }
        }

        void setClipMatrix(float[] clip16) {
            if (clipMatLoc >= 0 && clip16 != null && clip16.length >= 16) {
                GL43.glUniformMatrix4fv(clipMatLoc, false, clip16);
            }
        }

        void destroy() {
            if (programId >= 0) {
                GL43.glDeleteProgram(programId);
                programId = -1;
            }
        }

        private void cacheUniforms() {
            activeCountLoc = GL43.glGetUniformLocation(programId, "uActiveCount");
            clipMatLoc = GL43.glGetUniformLocation(programId, "uClipMat");
        }
    }

    /** Attribute compact scatter Compute。 */
    static final class VicGpuBoundAttributeCompactProgram {

        private static final Identifier SOURCE =
                Identifier.fromNamespaceAndPath("viccolor", "shaders/core/vic_attribute_compact.comp");

        private int programId = -1;

        boolean isValid() {
            return programId >= 0;
        }

        static VicGpuBoundAttributeCompactProgram load(ResourceProvider provider) {
            VicGpuBoundAttributeCompactProgram program = new VicGpuBoundAttributeCompactProgram();
            try {
                program.programId = linkCompute(readResource(provider, SOURCE));
                LOGGER.info("VicColor attribute compact compute shader loaded");
            } catch (Exception ex) {
                program.destroy();
                LOGGER.error("Failed to load VicColor attribute compact compute shader", ex);
            }
            return program;
        }

        void bind() {
            if (programId >= 0) {
                GlStateManager._glUseProgram(programId);
            }
        }

        void unbind() {
            GlStateManager._glUseProgram(0);
        }

        void destroy() {
            if (programId >= 0) {
                GL43.glDeleteProgram(programId);
                programId = -1;
            }
        }
    }

    private static int linkCompute(String source) throws IOException {
        int shader = GL43.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL43.glShaderSource(shader, source);
        GL43.glCompileShader(shader);
        if (GL43.glGetShaderi(shader, GL43.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetShaderInfoLog(shader);
            GL43.glDeleteShader(shader);
            throw new IOException("Compute compile failed: " + log);
        }
        int program = GL43.glCreateProgram();
        GL43.glAttachShader(program, shader);
        GL43.glLinkProgram(program);
        if (GL43.glGetProgrami(program, GL43.GL_LINK_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetProgramInfoLog(program);
            GL43.glDeleteProgram(program);
            GL43.glDeleteShader(shader);
            throw new IOException("Compute link failed: " + log);
        }
        GL43.glDetachShader(program, shader);
        GL43.glDeleteShader(shader);
        return program;
    }

    private static String readResource(ResourceProvider provider, Identifier location)
            throws IOException {
        Resource resource = provider.getResourceOrThrow(location);
        try (InputStream input = resource.open()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
