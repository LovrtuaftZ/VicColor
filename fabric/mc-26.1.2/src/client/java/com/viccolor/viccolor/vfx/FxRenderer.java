// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Two texture-atlas batches per view. Ordinary end-rod layers stay in the vanilla particle pass. */
public final class FxRenderer {
    private static final FxRenderer RENDERER = new FxRenderer();
    private final Matrix3f view = new Matrix3f(), rotated = new Matrix3f();
    private FxMesh[] draws = new FxMesh[16];
    private final FxMesh.Sink emitter = this::vertex;
    private int active;
    private VertexConsumer out;
    private final Matrix4f pose = new Matrix4f();
    // The default Matrix4fc vertex overload creates a vector per vertex on a cold JVM.
    private final Vector3f position = new Vector3f();
    private final FxQuadBatch staging = new FxQuadBatch(pose);
    private final FxFieldPass fields = new FxFieldPass();
    private final FxRetained retained = new FxRetained();
    private static int reused;
    private int quads, colorBound, lightBound;
    private static int lastQuads;
    private static int lastRods;
    private static int lastCulled;
    private static long serial;
    static boolean stageLighting;
    private final Matrix4f stageView = new Matrix4f();
    private CameraRenderState stageCamera;
    private RenderBuffers stageBuffers;
    private GpuBufferSlice stageProjection, stageFog;
    private ProjectionType stageProjectionType;

    private FxRenderer() {}

    static void register() {
        FxPipelines.bootstrap();
        FxFieldView.register();
        ClientLifecycleEvents.CLIENT_STARTED.register(FxAtlas::create);
    }

    static boolean fieldSupported() { return RENDERER.fields.available(); }
    public static void afterWorld() {
        RENDERER.drawStage();
        RENDERER.fields.afterWorld();
        FxFrameLog.workload(submittedFieldPoints(), submittedFieldDraws(), lastCulled, lastQuads, reused);
    }
    public static int submittedFieldPoints() { return RENDERER.fields.points; }
    public static int submittedFieldDraws() { return RENDERER.fields.draws; }
    public static int submittedQuads() { return lastQuads; }
    public static int culledLayers() { return lastCulled; }
    public static int submittedRods() { return lastRods; }

    public static int reusedQuads() { return reused; }

    static void clearCache() {
        RenderSystem.assertOnRenderThread();
        RENDERER.retained.clear();
        RENDERER.releaseStage();
        reused = 0;
        Arrays.fill(RENDERER.draws, null);
        RENDERER.staging.clear();
        RENDERER.fields.clear();
        lastQuads = lastRods = lastCulled = 0;
    }

    static boolean outside(Frustum frustum, Vec3 a, double r) {
        return Double.isFinite(r) && !frustum.isVisible(new AABB(
                a.x-r, a.y-r, a.z-r, a.x+r, a.y+r, a.z+r));
    }

    public static int extractRods(QuadParticleRenderState state, Camera camera, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        lastRods = 0;
        long pass = ++serial;
        if (client.level == null) return 0;
        long started = FxFrameLog.timer();
        for (FxScene scene : FxClient.scenes()) {
            if (!scene.inWorld || !scene.hasRods) continue;
            double time = scene.time(client.level.getGameTime() + (double) partialTick);
            var binding = VicGpuParticleSpriteRegistry.resolve(client, ParticleTypes.END_ROD);
            if (binding == null) continue;
            Vec3 offset = scene.anchor.subtract(camera.position());
            Quaternionf q = camera.rotation();
            for (int li = 0; li < scene.layers.size(); li++) {
                if (!scene.shown(li)) continue;
                FxScene.Layer layer = scene.layers.get(li);
                if (!layer.rod) continue;
                FxFrame f = layer.worldSample(time, pass);
                if (f.count() == 0) continue;
                var frustum = camera.getCullFrustum();
                Vec3 a = scene.anchor;
                if (!frustum.pointInFrustum(a.x, a.y, a.z) && outside(frustum, a, f.bound(1, 0, 0))) continue;
                Matrix3f rot = layer.facing ? new Matrix3f().rotation(q)
                        : scene.yaw == 0 ? null : new Matrix3f().rotationY((float) -Math.toRadians(scene.yaw));
                for (int i = 0; i < f.count(); i++) {
                    if (f.alpha[i] <= 0 || f.size[i] <= 0) continue;
                    double x = f.x[i], y = f.y[i], z = f.z[i];
                    double dx = offset.x + (rot == null ? x : rot.m00*x + rot.m10*y + rot.m20*z);
                    double dy = offset.y + (rot == null ? y : rot.m01*x + rot.m11*y + rot.m21*z);
                    double dz = offset.z + (rot == null ? z : rot.m02*x + rot.m12*y + rot.m22*z);
                    state.add(binding.layer(), (float) dx, (float) dy, (float) dz, q.x, q.y, q.z, q.w,
                            f.size[i] * .5f, binding.u0(), binding.u1(), binding.v0(), binding.v1(),
                            FxMesh.rgba(f, i, 1), LightCoordsUtil.FULL_BRIGHT);
                    lastRods++;
                }
            }
        }
        FxFrameLog.add(started, true);
        return lastRods;
    }

