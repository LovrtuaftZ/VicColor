// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.refresh;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.scriptengine.RefreshParticleStore;
import com.viccolor.viccolor.scriptengine.RefreshPointCloud;
import com.viccolor.viccolor.scriptengine.ScriptEmitter;
import com.viccolor.viccolor.scriptengine.ScriptEmitterManager;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuQuadParticleBuilder;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuBufferStorage;
import com.viccolor.viccolor.scriptengine.ScriptSimSettings;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate;
import com.viccolor.viccolor.vicparticle.gpu.VicRefreshDecimation;
import com.viccolor.viccolor.vicparticle.gpu.VicRefreshGpuTransformPipeline;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuIrisRenderBridge;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuInstancedShader;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuGlCompat;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuLegacyDraw;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteBinding;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor.RefreshPath;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuShaderClientSetup;
import com.viccolor.viccolor.vicparticle.gpu.VicRefreshInstancedDrawer;
import com.viccolor.viccolor.vicparticle.gpu.VicRefreshInstanceBuffer;
import com.viccolor.viccolor.vicparticle.gpu.VicRenderFrameGuard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/** Refresh 专用点渲染：SoA 点云 + GPU instancing 或 BufferBuilder 回退。 */
public final class VicRefreshPointRenderer {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int FLOATS_PER_VERTEX = 7;
    private static final int VERTS_PER_QUAD = 4;
    private static final int FLOATS_PER_POINT = FLOATS_PER_VERTEX * VERTS_PER_QUAD;
    private static final int FLOATS_PER_PACKED_POINT = VicRefreshInstanceBuffer.FLOATS_PER_PACKED_POINT;

    private static float[] packedScratch;
    private static float[] vertexScratch;

    private static final Vector3f[] CORNERS = {
        new Vector3f(-1f, -1f, 0f),
        new Vector3f(-1f, 1f, 0f),
        new Vector3f(1f, 1f, 0f),
        new Vector3f(1f, -1f, 0f)
    };

    private static int lastPointCount;
    private static boolean loggedDebugOnce;

    private VicRefreshPointRenderer() {}

    public static int lastPointCount() {
        return lastPointCount;
    }

    /** MC 26.1：将 Refresh 点云写入 {@link QuadParticleRenderState}。 */
    public static int extractPoints(QuadParticleRenderState quadState, Camera camera, float partialTick) {
        if (quadState == null) {
            return 0;
        }
        if (!VicRenderFrameGuard.tryBeginRefreshPass()) {
            return 0;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return 0;
        }

        ScriptEmitterManager.getInstance()
                .syncEmitRefreshBeforeRender(VicRenderFrameGuard.frameSerial());
        VicEffectLodGate.beginFrameDraw(camera);

        RefreshParticleStore store = RefreshParticleStore.getInstance();
        if (store.cloudCount() == 0) {
            lastPointCount = 0;
            return 0;
        }

        Map<SimpleParticleType, List<RefreshPointCloud>> buckets = new HashMap<>();
        for (RefreshPointCloud cloud : store.clouds()) {
            if (!VicEffectLodGate.shouldDrawEmitter(cloud.emitterId())) {
                continue;
            }
            SimpleParticleType type = resolveParticleType(cloud.emitterId());
            buckets.computeIfAbsent(type, ignored -> new ArrayList<>()).add(cloud);
        }

        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);

        int totalPoints = 0;
        for (Map.Entry<SimpleParticleType, List<RefreshPointCloud>> entry : buckets.entrySet()) {
            totalPoints +=
                    extractBucket(
                            quadState,
                            mc,
                            entry.getKey(),
                            entry.getValue(),
                            camera,
                            camX,
                            camY,
                            camZ);
        }

