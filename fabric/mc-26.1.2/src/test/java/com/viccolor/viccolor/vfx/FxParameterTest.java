// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.junit.Test;

/** Exercise every public control against the actual render stream, including alpha and texture coordinates. */
public class FxParameterTest {
    private static String alternate(FxParam field) {
        return switch (field.key()) {
            case "color", "accent", "tail", "aura" -> "#FE9933B2";
            case "runes" -> "24";
            case "copies" -> "2";
            case "layout" -> "grid";
            case "stagger" -> "3t";
            case "streak" -> "8t";
            case "life" -> "1s";
            case "count" -> "97";
            case "speed" -> "4.75";
            case "seed" -> "-24";
            case "fade" -> "0.5s";
            case "reveal" -> "1s";
            case "direction" -> "reverse";
            case "rate" -> "7";
            case "emit" -> "1.5s";
            case "angle" -> "30";
            case "spacing" -> "0.31";
            case "history" -> ".25s";
            case "arms" -> "4";
            case "spin" -> "-10";
            case "gravity" -> "-2";
            case "radius" -> "1.25";
            case "size", "width", "taper", "opacity", "glow", "turns", "depth", "veil" -> ".43";
            case "plane", "space", "quality", "material", "texture", "blend", "shape" -> field.choices().get(1);
            case "lobes", "strands", "forks", "beads" -> "5";
            case "twist" -> "4";
            case "spread", "pulse", "bend", "noise", "reach", "flow" -> "1.21";
            case "refresh" -> "7t";
            default -> throw new AssertionError("Provide a test for " + field.key());
        };
    }

    private static final class Signature implements FxMesh.Sink {
        long state = 1;
        void add(int value) { state = 37 * state + value; }
        public void vertex(float x, float y, float z, float u, float v, int color) {
            assertTrue(Float.isFinite(x + y + z + u + v));
            add(Float.floatToIntBits(x)); add(Float.floatToIntBits(y)); add(Float.floatToIntBits(z));
            add(Float.floatToIntBits(u)); add(Float.floatToIntBits(v)); add(color);
        }
    }

    private static long render(FxSpec spec) {
        FxProject project = FxProject.single(spec);
        var scene = new FxScene(project, new FxClock(project.duration(), 0, 0, true), Vec3.ZERO, true, null);
        var layer = scene.layers.getFirst();
        Signature sink = new Signature();
        FxMesh mesh = new FxMesh();
        Matrix3f basis = new Matrix3f().rotationXYZ(.1f, .2f, -.3f);
        sink.add(layer.rod ? 1 : 0);
        for (double t : new double[] {0, 7.5, 19, 29, 37, 59.5, 60, 76, 96, 157, 237, 297}) {
            FxFrame f = layer.sample(t);
            assertTrue(f.count() <= project.peak());
            if (f.count() == 0) { sink.add(0); continue; }
            mesh.prepare(f, layer, 0, 0, -32, basis, layer.facing, .0015f, null);
            sink.add(mesh.emit(sink, false));
            sink.add(mesh.emit(sink, true));
            mesh.release();
        }
        return sink.state;
    }

    @Test public void changingEachEnabledFieldAffectsRenderingOrTheAuthoritativeBinding() {
        for (FxTemplate t : FxTemplate.values()) {
            for (FxParam field : t.fields().values()) {
                String name = t.id() + "." + field.key();
                Map<String, String> options = new HashMap<>();
                if (FxFormation.OPTIONS.contains(field.key()) && t != FxTemplate.TRAIL) {
                    if (t == FxTemplate.RIFT) options.put("veil", "0");
                    if (!field.key().equals("copies")) options.put("copies","3");
                }
                if (field.key().equals("direction")) options.put("reveal", "1s");
                if (field.key().equals("tail")) options.put("streak", "8t");
                if (field.key().equals("space") && t == FxTemplate.RIFT) options.put("plane", "xy");
                FxSpec before = FxSpec.of(t, options, 7);
                if (field.kind() == FxParam.Kind.TARGET) {
                    // Synthetic local rehearsals must be independent of real entity positions and permissions.
                    FxSpec target = FxSpec.of(t, "target=@p");
                    assertNotEquals(before.get("target"), target.get("target"));
                    assertEquals(render(before), render(target));
                    assertTrue(target.command().endsWith("target=@p"));
                    continue;
                }
                options.put(field.key(), alternate(field));
                FxSpec after = FxSpec.of(t, options, 7);
                assertNotEquals(name, render(before), render(after));
                String cmd = after.command();
                String args = cmd.substring(("/particlevic play " + t.id()).length()).trim();
                assertEquals(name, after, FxSpec.of(t, args));
                assertEquals(name, after, FxDocument.read(new FxDocument(FxProject.single(after)).canonical())
                        .project().layers().getFirst().spec());
            }
        }
    }

    @Test public void sliderTravelHonorsTheBoundsAndKeepsExactEntryIndependentOfZoom() {
        for (FxTemplate type : FxTemplate.values()) for (var p : type.fields().values()) {
            if (!p.numeric() || p.key().equals("seed")) continue;
            for (double ratio : new double[] {0, .02, .25, .7, 1}) {
                double value = FxInspector.sliderValue(p, ratio);
                assertTrue(p.key(), value >= p.min() - 1e-9 && value <= p.max() + 1e-9);
                assertEquals(p.key(), ratio, FxInspector.sliderRatio(p, value), 1e-7);
            }
        }
    }
}
