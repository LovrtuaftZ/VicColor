// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FxFrameLogTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test public void preservesAllFramesAndBothEdgesOfALoadingOverlay() throws Exception {
        var log = new FxFrameLog(30, 1);
        long t = 1;
        int[] micros = {13000, 1600000, 23000, 16667, 16668};
        for (int i = 0; i < micros.length; i++) {
            log.beginFrame(t, i == 2 || i == 3);
            t += micros[i] * 1000L;
            log.record(t, 2, true, false, i == 1 || i == 2);
        }
        var path = folder.newFile().toPath();
        var summary = log.save(path);
        assertEquals(new FxFrameLog.Summary(5,1600000,1600000,1600000,3,3,2,16668), summary);
        var lines = Files.readAllLines(path);
        assertEquals(micros.length + 1, lines.size());
        assertTrue(lines.getFirst().endsWith("\tworld_count\teditor\tfocused\tloading\tfx_field_points\tfx_field_draws\tfx_culled\tfx_quads\tfx_reused"));
        for (int i = 0; i < micros.length; i++) {
            var row = lines.get(i + 1).split("\t");
            assertEquals(18, row.length);
            for (int j = 13; j < 18; j++) assertEquals("0", row[j]);
            assertEquals(micros[i], Integer.parseInt(row[1]));
            assertEquals(i >= 1 && i <= 3 ? "1" : "0", row[12]);
        }
    }

    @Test public void emptyRecordingAndAllLoadingRecordingHaveNoOrdinaryMaximum() throws Exception {
        var log = new FxFrameLog(3, 1);
        var path = folder.newFile().toPath();
        assertEquals(new FxFrameLog.Summary(0,0,0,0,0,0,0,0), log.save(path));
        log.beginFrame(1,true);
        log.record(20000001,0,false,true,true);
        assertEquals(new FxFrameLog.Summary(1,20000,20000,20000,1,1,1,0), log.save(path));
        assertEquals(2, Files.readAllLines(path).size());
    }
}
