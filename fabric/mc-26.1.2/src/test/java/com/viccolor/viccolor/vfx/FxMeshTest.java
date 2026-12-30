// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.junit.Test;

public class FxMeshTest {
    private record P(float x, float y) {}
    private static double signed(P a, P b, P c) {
        return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
    }

    private static FxScene scene(FxProject project) {
        return new FxScene(project, new FxClock(project.duration(), 0, 0, false), Vec3.ZERO, false, null);
    }

    @Test public void layeredSurfacesCountOnlyDrawableFacesAndReuseExactSamples() {
        FxProject p = new FxLibrary(java.nio.file.Path.of("test-library")).open("studio:aegis").document().project();
        FxScene a = scene(p), b = scene(p);
        b.shareSamples(a);
        int samples = 0, primitives = 0;
        FxMesh mesh = new FxMesh();
        for (int i = 0; i < a.layers.size(); i++) {
            var layer = a.layers.get(i);
            var sibling = b.layers.get(i);
            FxFrame f = layer.worldSample(64, 2);
            assertSame(f, sibling.worldSample(64, 2));
            assertNotSame(f, sibling.worldSample(65, 2));
            assertNotSame(f, sibling.worldSample(64, 3));
            mesh.prepare(f, layer, 0, 0, -120, new Matrix3f(), false, .002f, null);
            samples += f.count();
            primitives += mesh.primitives();
            assertTrue(mesh.emit((x,y,z,u,v,c) -> {}, false) <= mesh.primitives());
            mesh.release();
        }
        assertTrue(samples * 5 > FxQuadBatch.LIMIT);
        assertTrue(primitives * 7 <= FxQuadBatch.LIMIT);
        assertTrue(primitives * 8 > FxQuadBatch.LIMIT);
    }

    @Test public void subpixelNeonHaloSurvivesAndCullingIncludesLargeOffCenterRings() {
        FxScene a = scene(FxProject.single(FxSpec.of(FxTemplate.RING,
                "radius=2 count=16384 size=0.12 material=neon glow=0.5")));
        FxScene.Layer layer = a.layers.getFirst();
        FxFrame f = layer.sample(1);
        FxMesh mesh = new FxMesh();
        mesh.prepare(f, layer, 0, 0, -8, new Matrix3f(), false, .002f, null);
        assertEquals(f.count(), mesh.emit((x,y,z,u,v,c) -> assertEquals(1, c >>> 24), true));
        var projection = new org.joml.Matrix4f().perspective((float) (Math.PI/2),1,.05f,1024);
        var frustum = new net.minecraft.client.renderer.culling.Frustum(new org.joml.Matrix4f(), projection);
        frustum.prepare(20000000,0,0);
        double r = f.bound(layer.margin(f), 8, .002);
        assertFalse(FxRenderer.outside(frustum, new Vec3(20000009, 0, -8), r));
        assertTrue(FxRenderer.outside(frustum, new Vec3(20000020, 0, -8), r));
        assertTrue(FxRenderer.outside(frustum, new Vec3(20000000, 0, 8), r));
    }

    @Test public void curvedTrailDoesNotFoldAcrossItselfAtTickBoundaries() {
        // Reproduction of an armor stand following an S bend on the dedicated server.
        FxProject project = FxProject.single(FxSpec.of(FxTemplate.TRAIL, "history=1.2s width=.32 spacing=.08 life=10s"));
        FxScene scene = new FxScene(project, new FxClock(project.duration(), 0, 0, false), Vec3.ZERO, false, null);
        FxScene.Layer layer = scene.layers.getFirst();
        TrailPath path = layer.plan.path();
        for (int i = 0; i <= 18; i++) path.record(i, -3 + .3 * i, Math.sin(i * .36) * .9, 0);
        FxMesh mesh = new FxMesh();
        FxFrame frame = layer.sample(21);
        mesh.prepare(frame, layer, 0, 0, -8, new Matrix3f(), false, .002f, null);
        for (boolean light : new boolean[] {true, false}) {
            List<P> points = new ArrayList<>();
            int quads = mesh.emit((x, y, z, u, v, color) -> points.add(new P(x, y)), light);
            assertEquals(frame.count() - 1, quads);
            int folded = 0;
            for (int i = 0; i < points.size(); i += 4) {
                P a = points.get(i), b = points.get(i + 1), c = points.get(i + 2), d = points.get(i + 3);
                if (signed(a,b,c) < -1e-6 || signed(c,d,a) < -1e-6) folded++;
            }
            assertEquals("flipped faces, halo=" + light, 0, folded);
        }
    }
}
