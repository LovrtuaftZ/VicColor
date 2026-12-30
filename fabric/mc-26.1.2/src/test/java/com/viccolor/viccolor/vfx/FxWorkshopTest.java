// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.Test;

/** Published projects exercise the same document codec as the studio and the server. */
public class FxWorkshopTest {
    private static FxDocument read(String path) throws IOException {
        try (var stream = FxWorkshopTest.class.getResourceAsStream(path + ".vfx.json")) {
            assertNotNull(path, stream);
            return FxDocument.read(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test public void allPracticeFilesRoundTripWithTheirEditorMetadata() throws IOException {
        for (String name : List.of("polar_gate", "eclipse", "star_blue", "keyfire", "trio", "combined",
                "astrolabe", "morpho_lite", "polaris_lite", "rose")) {
            var document = read("/workshop/" + name);
            assertEquals("local:" + name, document.project().id());
            assertTrue(name, document.sameContent(FxDocument.read(document.saveText())));
            assertEquals(name, document.digest(), FxDocument.read(document.canonical()).digest());
        }
    }

    @Test public void roseMatchesTheCommandCopiedByTheInGameTutorial() throws IOException {
        var rose = read("/workshop/rose");
        // Viewers can download this project and paste the exact command shown in the 2.0 demo.
        assertTrue(rose.digest().startsWith("eee8716e04df"));
        assertEquals(3, rose.project().formatVersion());
        assertEquals(120, rose.project().duration());
        var heart = rose.project().layers().get(0);
        assertEquals("heart", heart.spec().get("shape"));
        assertEquals("hex", heart.spec().get("texture"));
        assertEquals(3, heart.curves().get("scale").keys().size());
    }

    @Test public void sevenLayerScoreDistinguishesGlobalAndClipTime() throws IOException {
        var score = read("/workshop/astrolabe").project();
        assertEquals(7, score.layers().size());
        assertEquals(140, score.duration());
        var ticks = score.layers().get(3);
        assertEquals(34, ticks.localTime(52), 0);
        assertEquals(111.272727, ticks.curves().get("roll").at(ticks.localTime(52)), .000001);
        var burst = score.layers().get(5);
        assertEquals(-1, burst.localTime(70), 0);
        assertEquals(0, burst.localTime(90), 0);
        assertEquals(11, burst.localTime(101), 0);
        var plans = score.layers().stream().map(FxPlan::new).toList();
        for (int time : new int[] { 105, 140, 70, 90, 52, 105 }) {
            int total = plans.stream().mapToInt(plan -> plan.sample(time).count()).sum();
            assertEquals("seek " + time, switch (time) {
                case 52 -> 5493;
                case 70 -> 5029;
                case 90 -> 5145;
                case 105 -> 5683;
                default -> 0;
            }, total);
        }
    }

    @Test public void surfaceVariantsPreserveEveryOtherControl() throws IOException {
        for (String name : List.of("morpho", "polaris")) {
            var original = read("/data/viccolor/projects/studio/" + name);
            var lite = read("/workshop/" + name + "_lite");
            var source = original.project();
            var copy = lite.project();
            assertEquals(source.seed(), copy.seed());
            assertEquals(source.duration(), copy.duration());
            assertEquals(source.layers().size(), copy.layers().size());
            assertTrue(original.sameContent(lite.edit(source)));
            int changed = 0;
            for (int i = 0; i < source.layers().size(); i++) {
                var layer = source.layers().get(i);
                var other = copy.layers().get(i);
                if (layer.spec().template() == FxTemplate.SILK) {
                    var fields = new LinkedHashMap<>(layer.spec().parameters(false));
                    fields.put("quality", "half");
                    assertEquals(layer.withSpec(FxSpec.of(FxTemplate.SILK, fields, layer.spec().seed())), other);
                    var dense = new FxPlan(layer).sample(62);
                    var reduced = new FxPlan(other).sample(62);
                    assertTrue(reduced.count() > 0 && reduced.count() < dense.count());
                    changed++;
                } else assertEquals(layer, other);
            }
            assertEquals(3, changed);
        }
    }
}
