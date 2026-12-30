// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import static org.junit.Assert.assertEquals;
import static com.viccolor.viccolor.vicparticle.gpu.VicGpuDivisor.*;
import org.junit.Test;

public class VicGpuDivisorTest {
    @Test public void preferCoreEntryPointOnModernContexts() {
        assertEquals(CORE, select(true, 1, true, 2));
    }

    @Test public void allowArbOn32WithoutCoreFunction() {
        assertEquals(ARB, select(false, 0, true, 2));
        assertEquals(ARB, select(true, 0, true, 2));
    }

    @Test public void fallBackWhenNeitherFunctionIsCallable() {
        assertEquals(UNAVAILABLE, select(false, 0, false, 0));
        assertEquals(UNAVAILABLE, select(false, 1, false, 2));
        assertEquals(UNAVAILABLE, select(true, 0, true, 0));
    }

    @Test(expected = IllegalStateException.class)
    public void missingFunctionNeverCallsTheDriver() {
        UNAVAILABLE.perInstance(2);
    }
}
