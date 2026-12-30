// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

/** P5-4：Refresh 点云远距离 stride 抽稀（CPU pack + GPU compute 共用）。 */
public final class VicRefreshDecimation {

    private VicRefreshDecimation() {}

    public static int strideForDistance(double distanceToEmitter) {
        if (!VicGpuComputeConfig.enableRefreshDecimation()) {
            return 1;
        }
        if (distanceToEmitter >= VicGpuComputeConfig.refreshDecimationDistance()) {
            return VicGpuComputeConfig.refreshDecimationStride();
        }
        return 1;
    }

    public static int decimatedCount(int templateCount, int stride) {
        if (templateCount <= 0 || stride <= 1) {
            return templateCount;
        }
        return (templateCount + stride - 1) / stride;
    }
}
