// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.util.Map;
import org.junit.Test;

public class FxStreakTest {
    private static FxPlan plan(FxTemplate t, String args) {
        return new FxPlan(new FxLayer("spark", 0, FxSpec.of(t, args), Map.of()));
    }

    @Test public void anArcUsesActualPastPositionsAndKeepsTheOriginalHead() {
        String physics = "count=1 radius=1 speed=3 gravity=2 life=2s seed=19";
        FxPlan plain = plan(FxTemplate.BURST, physics);
        FxPlan traced = plan(FxTemplate.BURST, physics + " streak=8t tail=#FFA033");
        assertEquals(1, traced.sample(0).count());
        for (double tick : new double[] {3.5, 20, 39.5, 0.2, 20}) {
            FxFrame arc = traced.sample(tick);
            assertEquals(6, arc.count());
            assertEquals(6, traced.layer().spec().peak());
            for (int i = 0; i < 5; i++) {
                double past = tick - Math.min(8, tick) * (1 - i / 4.0);
                FxFrame old = plain.sample(past);
                assertEquals(old.x[0], arc.x[i], 1e-10);
                assertEquals(old.y[0], arc.y[i], 1e-10);
                assertEquals(old.z[0], arc.z[i], 1e-10);
                assertEquals(i == 0 ? FxFrame.MOVE : FxFrame.LINE, arc.kind[i]);
                if (i > 0) assertTrue(arc.alpha[i] > arc.alpha[i - 1]);
            }
            assertEquals(0xffffa033, arc.color[0]);
            assertEquals(FxFrame.POINT, arc.kind[5]);
            assertEquals(arc.x[4], arc.x[5], 1e-10);
            assertEquals(arc.y[4], arc.y[5], 1e-10);
            assertEquals(arc.z[4], arc.z[5], 1e-10);
            assertEquals(plain.sample(tick).previousX[0], arc.previousX[5], 0);
            assertEquals(plain.sample(tick).color[0], arc.color[5]);
        }
        assertEquals(0, traced.sample(40).count());
    }

    @Test public void fountainTracesRespectEmissionLifetimeAndBudgetAtFractionalTicks() {
        for (int rate : new int[] {7, 33, 200}) for (int length : new int[] {1, 8, 19, 20}) {
            FxPlan p = plan(FxTemplate.FOUNTAIN, "rate=" + rate + " emit=3s life=2s streak=" + length + "t");
            FxSpec s = p.layer().spec();
            assertEquals(3 * rate, s.births());
            int max = 0;
            for (double time = 0; time < 100; time += .5) {
                FxFrame f = p.sample(time);
                max = Math.max(max, f.count());
                int heads = 0;
                for (int i = 0; i < f.count(); i++) if (f.kind[i] == FxFrame.POINT) heads++;
                int live = Math.min(s.births(), (int) time * rate / 20)
                        - Math.max(0, (int) (time - 40) * rate / 20);
                assertEquals(live, heads);
            }
            assertEquals(s.peak(), max);
            assertEquals(0, p.sample(100).count());
        }
    }

    @Test public void inactiveAndExcessiveTracesFailBeforeAllocation() {
        for (String args : new String[] {"tail=#FFFFFF", "material=rod streak=4t", "life=1t streak=3t",
                "speed=0 gravity=0 streak=1t", "count=3000 streak=20t"}) {
            assertThrows(args, FxError.class, () -> FxSpec.of(FxTemplate.BURST, args));
        }
        assertThrows(FxError.class, () -> FxSpec.of(FxTemplate.FOUNTAIN, "rate=1000 emit=4s life=4s streak=20t"));
    }
}