    public static void enqueue(FrameGraphBuilder graph, LevelTargetBundle targets, RenderBuffers buffers,
                               CameraRenderState camera, GpuBufferSlice fog) {
        reused = lastCulled = lastQuads = 0;
        RENDERER.fields.begin();
        RENDERER.releaseStage();
        // In 26.1.2 END_MAIN precedes the cloud pass. A translucent effect which correctly avoids
        // writing depth would be covered by distant clouds if submitted there.
        for (FxScene scene : FxClient.scenes()) {
            if (!scene.inWorld || !scene.hasLight) continue;
            var pass = graph.addPass("viccolor_light");
            var main = targets.main = pass.readsAndWrites(targets.main);
            pass.executes(() -> {
                if (stageLighting) {
                    RENDERER.deferStage(camera, buffers, fog);
                    return;
                }
                var color = RenderSystem.outputColorTextureOverride;
                var depth = RenderSystem.outputDepthTextureOverride;
                try {
                    RenderSystem.setShaderFog(fog);
                    RenderSystem.outputColorTextureOverride = main.get().getColorTextureView();
                    RenderSystem.outputDepthTextureOverride = main.get().getDepthTextureView();
                    long started = FxFrameLog.timer();
                    RENDERER.render(camera, buffers.bufferSource());
                    FxFrameLog.add(started, true);
                } finally {
                    RenderSystem.outputColorTextureOverride = color;
                    RenderSystem.outputDepthTextureOverride = depth;
                }
            });
            return;
        }
        RENDERER.retained.clear();
    }

    // The stage option avoids a shader pack's distance fog, cloud pass and heavy bloom.
    // Keep the eye transform from the world pass. The main depth buffer still occludes
    // effects behind solid blocks. Do not retain graph resources across frames.
    private void deferStage(CameraRenderState camera, RenderBuffers buffers, GpuBufferSlice fog) {
        stageCamera = camera;
        stageBuffers = buffers;
        stageView.set(RenderSystem.getModelViewMatrix());
        stageProjectionType = RenderSystem.getProjectionType();
        stageProjection = RenderSystem.getProjectionMatrixBuffer();
        stageFog = fog;
    }

    private void releaseStage() {
        stageCamera = null;
        stageBuffers = null;
        stageProjection = stageFog = null;
        stageProjectionType = null;
    }

    private void drawStage() {
        if (stageCamera == null) return;
        long started = FxFrameLog.timer();
        var target = Minecraft.getInstance().getMainRenderTarget();
        var color = RenderSystem.outputColorTextureOverride;
        var depth = RenderSystem.outputDepthTextureOverride;
        var projection = RenderSystem.getProjectionMatrixBuffer();
        var type = RenderSystem.getProjectionType();
        var fog = RenderSystem.getShaderFog();
        var matrices = RenderSystem.getModelViewStack();
        matrices.pushMatrix();
        try {
            matrices.set(stageView);
            RenderSystem.setProjectionMatrix(stageProjection, stageProjectionType);
            RenderSystem.setShaderFog(stageFog);
            RenderSystem.outputColorTextureOverride = target.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = target.getDepthTextureView();
            render(stageCamera, stageBuffers.bufferSource());
        } finally {
            releaseStage();
            RenderSystem.outputColorTextureOverride = color;
            RenderSystem.outputDepthTextureOverride = depth;
            RenderSystem.setShaderFog(fog);
            RenderSystem.setProjectionMatrix(projection, type);
            matrices.popMatrix();
            FxFrameLog.add(started, true);
        }
    }