        lastPointCount = totalPoints;
        return totalPoints;
    }

    private static int extractBucket(
            QuadParticleRenderState quadState,
            Minecraft mc,
            SimpleParticleType particleType,
            List<RefreshPointCloud> clouds,
            Camera camera,
            double camX,
            double camY,
            double camZ) {
        VicGpuParticleSpriteBinding binding = VicGpuParticleSpriteRegistry.resolve(mc, particleType);
        float baseQuadSize = binding.baseQuadSize();

        int packedCapacity = 0;
        for (RefreshPointCloud cloud : clouds) {
            EmitterOrigin origin = resolveEmitterOrigin(cloud.emitterId());
            double dist =
                    Math.sqrt(
                            (origin.x() - camX) * (origin.x() - camX)
                                    + (origin.y() - camY) * (origin.y() - camY)
                                    + (origin.z() - camZ) * (origin.z() - camZ));
            int stride = VicRefreshDecimation.strideForDistance(dist);
            packedCapacity += cloud.decimatedCount(stride);
        }
        if (packedCapacity == 0) {
            return 0;
        }

        if (packedScratch == null || packedScratch.length < packedCapacity * FLOATS_PER_PACKED_POINT) {
            packedScratch = new float[packedCapacity * FLOATS_PER_PACKED_POINT];
        }

        int pointCount = 0;
        int packedOffset = 0;
        for (RefreshPointCloud cloud : clouds) {
            EmitterOrigin origin = resolveEmitterOrigin(cloud.emitterId());
            double dist =
                    Math.sqrt(
                            (origin.x() - camX) * (origin.x() - camX)
                                    + (origin.y() - camY) * (origin.y() - camY)
                                    + (origin.z() - camZ) * (origin.z() - camZ));
            int stride = VicRefreshDecimation.strideForDistance(dist);
            int written = cloud.packPoints(packedScratch, packedOffset, camX, camY, camZ, stride);
            pointCount += written;
            packedOffset += written * FLOATS_PER_PACKED_POINT;
        }
        if (pointCount == 0) {
            return 0;
        }

        for (int index = 0; index < pointCount; index++) {
            int packed = index * FLOATS_PER_PACKED_POINT;
            VicGpuQuadParticleBuilder.addBillboard(
                    quadState,
                    binding,
                    camera,
                    camX + packedScratch[packed],
                    camY + packedScratch[packed + 1],
                    camZ + packedScratch[packed + 2],
                    baseQuadSize * packedScratch[packed + 7],
                    packedScratch[packed + 3],
                    packedScratch[packed + 4],
                    packedScratch[packed + 5],
                    packedScratch[packed + 6],
                    LightCoordsUtil.FULL_BRIGHT);
        }
        return pointCount;
    }

    public static void renderInParticlePass(PoseStack poseStack, Camera camera, float partialTick) {
        renderInternal(poseStack, camera, partialTick, false, true);
    }

    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        renderInternal(poseStack, camera, partialTick, true, false);
    }

    private static void renderInternal(
            PoseStack poseStack,
            Camera camera,
            float partialTick,
            boolean applyParticleModelView,
            boolean inParticleEnginePass) {
        if (!VicRenderFrameGuard.tryBeginRefreshPass()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        ScriptEmitterManager.getInstance()
                .syncEmitRefreshBeforeRender(VicRenderFrameGuard.frameSerial());
        VicEffectLodGate.beginFrameDraw(camera);

        RefreshParticleStore store = RefreshParticleStore.getInstance();
        if (store.cloudCount() == 0) {
            lastPointCount = 0;
            VicGpuPerformanceMonitor.recordRefreshFrame(RefreshPath.NONE, 0, 0, 0, 0);
            return;
        }

        Map<SimpleParticleType, List<RefreshPointCloud>> buckets = new HashMap<>();
        for (RefreshPointCloud cloud : store.clouds()) {
            if (!VicEffectLodGate.shouldDrawEmitter(cloud.emitterId())) {
                continue;
            }
            SimpleParticleType type = resolveParticleType(cloud.emitterId());
            buckets.computeIfAbsent(type, ignored -> new ArrayList<>()).add(cloud);
        }

        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);

        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
        Matrix4f projection = VicGpuGlCompat.copyProjectionMatrix();

        int totalPoints = 0;
        double totalPackMs = 0;
        double totalUploadMs = 0;
        double totalDrawMs = 0;
        RefreshPath framePath = RefreshPath.NONE;

        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        if (applyParticleModelView) {
            VicGpuGlCompat.pushModelView(modelViewStack);
            VicGpuGlCompat.mulModelView(modelViewStack, poseStack.last().pose());
            VicGpuGlCompat.syncModelViewMatrix();
            modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
        }

        try {
            if (applyParticleModelView) {
                VicGpuGlCompat.turnOnLightLayer();
                VicGpuGlCompat.enableDepthTest();
                VicGpuGlCompat.depthMask(true);
            }

            TextureManager textureManager = mc.getTextureManager();
            for (Map.Entry<SimpleParticleType, List<RefreshPointCloud>> entry : buckets.entrySet()) {
                SimpleParticleType particleType = entry.getKey();
                VicGpuParticleSpriteBinding binding =
                        VicGpuParticleSpriteRegistry.resolve(mc, particleType);
                BucketRenderResult result =
                        renderBucket(
                                particleType,
                                entry.getValue(),
                                binding,
                                camera,
                                camX,
                                camY,
                                camZ,
                                modelView,
                                projection,
                                textureManager,
                                inParticleEnginePass);
                totalPoints += result.pointCount;
                totalPackMs += result.packMs;
                totalUploadMs += result.uploadMs;
                totalDrawMs += result.drawMs;
                if (result.path != RefreshPath.NONE) {
                    framePath = result.path;
                }
            }

            if (applyParticleModelView) {
                VicGpuGlCompat.turnOffLightLayer();
            }
        } finally {
            if (applyParticleModelView) {
                VicGpuGlCompat.popModelView(modelViewStack);
                VicGpuGlCompat.syncModelViewMatrix();
            }
        }

        lastPointCount = totalPoints;
        VicGpuPerformanceMonitor.recordRefreshFrame(
                framePath, totalPoints, totalPackMs, totalUploadMs, totalDrawMs);

        if (VicGpuComputeConfig.debug() && !loggedDebugOnce && totalPoints > 0) {
            loggedDebugOnce = true;
            LOGGER.info(
                    "VicColor refresh render: points={} clouds={} path={} pmb={}",
                    totalPoints,
                    store.cloudCount(),
                    framePath.id(),
                    VicGpuBufferStorage.isPersistentUsable());
        }
    }

    private record BucketRenderResult(
            int pointCount, RefreshPath path, double packMs, double uploadMs, double drawMs) {}

    private static BucketRenderResult renderBucket(
            SimpleParticleType particleType,
            List<RefreshPointCloud> clouds,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            double camX,
            double camY,
            double camZ,
            Matrix4f modelView,
            Matrix4f projection,
            TextureManager textureManager,
            boolean inParticleEnginePass) {
        float baseQuadSize = binding.baseQuadSize();

        int packedCapacity = 0;
        for (RefreshPointCloud cloud : clouds) {
            EmitterOrigin origin = resolveEmitterOrigin(cloud.emitterId());
            double dist =
                    Math.sqrt(
                            (origin.x() - camX) * (origin.x() - camX)
                                    + (origin.y() - camY) * (origin.y() - camY)
                                    + (origin.z() - camZ) * (origin.z() - camZ));
            int stride = VicRefreshDecimation.strideForDistance(dist);
            packedCapacity += cloud.decimatedCount(stride);
        }
        if (packedCapacity == 0) {
            return new BucketRenderResult(0, RefreshPath.NONE, 0, 0, 0);
        }

        if (VicRefreshGpuTransformPipeline.canUse()
                && VicGpuInstancedShader.shouldUseRefreshInstancing()) {
            BucketRenderResult gpuResult =
                    renderBucketGpuTransform(
                            clouds,
                            binding,
                            camera,
                            camX,
                            camY,
                            camZ,
                            modelView,
                            projection,
                            textureManager,
                            inParticleEnginePass,
                            baseQuadSize,
                            packedCapacity);
            if (gpuResult != null) {
                return gpuResult;
            }
        }

        if (packedScratch == null || packedScratch.length < packedCapacity * FLOATS_PER_PACKED_POINT) {
            packedScratch = new float[packedCapacity * FLOATS_PER_PACKED_POINT];
        }

        long packStart = System.nanoTime();
        int pointCount = 0;
        int packedOffset = 0;
        for (RefreshPointCloud cloud : clouds) {
            EmitterOrigin origin = resolveEmitterOrigin(cloud.emitterId());
            double dist =
                    Math.sqrt(
                            (origin.x() - camX) * (origin.x() - camX)
                                    + (origin.y() - camY) * (origin.y() - camY)
                                    + (origin.z() - camZ) * (origin.z() - camZ));
            int stride = VicRefreshDecimation.strideForDistance(dist);
            int written = cloud.packPoints(packedScratch, packedOffset, camX, camY, camZ, stride);
            pointCount += written;
            packedOffset += written * FLOATS_PER_PACKED_POINT;
        }
        double packMs = (System.nanoTime() - packStart) / 1_000_000.0;

        if (pointCount == 0) {
            return new BucketRenderResult(0, RefreshPath.NONE, packMs, 0, 0);
        }

        if (VicGpuInstancedShader.shouldUseRefreshInstancing()) {
            VicRefreshInstancedDrawer drawer = VicGpuShaderClientSetup.refreshDrawer();
            if (drawer != null) {
                long drawStart = System.nanoTime();
                boolean ok =
                        drawer.drawBucket(
                                binding,
                                packedScratch,
                                pointCount,
                                baseQuadSize,
                                camera,
                                modelView,
                                projection,
                                textureManager,
                                inParticleEnginePass);
                double drawMs = (System.nanoTime() - drawStart) / 1_000_000.0;
                if (ok) {
                    double uploadMs = drawer.lastUploadNanos() / 1_000_000.0;
                    RefreshPath path =
                            VicGpuIrisRenderBridge.isIrisShaderPackActive()
                                    ? RefreshPath.REFRESH_IRIS_INSTANCED
                                    : RefreshPath.REFRESH_INSTANCED;
                    return new BucketRenderResult(
                            pointCount, path, packMs, uploadMs, drawMs);
                }
                long legacyStart = System.nanoTime();
                int drawn =
                        renderLegacyBucket(
                                binding, camera, pointCount, baseQuadSize, textureManager);
                drawMs += (System.nanoTime() - legacyStart) / 1_000_000.0;
                return new BucketRenderResult(
                        drawn, RefreshPath.REFRESH_FALLBACK, packMs, 0, drawMs);
            }
        }

        long drawStart = System.nanoTime();
        int drawn =
                renderLegacyBucket(binding, camera, pointCount, baseQuadSize, textureManager);
        double drawMs = (System.nanoTime() - drawStart) / 1_000_000.0;
        return new BucketRenderResult(drawn, RefreshPath.REFRESH_BUFFER, packMs, 0, drawMs);
    }

    private static BucketRenderResult renderBucketGpuTransform(
            List<RefreshPointCloud> clouds,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            double camX,
            double camY,
            double camZ,
            Matrix4f modelView,
            Matrix4f projection,
            TextureManager textureManager,
            boolean inParticleEnginePass,
            float baseQuadSize,
            int totalPoints) {
        for (RefreshPointCloud cloud : clouds) {
            cloud.ensureGpuTemplateUploaded();
            if (!cloud.isGpuTemplateReady()) {
                return null;
            }
        }

        double wallSeconds = ScriptSimSettings.elapsedWallSeconds();
        long computeStart = System.nanoTime();
        int outputBase = 0;
        int pointCount = 0;
        for (RefreshPointCloud cloud : clouds) {
            EmitterOrigin origin = resolveEmitterOrigin(cloud.emitterId());
            double dist =
                    Math.sqrt(
                            (origin.x() - camX) * (origin.x() - camX)
                                    + (origin.y() - camY) * (origin.y() - camY)
                                    + (origin.z() - camZ) * (origin.z() - camZ));
            int stride = VicRefreshDecimation.strideForDistance(dist);
            double angleY = wallSeconds * cloud.spinYRadPerSec();
            int count =
                    VicRefreshGpuTransformPipeline.dispatchCloud(
                            cloud,
                            origin.x(),
                            origin.y(),
                            origin.z(),
                            angleY,
                            camX,
                            camY,
                            camZ,
                            baseQuadSize,
                            outputBase,
                            stride);
            if (count <= 0) {
                return null;
            }
            outputBase += count;
            pointCount += count;
        }
        double packMs = (System.nanoTime() - computeStart) / 1_000_000.0;
        if (pointCount <= 0) {
            return null;
        }

        VicRefreshInstancedDrawer drawer = VicGpuShaderClientSetup.refreshDrawer();
        if (drawer == null) {
            return null;
        }
        long drawStart = System.nanoTime();
        boolean ok =
                drawer.drawBucketFromGpuOutput(
                        binding,
                        pointCount,
                        camera,
                        modelView,
                        projection,
                        textureManager,
                        inParticleEnginePass);
        double drawMs = (System.nanoTime() - drawStart) / 1_000_000.0;
        if (!ok) {
            return null;
        }
        double uploadMs = drawer.lastUploadNanos() / 1_000_000.0;
        RefreshPath path =
                VicGpuIrisRenderBridge.isIrisShaderPackActive()
                        ? RefreshPath.REFRESH_IRIS_GPU
                        : RefreshPath.REFRESH_GPU;
        return new BucketRenderResult(pointCount, path, packMs, uploadMs, drawMs);
    }

    private record EmitterOrigin(double x, double y, double z) {}

    private static EmitterOrigin resolveEmitterOrigin(long emitterId) {
        for (ScriptEmitter emitter : ScriptEmitterManager.getInstance().view()) {
            if (emitter.emitterId() == emitterId) {
                return new EmitterOrigin(emitter.originX(), emitter.originY(), emitter.originZ());
            }
        }
        return new EmitterOrigin(0, 0, 0);
    }

    private static int renderLegacyBucket(
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            int pointCount,
            float baseQuadSize,
            TextureManager textureManager) {
        int neededVertexFloats = pointCount * FLOATS_PER_POINT;
        if (vertexScratch == null || vertexScratch.length < neededVertexFloats) {
            vertexScratch = new float[neededVertexFloats];
        }

        float[] spriteUvs = binding.cornerUvs();
        Quaternionf rotation = camera.rotation();
        Vector3f rotated = new Vector3f();

        for (int index = 0; index < pointCount; index++) {
            int packed = index * FLOATS_PER_PACKED_POINT;
            float cx = packedScratch[packed];
            float cy = packedScratch[packed + 1];
            float cz = packedScratch[packed + 2];
            float half = baseQuadSize * packedScratch[packed + 7];
            int base = index * FLOATS_PER_POINT;

            for (int corner = 0; corner < 4; corner++) {
                rotated.set(CORNERS[corner]);
                rotated.rotate(rotation);
                rotated.mul(half);
                rotated.add(cx, cy, cz);

                int vi = base + corner * FLOATS_PER_VERTEX;
                vertexScratch[vi] = rotated.x;
                vertexScratch[vi + 1] = rotated.y;
                vertexScratch[vi + 2] = rotated.z;
                vertexScratch[vi + 3] = spriteUvs[corner * 2];
                vertexScratch[vi + 4] = spriteUvs[corner * 2 + 1];
                vertexScratch[vi + 5] = packedScratch[packed + 3];
                vertexScratch[vi + 6] = packedScratch[packed + 4];
            }
        }

        SingleQuadParticle.Layer layer = binding.layer();
        VicGpuLegacyDraw.drawQuads(
                layer,
                textureManager,
                builder -> {
                    for (int index = 0; index < pointCount; index++) {
                        int packed = index * FLOATS_PER_PACKED_POINT;
                        float r = packedScratch[packed + 3];
                        float g = packedScratch[packed + 4];
                        float b = packedScratch[packed + 5];
                        float a = packedScratch[packed + 6];
                        int base = index * FLOATS_PER_POINT;

                        for (int corner = 0; corner < 4; corner++) {
                            int vi = base + corner * FLOATS_PER_VERTEX;
                            builder.addVertex(
                                            vertexScratch[vi],
                                            vertexScratch[vi + 1],
                                            vertexScratch[vi + 2])
                                    .setUv(vertexScratch[vi + 3], vertexScratch[vi + 4])
                                    .setColor(r, g, b, a)
                                    .setLight(LightCoordsUtil.FULL_BRIGHT);
                        }
                    }
                });
        return pointCount;
    }

    private static SimpleParticleType resolveParticleType(long emitterId) {
        for (ScriptEmitter emitter : ScriptEmitterManager.getInstance().view()) {
            if (emitter.emitterId() == emitterId) {
                return emitter.particleType();
            }
        }
        return ParticleTypes.END_ROD;
    }
}
