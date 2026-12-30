// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxTemplate.*;
import static org.junit.Assert.*;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class FxPlaybackTest {
    private static FxPlan plan(FxTemplate template, String args) {
        return new FxPlan(FxProject.single(FxSpec.of(template, args)).layers().get(0));
    }

    @Test public void trailPreservesCornersAtDistanceAndBreaksOnTeleport() {
        FxPlan p = plan(TRAIL, "history=12t width=0.15 spacing=0.25");
        TrailPath path = p.path();
        path.record(0, 0, 0, 0);
        path.record(1, 1, 0, 0);
        path.record(2, 1, 0, 1);
        FxFrame f = p.sample(2);
        assertEquals(9, f.count());
        assertEquals(1, f.x[4], 0);
        assertEquals(0, f.z[4], 0);
        assertTrue(f.size[0] < f.size[8]);
        assertTrue(f.alpha[0] < f.alpha[8]);
        assertEquals(.15, f.size[8], 1e-6);
        path.record(3, 1, 0, 1);
        assertEquals(9, p.sample(3).count());
        path.record(4, 500, 0, 10);
        path.record(5, 501, 0, 10);
        f = p.sample(5);
        assertEquals(14, f.count());
        assertEquals(FxFrame.MOVE, f.kind[9]);
        for (int i = 1; i < f.count(); i++) {
            if (f.kind[i] == FxFrame.LINE) assertTrue(Math.abs(f.x[i] - f.x[i - 1]) <= .25);
        }
        for (int i = 6; i <= 17; i++) path.record(i, 501, 0, 10);
        assertEquals(0, p.sample(17).count());
        assertEquals(14, path.count());
    }

    @Test public void checkpointsReproduceTheDistancePhaseAndSyntheticPreviewSeeks() {
        FxPlan p = plan(TRAIL, "history=0.6s spacing=.07");
        FxPlan other = new FxPlan(p.layer());
        TrailPath path = p.path();
        for (int i = 0; i <= 90; i++) path.record(i, .361 * i, .035 * i, 0);
        for (int i = 0; i < path.count(); i++) {
            other.path().checkpoint(path.tick(i), path.x(i), path.y(i), path.z(i), path.phase(i));
        }
        assertEquals(p.sample(90).count(), other.sample(90).count());
        assertArrayEquals(p.sample(90).x, other.sample(90).x, 0);
        path.rehearse(148.45, 200);
        double[] reference = p.sample(148.45).x.clone();
        path.rehearse(3, 200);
        p.sample(3);
        path.rehearse(148.45, 200);
        assertArrayEquals(reference, p.sample(148.45).x, 0);
        assertEquals("budget", assertThrows(FxError.class,
                () -> FxSpec.of(TRAIL, "history=6s spacing=.02")).code());
    }

    @Test public void curvesAreBoundedOrderedAndFoldIntoEquivalentFade() {
        FxCurve curve = new FxCurve(List.of(new FxCurve.Key(0, 1), new FxCurve.Key(34, 1), new FxCurve.Key(40, 0)));
        assertEquals(.5, curve.at(37), 0);
        FxLayer layer = new FxLayer("sparks", 5, FxSpec.of(BURST, ""), Map.of("opacity", curve));
        assertEquals(6, layer.spec().ticks("fade"));
        assertTrue(layer.curves().isEmpty());
        FxPlan p = new FxPlan(layer);
        assertEquals(0, p.sample(4).count());
        assertEquals(.5, p.sample(42).alpha[0], 0);
        assertEquals(0, p.sample(45).count());
        assertThrows(FxError.class, () -> new FxCurve(List.of(new FxCurve.Key(2, 0), new FxCurve.Key(2, 1))));
        assertThrows(FxError.class, () -> new FxLayer("a", 0, FxSpec.of(BURST, "life=1s"), Map.of("opacity", curve)));
        assertThrows(FxError.class, () -> new FxProject("a:b", 7, List.of(layer, layer)));
    }

    @Test public void clockSeparatesPauseSeekResumeLoopAndEnd() {
        FxClock c = new FxClock(40, 100, 0, false);
        assertEquals(0, c.at(99), 0);
        c.pause(110, true);
        assertEquals(10, c.at(150), 0);
        c.seek(151, 37);
        assertEquals(37, c.at(170), 0);
        c.pause(180, false);
        assertEquals(39.5, c.at(182.5), 0);
        assertEquals(40, c.at(183), 0);
        c.loop(183, true);
        assertEquals(3, c.at(186), 0);
        c.pause(187, true);
        c.seek(188, 40);
        assertEquals(40, c.at(189), 0);
        c.resize(189, 20);
        assertEquals(20, c.at(190), 0);
    }

    @Test public void apertureIsVolumetricAnimatedBoundedAndSeeded() {
        FxPlan p = plan(RIFT, "arms=12 count=4096 reveal=5t fade=1s");
        assertEquals(0, p.sample(0).count());
        FxFrame f = p.sample(20);
        assertEquals(p.layer().spec().peak(), f.count());
        assertNotEquals(0, f.z[0], 1e-8);
        int moves = 0, stars = 0;
        for (int i = 0; i < f.count(); i++) {
            if (f.kind[i] == FxFrame.MOVE) moves++;
            if (f.kind[i] == FxFrame.POINT) stars++;
            assertTrue(Double.isFinite(f.x[i] + f.y[i] + f.z[i] + f.size[i] + f.alpha[i]));
        }
        assertEquals(12 * RiftMesh.STRANDS + RiftMesh.RINGS, moves);
        assertEquals(4096, stars);
        double[] reference = f.x.clone();
        assertNotEquals(reference[0], p.sample(36).x[0], 1e-8);
        assertArrayEquals(reference, p.sample(20).x, 0);
        assertNotEquals(reference[0], plan(RIFT, "arms=12 seed=8").sample(20).x[0], 1e-8);
        assertEquals(0, p.sample(160).count());
        assertEquals(0, plan(RIFT, "depth=0").sample(20).z[123], 0);
        assertTrue(plan(RIFT, "quality=half").sample(20).count() < plan(RIFT, "").sample(20).count());
    }
}
