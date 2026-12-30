// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.assertEquals;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Cache hits, backwards seeks and replacing a draft plan must agree with a fresh direct sample. */
public class FxGeometryCacheTest {
    private static FxLayer layer(FxTemplate template, String args) {
        return new FxLayer("shot", 0, FxSpec.of(template, args), Map.of());
    }

    private static void assertFrame(FxPlan actual, double at) {
        FxFrame a = new FxPlan(actual.layer()).sample(at);
        FxFrame b = actual.sample(at);
        assertEquals(a.count(), b.count());
        for (int i = 0; i < a.count(); i++) {
            assertEquals(a.x[i], b.x[i], 0);
            assertEquals(a.y[i], b.y[i], 0);
            assertEquals(a.z[i], b.z[i], 0);
            assertEquals(a.size[i], b.size[i], 0);
            assertEquals(a.alpha[i], b.alpha[i], 0);
            assertEquals(a.kind[i], b.kind[i]);
            assertEquals(a.color[i], b.color[i]);
            assertEquals(a.index[i], b.index[i]);
        }
    }

    private static final double[] TIMES = {.1, 2.86, 3, 4.2, 4.23, 5.91, 11, 10.46, 7.1, 15.83,
            16, 15.5, 31.27, 0, 31.13, 59.5, 60, .04, 10.481, 10.47};

    @Test public void partialBranchTipsAndSharedOriginsDoNotChangeTheNoiseGrid() {
        String base = "life=3s reveal=16t count=127 refresh=3t forks=11 seed=733";
        FxPlan plan = new FxPlan(layer(FxTemplate.BOLT, base));
        for (String params : List.of(base, base + " reach=6.75 noise=.59", base + " plane=yz quality=half",
                base.replace("733", "-123"), base.replace("127", "8"), base.replace("11", "0"))) {
            FxPlan retired = plan;
            plan = plan.recompile(layer(FxTemplate.BOLT, params));
            for (double t : TIMES) assertFrame(plan, t);
            assertFrame(retired, 4.23);
            assertFrame(plan, 4.23);
        }
    }

    @Test public void strandTablesAreIndependentOfSampleOrderAndBeadCount() {
        for (String shape : List.of("knot", "orbit", "rosette", "helix", "lissajous")) {
            for (int beads : new int[]{0, 23}) {
                FxPlan plan = new FxPlan(layer(FxTemplate.WEAVE, "shape="+shape
                        + " strands=7 count=79 quality=half life=3s reveal=16t spin=-42 flow=36 beads="+beads));
                for (double t : TIMES) assertFrame(plan, t);
            }
        }
    }
}
