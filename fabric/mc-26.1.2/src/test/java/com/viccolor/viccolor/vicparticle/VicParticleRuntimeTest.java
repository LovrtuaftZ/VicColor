// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import static org.junit.Assert.*;

import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages.VicParticleShapeSpawnMessage;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages.VicParticleSingleSpawnMessage;
import com.viccolor.viccolor.vicparticle.command.*;
import com.viccolor.viccolor.vicparticle.cpu.*;
import com.viccolor.viccolor.vicparticle.gpu.*;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.IntStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Uses Minecraft's registries and real spawn/quad code. No window, server or player save is needed. */
public class VicParticleRuntimeTest extends VicParticleTestSupport {
    private static List<ShapeParticleGroup> groups;
    private static VicParticleLifecycleBuckets<SingleParticle> singles;
    private static final String CIRCLE = "orbit circle minecraft:end_rod ~10 ~64 ~100 ";

    private static Field field(Class<?> type, String name) throws Exception {
        Field result = type.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void prepareClient() throws Exception {
        var loader = FabricLoader.getInstance();
        var setGameDir = loader.getClass().getDeclaredMethod("setGameDir", Path.class);
        setGameDir.setAccessible(true);
        setGameDir.invoke(loader, Path.of("isolated").toAbsolutePath());
        field(VicGpuComputeConfig.class, "enableEffectLod").setBoolean(null, false);
        field(VicGpuComputeConfig.class, "enableCompute").setBoolean(null, false);
        Map<SimpleParticleType, VicGpuParticleSpriteBinding> sprites =
                (Map<SimpleParticleType, VicGpuParticleSpriteBinding>) field(VicGpuParticleSpriteRegistry.class, "CACHE").get(null);
        sprites.put(ParticleTypes.END_ROD, VicGpuParticleSpriteBinding.defaultFallback());
        groups = (List<ShapeParticleGroup>) field(VicParticleManager.class, "groups").get(null);
        singles = (VicParticleLifecycleBuckets<SingleParticle>) field(VicParticleManager.class, "singleBuckets").get(null);
    }

    static void cacheBudget(int mib) throws Exception {
        var config = new Properties();
        config.setProperty("static_shape_cache_mib", Integer.toString(mib));
        var read = VicParticleCpuConfig.class.getDeclaredMethod("applyProperties", Properties.class);
        read.setAccessible(true);
        read.invoke(null, config);
    }

    @After
    public void clean() throws Exception {
        singles.clear(VicParticleObjectPools::releaseSingle);
        disposeGroups();
        VicParticleRenderPack.clear();
        cacheBudget(32);
        VicParticleCpuConfig.setMinParallelThreshold(256);
    }

    /** Replace the packet's identifier with the local sprite type, as the network handler does. */
    static void spawn(Record packet, Class<?> message, String method, Map<String, Object> override)
            throws Exception {
        var fields = packet.getClass().getRecordComponents();
        Object[] args = new Object[fields.length];
        args[0] = ParticleTypes.END_ROD;
        var messageFields = message.getRecordComponents();
        for (int i = 1; i < fields.length; i++) {
            String name = fields[i].getName();
            assertEquals(name, messageFields[i].getName());
            args[i] = override.getOrDefault(name, fields[i].getAccessor().invoke(packet));
        }
        var spawn = VicParticleManager.class.getDeclaredMethod(method, message);
        spawn.setAccessible(true);
        spawn.invoke(null, message.getConstructors()[0].newInstance(args));
    }

    private static ShapeParticleGroup shape(String command, Map<String, Object> overrides) throws Exception {
        var packet = compile(VicParticleAssetDefinitions.ORBIT_CIRCLE, parse(command));
        spawn(packet, VicParticleShapeSpawnMessage.class, "spawnShapeLocked", overrides);
        return groups.getLast();
    }

    private static void single() throws Exception {
        var packet = compile(VicParticleAssetDefinitions.EMITTER_LINEAR, parse(
                "emitter linear minecraft:end_rod ~10 ~64 ~100 1|0|0|1 1 0 0 10 0 0 0 1 0 0"));
        spawn(packet, VicParticleSingleSpawnMessage.class, "spawnSingleLocked", Map.of());
    }

    static void disposeGroups() {
        for (var group : groups) group.dispose();
        groups.clear();
    }

    static void tick() {
        VicParticleGlobalTickScheduler.tickSinglesAndGroups(singles, VicParticleObjectPools::releaseSingle,
                groups, new ArrayList<>(), new ArrayList<>());
    }

    @Test
    public void revealAndFadeCoverBothEndpoints() {
        for (int size : List.of(1, 2, 7, 64, 257)) {
            double feather = 1d / size;
            for (int i = 0; i < size; i++) {
                double path = (double) i / size;
                double mirror = (double) (size - i - 1) / size;
                for (int duration : List.of(10, -10)) {
                    assertEquals(0, VicParticleShapeDraw.startReveal(path, 0, duration, feather), 0);
                    assertEquals(1, VicParticleShapeDraw.startReveal(path, 10, duration, feather), 0);
                    assertEquals(1, VicParticleShapeDraw.endReveal(path, 20, 30, duration, feather), 0);
                    assertEquals(0, VicParticleShapeDraw.endReveal(path, 30, 30, duration, feather), 0);
                }
                for (int t = 1; t < 10; t++) {
                    assertEquals(VicParticleShapeDraw.startReveal(path, t, 10, feather),
                            VicParticleShapeDraw.startReveal(mirror, t, -10, feather), 1e-10);
                }
            }
        }
    }

    @Test
    public void newGroupsHaveCorrectPositionColorScaleAndAge() throws Exception {
        var group = shape(CIRCLE + "0.25|0.5|0.75|1|1|1|1|0.5 1 0 0 12 1 64 xy",
                Map.of("exprSpatialScale", "2", "exprWholeOffsetY", "3+groupT"));
        for (var p : group.particlesView()) {
            var v = p.instance;
            assertEquals(v.x, v.xo, 0);
            assertEquals(v.y, v.yo, 0);
            assertEquals(v.z, v.zo, 0);
            assertEquals(0, v.age);
            assertEquals(0.25f, v.r, 0);
            assertEquals(0.5f, v.g, 0);
            assertEquals(0.75f, v.b, 0);
            assertEquals(0.5f, v.a, 0);
            assertEquals(2 * p.baseQuadSize, v.quadSize, 0);
        }
        assertEquals(67, group.particlesView().getFirst().instance.y, 1e-8);
        tick();
        assertEquals(68, group.particlesView().getFirst().instance.y, 1e-8);
    }

    static int extract(float partialTick) throws Exception {
        return extract(new QuadParticleRenderState(), partialTick);
    }

    static int extract(QuadParticleRenderState quads, float partialTick) throws Exception {
        var method = VicGpuParticleRenderer.class.getDeclaredMethod("extractLiveBillboards",
                QuadParticleRenderState.class, Minecraft.class, Camera.class, float.class);
        method.setAccessible(true);
        int submitted = (Integer) method.invoke(null, quads, null, new Camera(), partialTick);
        assertEquals(submitted, field(QuadParticleRenderState.class, "particleCount").getInt(quads));
        assertEquals(submitted, VicGpuPerformanceMonitor.lastBillboardCount());
        return submitted;
    }

    @Test
    public void laterParticleOfSameTypeDrawsOncePerFrame() throws Exception {
        single();
        var first = singles.get(0).instance();
        assertEquals(first.x, first.xo, 0);
        assertEquals(0, first.g, 0);
        tick();
        assertEquals(10.25, first.renderX(0.25f), 1e-8);
        VicParticleRenderPack.buildAfterTick(VicParticleManager.worldTick());
        single();
        assertTrue(VicGpuRenderRouting.usesQuadState());
        assertFalse(VicGpuComputeConfig.enableWorkerRenderPack());
        for (float delta : new float[] {0, 0.25f, 0.5f, 1}) assertEquals(2, extract(delta));
        for (int t = 0; t < 9; t++) tick();
        assertEquals(1, extract(0.5f));
        tick();
        assertEquals(0, extract(0.5f));
        assertEquals(0, singles.size());
    }

    @Test
    public void mixedParallelRangesUpdateEachPointOnceAndExpire() throws Exception {
        single();
        for (int n : List.of(7, 64, 96, 330, 99)) {
            shape(CIRCLE + "default 1 0 0 12 1 " + n + " xy", Map.of());
        }
        assertEquals(597, extract(0));
        assertEquals(597, VicGpuPerformanceMonitor.lastScannedCount());
        groups.getFirst().particlesView().getFirst().instance.remove();
        for (int t = 1; t <= 11; t++) {
            tick();
            for (var group : groups) {
                assertEquals(t, group.groupT);
                for (var p : group.particlesView()) assertEquals(t, p.instance.age);
            }
            assertEquals(t < 10 ? 596 : 595, extract(0.5f));
        }
        tick();
        assertTrue(groups.isEmpty());
        assertEquals(0, extract(0));
    }

    @Test
    public void dynamicAndOversizeInputsNeverUseStaticCoordinates() throws Exception {
        for (String expr : List.of("groupT", "worldTick", "shapeX", "unknown(x)", "localT", "drawProgress")) {
            assertFalse(expr, VicParticleCompiledFormula.compileMotion(expr).isSampleInvariant());
        }
        cacheBudget(1);
        var group = shape("orbit circle", Map.of());
        assertEquals(64L * 3 * Double.BYTES, group.cachedCoordinateBytes());
        assertFalse(VicParticleManager.canCacheShape((1 << 20) / 24));
        assertTrue(VicParticleManager.canCacheShape((1 << 20) / 24 - 64));
        var changing = shape("orbit circle", Map.of("exprShapeX", "groupT+sampleIndex"));
        assertEquals(0, changing.cachedCoordinateBytes());
        changing.particlesView().getFirst().instance.remove();
        tick();
        assertEquals(2, changing.particlesView().getFirst().instance.x, 0);
        cacheBudget(0);
        assertEquals(0, shape("orbit circle", Map.of()).cachedCoordinateBytes());
        int count = groups.size();
        shape("orbit circle", Map.of("sampleRate", 2_000_001));
        assertEquals(count, groups.size());
        cacheBudget(1234);
        assertEquals(256L << 20, VicParticleCpuConfig.shapeCacheBytes());
    }

    @Test
    public void expressionBindingsStayLocalAcrossThreads() {
        var formula = VicParticleCompiledFormula.compileMotion("sampleIndex+groupT*2+sin(t_sample)");
        IntStream.range(0, 5000).parallel().forEach(index -> {
            var b = new VicParticleBindings();
            b.sampleIndex = index;
            b.groupT = 5000 - index;
            b.t_sample = index / 10d;
            assertEquals(10000 - index + Math.sin(b.t_sample), formula.evalMotion(b), 1e-9);
        });
        assertEquals(0, VicParticleCompiledFormula.compileMotion("1/0").evalMotion(new VicParticleBindings()), 0);
        assertEquals(1, VicParticleCompiledFormula.compileColor("sqrt(-1)").evalColorChannel(new VicParticleBindings()), 0);
    }

    @Test
    public void allShapeTrajectoriesMatchWithCacheDisabled() throws Exception {
        assertArrayEquals(trajectories(32), trajectories(0));
    }

    private static byte[] trajectories(int budget) throws Exception {
        cacheBudget(budget);
        var hash = MessageDigest.getInstance("SHA-256");
        int snapshots = 0;
        try (var out = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), hash))) {
            for (var category : VicParticleAssetCategory.values()) {
                for (var style : VicParticleAssetDefinitions.substylesOf(category)) {
                    if (style.kind() != VicParticleAssetKind.SHAPE) continue;
                    String defaults = style.category().id() + " " + style.id();
                    String tuned = fullExample(style, "pathProgress|0.5|1|1|1|1|1|1-groupT/100 1.4 12 28 60")
                            .replace("~ ~1 ~", "~55 ~76 ~-200");
                    for (String command : List.of(defaults, tuned)) {
                        spawn(compile(style, parse(command)), VicParticleShapeSpawnMessage.class, "spawnShapeLocked", Map.of());
                        snapshots += trace(groups.getLast(), out);
                    }
                }
            }
            snapshots += trace(shape("orbit circle", Map.of(
                    "exprShapeX", "cos(t_sample+groupT*0.05)", "exprShapeY", "sin(t_sample+groupT*0.05)",
                    "exprShapeZ", "groupT/10")), out);
        }
        assertEquals(264696, snapshots);
        return hash.digest();
    }

    private static int trace(ShapeParticleGroup group, DataOutputStream out) throws Exception {
        int count = 0;
        for (int t = 0; t <= 40; t++) {
            if (t > 0) tick();
            assertEquals(t, group.groupT);
            for (var p : group.particlesView()) {
                var v = p.instance;
                out.writeInt(p.sampleIndex);
                out.writeDouble(v.x);
                out.writeDouble(v.y);
                out.writeDouble(v.z);
                out.writeDouble(v.xo);
                out.writeDouble(v.yo);
                out.writeDouble(v.zo);
                out.writeFloat(v.r);
                out.writeFloat(v.g);
                out.writeFloat(v.b);
                out.writeFloat(v.a);
                out.writeFloat(v.quadSize);
                out.writeBoolean(v.alive);
                out.writeInt(v.age);
                count++;
            }
        }
        group.dispose();
        groups.clear();
        return count;
    }
}
