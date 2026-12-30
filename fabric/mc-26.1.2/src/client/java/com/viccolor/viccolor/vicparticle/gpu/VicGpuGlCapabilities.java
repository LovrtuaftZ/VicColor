// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;

/** 检测 OpenGL 4.3+ / Compute Shader 能力。 */
public final class VicGpuGlCapabilities {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean probed;
    private static boolean computeSupported;
    private static boolean indirectDrawSupported;
    private static String probeReason = "not probed";

    private VicGpuGlCapabilities() {}

    public static void probe() {
        if (probed) {
            return;
        }
        probed = true;
        try {
            if (!GL.getCapabilities().OpenGL43) {
                computeSupported = false;
                indirectDrawSupported = false;
                probeReason = "OpenGL 4.3 not available";
                LOGGER.info("VicColor GPU compute: {}", probeReason);
                return;
            }
            computeSupported = true;
            indirectDrawSupported = GL.getCapabilities().OpenGL42;
            probeReason = "ok";
            LOGGER.info(
                    "VicColor GPU: GL {} compute={} indirectDraw={}",
                    GL11.glGetString(GL11.GL_VERSION),
                    computeSupported,
                    indirectDrawSupported);
        } catch (Throwable ex) {
            computeSupported = false;
            probeReason = ex.getMessage();
            LOGGER.warn("VicColor GPU compute probe failed: {}", probeReason);
        }
    }

    public static boolean isComputeSupported() {
        probe();
        return computeSupported;
    }

    public static boolean isIndirectDrawSupported() {
        probe();
        return indirectDrawSupported;
    }

    public static String probeReason() {
        probe();
        return probeReason;
    }

    public static void resetForReload() {
        probed = false;
        computeSupported = false;
        indirectDrawSupported = false;
        probeReason = "not probed";
    }
}
