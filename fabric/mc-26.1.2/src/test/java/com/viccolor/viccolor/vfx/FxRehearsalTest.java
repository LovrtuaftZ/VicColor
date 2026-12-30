// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;
import static org.junit.Assert.*;

public class FxRehearsalTest {
    private final FxLibrary library = new FxLibrary(Path.of("build", "test-rehearsal"));

    @Test public void privateStageUsesTheWorldTimingPositionsAndDistinctEditableSources() {
        for (var show : FxShow.values()) {
            var stage = new FxRehearsal(show, library);
            var world = show.arrange(library, Vec3.ZERO, 0, show.defaultTag());
            assertEquals(world.size(), stage.scenes.length);
            assertEquals("/particlevic show " + show.id(), stage.command());
            int duration = 0, fields = 0;
            var ids = new LinkedHashSet<String>();
            for (int i=0; i<world.size(); i++) {
                var cue = world.get(i);
                var actual = stage.scenes[i];
                assertTrue(actual.local);
                assertEquals(cue.position(), actual.anchor);
                assertEquals(cue.request().project(), actual.project);
                duration = Math.max(duration, actual.project.duration());
                ids.add(actual.project.id());
                for (var layer : actual.layers) if (layer.plan.field() != null) fields++;
            }
            assertEquals(duration, stage.duration);
            assertEquals(fields, stage.fieldLayers);
            assertEquals(ids.stream().toList(), stage.parts);
            for (String id : ids) assertNotNull(FxLibrary.builtin(id));
            assertTrue(fields > 0);
            assertFalse(stage.rods);
        }
    }

    @Test public void synchronizedPairsShareTheirPlanWithoutSharingPlaybackWithAnotherWindow() {
        var a = new FxRehearsal(FxShow.CELESTIAL, library);
        var b = new FxRehearsal(FxShow.CELESTIAL, library);
        var left = a.scenes[1];
        var right = a.scenes[2];
        assertNotEquals(left.anchor, right.anchor);
        assertSame(left.layers.getFirst().plan, right.layers.getFirst().plan);
        assertNotSame(left.layers.getFirst().plan, b.scenes[1].layers.getFirst().plan);
        assertSame(left.layers.getFirst().sample(113), right.layers.getFirst().sample(113));
        assertEquals(0, FxClient.worldCount());
    }
}