    private void render(CameraRenderState camera, MultiBufferSource.BufferSource buffers) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || FxClient.scenes().length == 0) return;
        double tick = client.level.getGameTime() + (double) client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        view.rotation(camera.orientation).transpose();
        long pass = ++serial;
        float pixel = 2.3f / (Math.abs(camera.projectionMatrix.m11()) * client.getWindow().getHeight());
        active = quads = colorBound = lightBound = 0;
        retained.begin(camera.orientation, pixel);
        for (FxScene scene : FxClient.scenes()) {
            if (!scene.inWorld || !scene.hasLight) continue;
            double time = scene.time(tick);
            Vec3 v = scene.anchor.subtract(camera.pos);
            double ax = view.m00*v.x + view.m10*v.y + view.m20*v.z;
            double ay = view.m01*v.x + view.m11*v.y + view.m21*v.z;
            double az = view.m02*v.x + view.m12*v.y + view.m22*v.z;
            Vec3 a = scene.anchor;
            Matrix3f basis = scene.yaw == 0 ? view : rotated.set(view).rotateY((float) -Math.toRadians(scene.yaw));
            boolean checkBounds = !camera.cullFrustum.pointInFrustum(a.x, a.y, a.z);
            for (int li = 0; li < scene.layers.size(); li++) {
                if (!scene.shown(li)) continue;
                FxScene.Layer layer = scene.layers.get(li);
                if (layer.rod) continue;
                FxField field = layer.plan.field();
                if (field != null && fields.available()) {
                    if (!field.at(layer.plan.layer().localTime(time))) continue;
                    if (checkBounds && outside(camera.cullFrustum, a, field.bound(az, pixel))) {
                        lastCulled++;
                        continue;
                    }
                    fields.add(field, layer, ax, ay, az, basis, pixel);
                    continue;
                }
                FxFrame frame = layer.worldSample(time, pass);
                if (frame.count() == 0) continue;
                if (checkBounds && outside(camera.cullFrustum, a, frame.bound(layer.margin(frame), az, pixel))) {
                    lastCulled++;
                    continue;
                }
                boolean steady = layer.plan.steady(time);
                retained.add(layer, frame, steady ? -1 : time, ax, ay, az, scene.yaw, steady || scene.clock.paused());
            }
        }
        retained.matches();
        try {
            if (retained.ready()) {
                buffers.endLastBatch();
                reused = lastQuads = retained.draw();
                fields.draw();
                return;
            }
            for (; active < retained.count(); active++) {
                var input = retained.get(active);
                var layer = input.layer;
                if (active == draws.length) draws = Arrays.copyOf(draws, active * 2);
                FxMesh draw = draws[active];
                if (draw == null) draws[active] = draw = new FxMesh();
                var basis = input.yaw == 0 ? view : rotated.set(view).rotateY((float) -Math.toRadians(input.yaw));
                draw.prepare(input.frame, layer, input.x, input.y, input.z, basis, layer.facing, pixel, null);
                int primitives = draw.primitives();
                if (!layer.add) colorBound += primitives;
                if (input.frame.veilOpacity > 0) colorBound++;
                if (layer.add) lightBound += primitives;
                if (layer.glow > 0) lightBound += primitives;
            }
            // Geometry below is in view space; the world pass already applies the inverse camera rotation.
            pose.rotation(camera.orientation);
            if (colorBound > 0) batch(buffers, false);
            if (lightBound > 0) batch(buffers, true);
            retained.finish(quads);
            fields.draw();
            lastQuads = quads;
        } finally {
            retained.release();
            out = null;
            for (int i = 0; i < active; i++) draws[i].release();
        }
    }

    private void batch(MultiBufferSource.BufferSource buffers, boolean light) {
        int bound = light ? lightBound : colorBound;
        RenderType type = light ? FxPipelines.LIGHT : FxPipelines.COLOR;
        // Keep a single batch across scenes so interleaved translucent surfaces remain ordered.
        if (bound > 0 && (light || bound <= FxQuadBatch.SORT_LIMIT) && type.mode() == VertexFormat.Mode.QUADS
                && FxQuadBatch.supports(type.format())
                && (light || RenderSystem.getProjectionType().vertexSorting() == VertexSorting.DISTANCE_TO_ORIGIN)) {
            buffers.endLastBatch();
            staging.beginLive(light ? Math.min(FxQuadBatch.LIMIT, bound) : bound, !light, retained.capturing());
            for (int j = 0; j < active; j++) {
                // Even a full-budget layer (core + halo) fits an empty light upload.
                if (light && staging.wouldOverflow(2 * draws[j].primitives())) staging.draw(type, retained);
                quads += draws[j].emit(staging, light);
            }
            staging.draw(type, retained);
            return;
        }
        out = buffers.getBuffer(type);
        for (int j = 0; j < active; j++) quads += draws[j].emit(emitter, light);
        buffers.endBatch(type);
    }

    private void vertex(float x, float y, float z, float u, float v, int color) {
        pose.transformPosition(x, y, z, position);
        out.addVertex(position.x(), position.y(), position.z()).setUv(u, v).setColor(color);
    }

}
