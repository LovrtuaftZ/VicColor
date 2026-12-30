// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** 模型点云中的一个采样点（局部坐标 + 顶点色）。 */
public record VicParticleModelSample(
        double localX,
        double localY,
        double localZ,
        float vertexR,
        float vertexG,
        float vertexB,
        float vertexA,
        int sampleIndex,
        double pathProgress) implements VicParticlePivotUtil.Point3 {

    @Override
    public double x() {
        return localX;
    }

    @Override
    public double y() {
        return localY;
    }

    @Override
    public double z() {
        return localZ;
    }
}
