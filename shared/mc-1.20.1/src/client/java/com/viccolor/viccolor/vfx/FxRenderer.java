// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteBinding;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import java.util.Arrays;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.FrustumIntersection;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.opengl.GL32C.*;

/** World and late compositing paths use identical view-space data on both loaders. */
public final class FxRenderer {
    private static final FxRenderer INSTANCE = new FxRenderer();
    private static final FxFieldPass FIELDS = new FxFieldPass();
    private static final FxGpuBatch COLOR = new FxGpuBatch(true);
    private static final FxGpuBatch LIGHT = new FxGpuBatch(false);
    private static final FxGpuBatch RODS = new FxGpuBatch(true);
    private static final FxMesh MESH = new FxMesh();
    private static boolean atlasReady, failed, deferred;
    private static int program, projectionLoc, lastQuads, lastCulled, reused, lastRods;
    private static long serial;
    static boolean stageLighting;

    private final Matrix4f projection = new Matrix4f(), previous = new Matrix4f();
    private final Matrix3f view = new Matrix3f(), rotated = new Matrix3f(), prevView = new Matrix3f();
    private final FrustumIntersection frustum = new FrustumIntersection();
    private Vec3 camera;
    private double tick;
    private float pixel, prevPixel;
    private int size;
    private Draw[] draws = new Draw[32];
    private boolean reuse;
    private VicGpuParticleSpriteBinding sprite;

    private static final class Draw {
        FxScene.Layer layer;
        FxFrame frame;
        double time, x, y, z;
        float yaw;
    }

    private FxRenderer() {}

    static void ready() {
        if (!atlasReady) {
            FxAtlas.create(Minecraft.getInstance());
            atlasReady = true;
        }
    }

    static boolean fieldSupported() { return FxFieldPass.available(); }
    public static int submittedFieldPoints() { return FIELDS.points; }
    public static int submittedFieldDraws() { return FIELDS.draws; }
    public static int submittedQuads() { return lastQuads; }
    public static int culledLayers() { return lastCulled; }
    public static int submittedRods() { return lastRods; }
    public static int reusedQuads() { return reused; }

    static FxMesh.Sprite rodSprite() {
        var b = VicGpuParticleSpriteRegistry.resolve(Minecraft.getInstance(), ParticleTypes.END_ROD);
        return new FxMesh.Sprite(b.u0(), b.v0(), b.u1(), b.v1());
    }

    static void clearCache() {
        RenderSystem.assertOnRenderThread();
        if (program != 0) glDeleteProgram(program);
        program = lastQuads = lastRods = reused = lastCulled = 0;
        failed = deferred = false;
        FIELDS.clear();
        COLOR.clear();
        RODS.clear();
        LIGHT.clear();
        INSTANCE.sprite = null;
        INSTANCE.camera = null;
        INSTANCE.size = 0;
        Arrays.fill(INSTANCE.draws,null);
    }

