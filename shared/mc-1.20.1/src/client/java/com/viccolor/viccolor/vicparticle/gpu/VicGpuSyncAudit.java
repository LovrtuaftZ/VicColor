// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

/** P6-4：GPU 同步点审计（memory barrier / triple-buffer fence 计数）。 */
public final class VicGpuSyncAudit {

    private static int simMemoryBarriers;
    private static int refreshMemoryBarriers;
    private static int cullMemoryBarriers;

    private VicGpuSyncAudit() {}

    static void reset() {
        simMemoryBarriers = 0;
        refreshMemoryBarriers = 0;
        cullMemoryBarriers = 0;
    }

    static void onSimMemoryBarrier() {
        simMemoryBarriers++;
    }

    static void onRefreshMemoryBarrier() {
        refreshMemoryBarriers++;
    }

    static void onCullMemoryBarrier() {
        cullMemoryBarriers++;
    }

    public static int simMemoryBarriers() {
        return simMemoryBarriers;
    }

    public static int refreshMemoryBarriers() {
        return refreshMemoryBarriers;
    }

    public static int cullMemoryBarriers() {
        return cullMemoryBarriers;
    }
}
