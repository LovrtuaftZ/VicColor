// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.vicparticle.VicParticleBindings;

/** 并行 tick 时每个工作线程独立的 bindings / 临时数组，避免共享可变状态。 */
public final class VicParticleTickContext {

    private static final ThreadLocal<Scratch> SCRATCH =
            ThreadLocal.withInitial(Scratch::new);

    private VicParticleTickContext() {}

    public static VicParticleBindings bindings() {
        return SCRATCH.get().bindings;
    }

    public static double[] posScratch() {
        return SCRATCH.get().posScratch;
    }

    public static void clearThreadLocals() {
        SCRATCH.remove();
    }

    private static final class Scratch {
        final VicParticleBindings bindings = new VicParticleBindings();
        final double[] posScratch = new double[3];
    }
}