    public static void world(Camera camera, Matrix4f modelView, Matrix4f projection, float partial) {
        FIELDS.begin();
        lastCulled = lastQuads = lastRods = reused = 0;
        deferred = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || failed || FxClient.scenes().length == 0) {
            INSTANCE.discard();
            return;
        }
        FxRenderer r = INSTANCE;
        // 1.20.1's Camera looks down local +Z. GameRenderer applies an extra
        // half-turn around Y. Use its actual view basis before near-plane tests
        // so the CPU mesh and the instanced shader both see forward as -Z.
        r.view.set(modelView);
        r.projection.set(projection).translate(modelView.m30(), modelView.m31(), modelView.m32());
        r.frustum.set(r.projection);
        r.camera = camera.getPosition();
        r.tick = mc.level.getGameTime() + (double)partial;
        r.pixel = 2.3f / (Math.abs(projection.m11()) * mc.getWindow().getHeight());
        deferred = stageLighting;
        if (!deferred) r.render();
    }

    public static void afterWorld() {
        if (!deferred) return;
        deferred = false;
        INSTANCE.render();
    }

    private void discard() {
        for (int i=0; i<size; i++) {
            draws[i].layer = null;
            draws[i].frame = null;
        }
        size = 0;
    }

    private void render() {
        long start = FxFrameLog.timer();
        try {
            ready();
            gather();
            try (var ignored = new FxGl(false)) {
                if (size > 0) {
                    if (reuse) reused = COLOR.count() + LIGHT.count() + RODS.count();
                    else upload();
                    submit();
                }
                FIELDS.draw(projection);
            }
            FxFrameLog.workload(FIELDS.points, FIELDS.draws, lastCulled, lastQuads, reused);
        } catch (RuntimeException e) {
            failed = true;
            LogUtils.getLogger().error("VicColor world rendering disabled until the next level", e);
        } finally {
            MESH.release();
            FxFrameLog.add(start, true);
        }
    }

    private void gather() {
        long pass = ++serial;
        int prior = size;
        size = 0;
        reuse = prior > 0 && prevView.equals(view) && previous.equals(projection) && prevPixel == pixel;
        previous.set(projection);
        prevView.set(view);
        prevPixel = pixel;
        for (var scene : FxClient.scenes()) {
            if (!scene.inWorld) continue;
            Vec3 v = scene.anchor.subtract(camera);
            double x = view.m00*v.x + view.m10*v.y + view.m20*v.z;
            double y = view.m01*v.x + view.m11*v.y + view.m21*v.z;
            double z = view.m02*v.x + view.m12*v.y + view.m22*v.z;
            double time = scene.time(tick);
            for (int i = 0; i < scene.layers.size(); i++) {
                if (!scene.shown(i)) continue;
                FxScene.Layer layer = scene.layers.get(i);
                FxField field = layer.plan.field();
                if (field != null && fieldSupported()) {
                    if (!field.at(layer.plan.layer().localTime(time))) continue;
                    if (culled(x,y,z,field.bound(z,pixel))) continue;
                    FIELDS.add(field,layer,x,y,z,basis(scene.yaw),pixel);
                    continue;
                }
                FxFrame f = layer.worldSample(time,pass);
                if (f.count()==0 || culled(x,y,z,f.bound(layer.margin(f),z,pixel))) continue;
                if (size == draws.length) draws = Arrays.copyOf(draws,2*size);
                Draw d = draws[size];
                if (d == null) draws[size] = d = new Draw();
                size++;
                boolean steady = layer.plan.steady(time);
                double stamp = steady ? -1 : time;
                reuse &= (steady || scene.clock.paused()) && layer.plan.path() == null
                        && d.layer == layer && d.time == stamp && d.yaw == scene.yaw
                        && x == d.x && y == d.y && z == d.z && f == d.frame;
                d.x = x; d.y = y; d.z = z; d.frame = f;
                d.layer = layer; d.time = stamp; d.yaw = scene.yaw;
                if (layer.rod) {
                    var current = VicGpuParticleSpriteRegistry.resolve(Minecraft.getInstance(), ParticleTypes.END_ROD);
                    reuse &= sprite == current;
                    sprite = current;
                }
            }
        }
        reuse &= size == prior;
        for (int i=size; i<prior; i++) {
            draws[i].layer = null;
            draws[i].frame = null;
        }
    }

    private boolean culled(double x, double y, double z, double r) {
        if (!Double.isFinite(r) || frustum.testSphere((float)x,(float)y,(float)z,(float)r)) return false;
        lastCulled++;
        return true;
    }

    private Matrix3f basis(float yaw) {
        return yaw == 0 ? view : rotated.set(view).rotateY((float)-Math.toRadians(yaw));
    }

    private void upload() {
        RODS.begin();
        COLOR.begin();
        LIGHT.begin();
        for (int i=0; i<size; i++) {
            Draw d = draws[i];
            var l = d.layer;
            MESH.prepare(d.frame,l,d.x,d.y,d.z,basis(d.yaw),l.facing,pixel,l.rod ? rodSprite() : null);
            MESH.emit(l.rod ? RODS : COLOR, false);
            if (l.glow > 0 || l.add) MESH.emit(LIGHT,true);
        }
    }

    private void submit() {
        var textures = Minecraft.getInstance().getTextureManager();
        if (program == 0) {
            program = FxGl.link("studio_mesh");
            projectionLoc = glGetUniformLocation(program,"Projection");
        }
        glUseProgram(program);
        try (var stack = MemoryStack.stackPush()) {
            glUniformMatrix4fv(projectionLoc,false,projection.get(stack.mallocFloat(16)));
        }
        int atlas = textures.getTexture(FxAtlas.ID).getId();
        if (RODS.count() > 0) RODS.draw(program,textures.getTexture(TextureAtlas.LOCATION_PARTICLES).getId(),false);
        COLOR.draw(program,atlas,false);
        LIGHT.draw(program,atlas,true);
        lastRods = RODS.count();
        lastQuads = COLOR.count()+LIGHT.count()+lastRods;
    }
}
