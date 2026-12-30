// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** 文字栅格化后的一个粒子锚点（局部形状坐标，Y 向上）。 */
public record VicParticleTextSample(
        double localX,
        double localY,
        double localZ,
        int sampleIndex,
        double tSample,
        double pathProgress) {}
