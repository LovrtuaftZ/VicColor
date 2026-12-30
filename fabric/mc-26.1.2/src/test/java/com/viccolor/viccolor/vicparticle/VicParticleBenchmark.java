// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import static com.viccolor.viccolor.vicparticle.VicParticleRuntimeTest.*;
import static org.junit.Assert.*;

import com.sun.management.ThreadMXBean;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages.VicParticleShapeSpawnMessage;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetDefinitions;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleCpuConfig;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.junit.Test;

/** Run the particleBenchmark task on an idle machine. Timing thresholds are not CI assertions. */
public final class VicParticleBenchmark extends VicParticleTestSupport {
    private final ThreadMXBean memory = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private final List<String> samples = new ArrayList<>(List.of("phase\tpoints\ti\tms\tmeanBytes"));

    private static Record circle(int points) throws Exception {
        return compile(VicParticleAssetDefinitions.ORBIT_CIRCLE, parse(
                "orbit circle minecraft:end_rod ~ ~1 ~ default 1 0 0 600000 2 " + points + " xy"));
    }

    @Test
    public void measure() throws Exception {
        prepareClient();
        int mib = Integer.getInteger("viccolor.benchmark.cacheMiB", 32);
        assertTrue("vicShapeCacheMiB must be in [0, 256]", mib >= 0 && mib <= 256);
        cacheBudget(mib);
        VicParticleCpuConfig.setMinParallelThreshold(256);
        if (memory != null && memory.isThreadAllocatedMemorySupported()) {
            memory.setThreadAllocatedMemoryEnabled(true);
        }
        System.out.println("VicColor benchmark, cache MiB " + mib + ", parallel threshold 256");
        Record packet = circle(12_000);
        try {
            createGroups(packet, "first", 1);
            createGroups(packet, null, 15);
            createGroups(packet, "spawn", 30);
            updateGroups(packet, 12_000, false);
            updateGroups(circle(2_048), 2_048, true);
            Files.write(Path.of("particles-" + mib + "MiB.tsv"), samples);
        } finally {
            new VicParticleRuntimeTest().clean();
        }
    }

    private void createGroups(Record packet, String phase, int count) throws Exception {
        long[] elapsed = new long[count];
        long bytes = 0;
        for (int index = 0; index < count; index++) {
            long before = allocated();
            long start = System.nanoTime();
            spawn(packet, VicParticleShapeSpawnMessage.class, "spawnShapeLocked", Map.of());
            elapsed[index] = System.nanoTime() - start;
            bytes += allocated() - before;
            assertEquals(12_000, VicParticleManager.groupsView().getLast().liveParticleCount());
            disposeGroups();
        }
        if (phase != null) report(phase, 12_000, elapsed, bytes);
    }

    private void updateGroups(Record packet, int points, boolean dynamic) throws Exception {
        String phase = dynamic ? "dynamic" : "static";
        var expressions = dynamic ? Map.<String, Object>of(
                "exprShapeX", "2*cos(t_sample+groupT*0.05)",
                "exprShapeY", "2*sin(t_sample+groupT*0.05)") : Map.<String, Object>of();
        spawn(packet, VicParticleShapeSpawnMessage.class, "spawnShapeLocked", expressions);
        var group = VicParticleManager.groupsView().getLast();
        assertEquals(!dynamic && VicParticleCpuConfig.shapeCacheBytes() > 0, group.cachedCoordinateBytes() > 0);
        var first = group.particlesView().getFirst().instance;
        double initialX = first.x;
        for (int i = 0; i < 45; i++) tick();
        long[] elapsed = new long[100];
        long before = allocated();
        for (int i = 0; i < elapsed.length; i++) {
            long t = System.nanoTime();
            tick();
            elapsed[i] = System.nanoTime() - t;
        }
        report(phase, points, elapsed, allocated() - before);
        assertEquals(points, group.liveParticleCount());
        assertEquals(145, group.groupT);
        assertEquals(dynamic, Math.abs(initialX - first.x) > 1e-6);

        // A real QuadParticleRenderState with a fallback sprite. No window, driver or FPS limiter.
        var quads = new QuadParticleRenderState();
        for (int i = 0; i < 20; i++) {
            assertEquals(points, extract(quads, 0.5f));
            quads.clear();
        }
        before = allocated();
        for (int i = 0; i < elapsed.length; i++) {
            long t = System.nanoTime();
            int submitted = extract(quads, 0.5f);
            quads.clear();
            elapsed[i] = System.nanoTime() - t;
            assertEquals(points, submitted);
        }
        report(phase + "-quad", points, elapsed, allocated() - before);
        disposeGroups();
    }

    private long allocated() {
        return memory != null && memory.isThreadAllocatedMemorySupported()
                ? memory.getTotalThreadAllocatedBytes() : -1;
    }

    private void report(String phase, int n, long[] nanos, long bytes) {
        long mean = allocated() < 0 ? -1 : bytes / nanos.length;
        for (int i = 0; i < nanos.length; i++) {
            samples.add(phase + "\t" + n + "\t" + i + "\t" + nanos[i] / 1e6 + "\t" + mean);
        }
        Arrays.sort(nanos);
        System.out.printf(Locale.ROOT, "VicColor %s n=%d points=%d p50=%.4f ms p95=%.4f ms meanBytes=%d%n",
                phase, nanos.length, n, nanos[(nanos.length - 1) / 2] / 1e6,
                nanos[(int) Math.ceil(nanos.length * 0.95) - 1] / 1e6, mean);
    }
}
