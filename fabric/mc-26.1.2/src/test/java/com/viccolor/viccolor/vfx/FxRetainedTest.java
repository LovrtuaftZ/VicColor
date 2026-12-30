// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.nio.file.Path;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.Test;

public class FxRetainedTest {
    private final FxProject project = new FxLibrary(Path.of("test-library")).open("studio:aegis").document().project();
    private final FxScene scene = new FxScene(project, new FxClock(300, 0, 44, true), Vec3.ZERO, false, null);
    private final FxRetained cache = new FxRetained();
    private final Quaternionf camera = new Quaternionf();

    private boolean check(double time, boolean paused, float scale, double x, int... order) {
        cache.begin(camera, scale);
        for (int layer : order) {
            var l = scene.layers.get(layer);
            cache.add(l, l.sample(time), time, x, 0, -23, 0, paused);
        }
        boolean match = cache.matches();
        cache.release();
        return match;
    }

    @Test public void onlyIdenticalConsecutiveViewsCanReuseDrawingData() {
        assertFalse(check(42,true, .001f, 0, 0,1));
        assertTrue(check(42,true, .001f, 0, 0,1));
        assertFalse(check(43,true, .001f, 0, 0,1));
        assertFalse(check(43,true, .001f, .0000001, 0,1));
        assertTrue(check(43,true, .001f, .0000001, 0,1));
        camera.rotateX(.01f);
        assertFalse(check(43,true, .001f, .0000001, 0,1));
        assertFalse(check(43,true, .002f, .0000001, 0,1));
        assertFalse(check(43,true, .002f, .0000001, 1,0));
        assertFalse(check(43,true, .002f, .0000001, 1));
        assertTrue(check(43,true, .002f, .0000001, 1));
        cache.clear();
        assertFalse(check(43,true, .002f, .0000001, 1));
        assertFalse(check(43,false, .002f, .0000001, 1));
        assertFalse(check(43,true, .002f, .0000001, 1));
        assertTrue(check(43,true, .002f, .0000001, 1));
        assertFalse(check(43,true, .002f, .0000001));
        assertFalse(check(43,true, .002f, .0000001, 1));
    }
}
