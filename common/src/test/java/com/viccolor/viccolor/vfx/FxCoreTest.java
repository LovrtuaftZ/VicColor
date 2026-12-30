// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxTemplate.*;
import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class FxCoreTest {
    private static FxPlan plan(FxTemplate template, String values) {
        return new FxPlan(FxProject.single(FxSpec.of(template, values)).layers().get(0));
    }

    @Test public void parsingNormalizesAcrossLocalesAndDoesNotGuessTimes() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("ring", RING.id());
            FxSpec a = FxSpec.of(BURST, "seed=07 color=#74d9ffff life=40t fade=.30s speed=3.0");
            FxSpec b = FxSpec.of(BURST, "speed=3 life=2s color=#74D9FF fade=6t");
            assertEquals(b, a);
            assertEquals("/particlevic play burst fade=0.3s", a.command());
            assertEquals("1t", error(BURST, "life=.023s").details().get(0));
            assertEquals("2t", error(BURST, "life=.075s").details().get(0));
            assertEquals("unit", error(BURST, "life=2").code());
            assertEquals("2s", error(BURST, "life=2s fade=3s").details().get(0));
            assertEquals("number", error(BURST, "speed=NaN").code());
            assertEquals("range", error(BURST, "gravity=-100").code());
            assertEquals("color", error(RING, "color=#GGGGGG").code());
            assertEquals(0x40123456, FxParam.argb("#12345640"));
            assertEquals("condition", error(RING, "direction=reverse").code());
            assertEquals("condition", error(RING, "material=rod glow=1").code());
            assertEquals("condition", error(FOUNTAIN, "angle=0 seed=5").code());
            assertEquals("integer", error(RIFT, "arms=4.5").code());
        } finally { Locale.setDefault(original); }
    }

    private static FxError error(FxTemplate t, String input) {
        return assertThrows(input, FxError.class, () -> FxSpec.of(t, input));
    }

    @Test public void tokenOriginsAndQuotedSelectorsAreLossless() {
        String target = "@e[name=\"维克 测试\",limit=1]";
        String line = "target=" + FxOptions.quote(target) + " history=12t";
        assertEquals(target, FxSpec.of(TRAIL, line).get("target"));
        assertEquals(line.indexOf("history"), FxOptions.lastStart(line));
        for (String input : List.of("life=2s speeed=3", "seed=7 seed=8", "color=#ffffff width=1", "life=2s fade=3s")) {
            FxError e = error(BURST, input);
            assertEquals(input.substring(input.indexOf(' ') + 1), input.substring(e.start(), e.end()));
        }
        assertEquals(List.of("speed=3"), error(BURST, "speeed=3").details());
        assertEquals("duplicate", error(BURST, "seed=1 seed=2").code());
        for (String bad : List.of("life=", "foo", "target=\"no", "target=\"a\"b", "target=\"\\x\"", "x=1\nx=2")) {
            assertThrows(bad, FxError.class, () -> FxOptions.read(bad));
        }
    }

    @Test public void staticRingIsUniqueAndColorEditsDoNotResample() {
        FxPlan p = plan(RING, "radius=2 plane=xz count=64 color=#FF0000 life=4s");
        FxFrame f = p.sample(0);
        assertEquals(64, f.count());
        Set<String> positions = new HashSet<>();
        for (int i = 0; i < f.count(); i++) {
            assertEquals(2, Math.hypot(f.x[i], f.z[i]), 1e-12);
            assertEquals(0, f.y[i], 0);
            assertEquals(0xffff0000, f.color[i]);
            assertTrue(positions.add(f.x[i] + "," + f.z[i]));
        }
        FxPlan b = new FxPlan(p.layer().withSpec(FxSpec.of(RING, "color=#76543280")), p);
        assertTrue(b.sharesGeometry(p));
        assertArrayEquals(f.x, b.sample(40).x, 0);
        assertEquals(128 / 255.0, b.sample(40).alpha[0], 1e-6);
        assertEquals(0, p.sample(80).count());
        FxPlan reverse = plan(RING, "direction=reverse reveal=1s");
        assertEquals(63, reverse.sample(0).index[0]);
        assertTrue(reverse.sample(19).count() < 64);
        assertEquals(64, reverse.sample(20).count());
        assertEquals(0, reverse.sample(20).index[63]);
    }

    @Test public void seededShellIsSeekableWithExactLifetimeGravityAndFade() {
        FxPlan p = plan(BURST, "radius=1 speed=3 gravity=2 life=2s count=200 fade=0.3s color=#74D9FF seed=7");
        for (int tick : new int[] {0, 10, 20, 34, 37, 39, 40, 20, 0}) {
            FxFrame f = p.sample(tick);
            double t = tick / 20.0;
            assertEquals(tick < 40 ? 200 : 0, f.count());
            for (int i = 0; i < f.count(); i++) {
                assertEquals(1 + t * 3, Math.hypot(Math.hypot(f.x[i], f.z[i]), f.y[i] + t*t), 1e-12);
                assertEquals(0xff74d9ff, f.color[i]);
                assertEquals(Math.min(1, (40 - tick) / 6.0), f.alpha[i], 1e-6);
                if (tick == 0) {
                    assertEquals(f.previousX[i], f.x[i], 0);
                    assertEquals(f.previousY[i], f.y[i], 0);
                    assertEquals(f.previousZ[i], f.z[i], 0);
                }
            }
        }
        assertArrayEquals(p.sample(20).x, plan(BURST, "seed=7").sample(20).x, 0);
        assertNotEquals(p.sample(20).x[0], plan(BURST, "seed=8").sample(20).x[0], 1e-6);
        FxFrame half = plan(BURST, "quality=half").sample(20);
        assertEquals(100, half.count());
        for (int i = 0; i < half.count(); i++) assertEquals(p.sample(20).x[i * 2], half.x[i], 0);
    }

    @Test public void previewHandsOffStorageWithoutAliasingTwoActivePlans() {
        FxPlan ring = plan(RING, "count=12000 radius=2");
        FxFrame buffer = ring.sample(20);
        FxPlan next = ring.recompile(ring.layer().withSpec(FxSpec.of(RING, "count=12000 radius=4")));
        assertSame(buffer, next.sample(20));
        assertTrue(ring.sharesGeometry(next));
        assertEquals(4, next.sample(20).x[0], 0);
        assertNotSame(next.sample(20), ring.sample(20));
        assertEquals(2, ring.sample(20).x[0], 0);
        FxPlan small = next.recompile(next.layer().withSpec(FxSpec.of(RING, "count=32")));
        assertEquals(32, small.sample(20).count());
        assertEquals(32, small.sample(20).size.length);
    }

    @Test public void fractionalEmissionCarriesRemaindersAndRetainsFinalLifetime() {
        FxPlan p = plan(FOUNTAIN, "rate=7 emit=3s life=2s");
        assertEquals(21, p.layer().spec().births());
        assertEquals(100, p.layer().end());
        int[] lived = new int[21];
        for (int tick = 0; tick <= 100; tick++) {
            FxFrame f = p.sample(tick);
            assertEquals(Math.min(60, tick) * 7 / 20 - Math.max(0, tick - 40) * 7 / 20, f.count());
            for (int i = 0; i < f.count(); i++) {
                int id = f.index[i];
                if (lived[id]++ == 0) {
                    assertEquals(0, f.x[i], 0);
                    assertEquals(0, f.y[i], 0);
                    assertEquals(0, f.z[i], 0);
                    assertEquals(p.layer().spec().birthTick(id), tick);
                }
            }
        }
        for (int age : lived) assertEquals(40, age);
        assertEquals(0, p.sample(100).count());
        assertEquals(1, p.sample(99.98).count());
        assertEquals("empty", error(FOUNTAIN, "rate=1 emit=2t").code());
        assertEquals("births", error(FOUNTAIN, "rate=4096 emit=20s").code());
        FxFrame cone = plan(FOUNTAIN, "rate=20 angle=0 gravity=2 speed=3").sample(21);
        assertEquals(0, cone.x[0], 0);
        assertEquals(2, cone.y[0], 1e-10);
    }
}
