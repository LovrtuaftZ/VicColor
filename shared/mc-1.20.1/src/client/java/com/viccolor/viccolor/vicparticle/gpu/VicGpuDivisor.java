// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33;

/**
 * 1.20.1 may expose only a 3.2 context, even on a recent GPU. Instanced
 * draws are core in 3.1, but per-instance attributes did not arrive until
 * 3.3. Calling a missing LWJGL entry point can abort the whole VM.
 */
enum VicGpuDivisor {
    CORE, ARB, UNAVAILABLE;

    static VicGpuDivisor select(boolean core, long function, boolean extension, long extensionFunction) {
        if (core && function != 0) return CORE;
        if (extension && extensionFunction != 0) return ARB;
        return UNAVAILABLE;
    }

    static VicGpuDivisor current() {
        var caps = GL.getCapabilities();
        return select(caps.OpenGL33, caps.glVertexAttribDivisor,
                caps.GL_ARB_instanced_arrays, caps.glVertexAttribDivisorARB);
    }

    void perInstance(int index) {
        switch (this) {
            case CORE -> GL33.glVertexAttribDivisor(index, 1);
            case ARB -> ARBInstancedArrays.glVertexAttribDivisorARB(index, 1);
            case UNAVAILABLE -> throw new IllegalStateException("No per-instance attribute support");
        }
    }
}
