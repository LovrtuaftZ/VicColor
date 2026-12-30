// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.KHRDebug;

/** KHR_debug 标记：RenderDoc Event Browser 中定位 VicColor sim compute / draw 区间。 */
final class VicGpuGlDebugLabels {

    private static final int DEBUG_SOURCE = KHRDebug.GL_DEBUG_SOURCE_APPLICATION;
    private static Boolean supported;

    private VicGpuGlDebugLabels() {}

    static boolean isActive() {
        return VicGpuSimReadbackAudit.isActive();
    }

    static void pushGroup(String message) {
        if (!isActive() || !isSupported()) {
            return;
        }
        KHRDebug.glPushDebugGroup(DEBUG_SOURCE, 0, message);
    }

    static void popGroup() {
        if (!isActive() || !isSupported()) {
            return;
        }
        KHRDebug.glPopDebugGroup();
    }

    static void labelBuffer(int bufferId, String label) {
        if (!isActive() || bufferId < 0 || !isSupported()) {
            return;
        }
        KHRDebug.glObjectLabel(KHRDebug.GL_BUFFER, bufferId, label);
    }

    private static boolean isSupported() {
        if (supported == null) {
            supported = GL.getCapabilities().GL_KHR_debug;
        }
        return supported;
    }
}
