// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

/** Python {@code ctx.spawn()} 产生的粒子生成指令，由 Java 运行时消费。 */
public final class ParticleSpawnCommand {

    public final double localX;
    public final double localY;
    public final double localZ;
    public final double vx;
    public final double vy;
    public final double vz;
    public final float r;
    public final float g;
    public final float b;
    public final float a;
    public final float size;
    public final int lifetime;

    public ParticleSpawnCommand(
            double localX,
            double localY,
            double localZ,
            double vx,
            double vy,
            double vz,
            float r,
            float g,
            float b,
            float a,
            float size,
            int lifetime) {
        this.localX = localX;
        this.localY = localY;
        this.localZ = localZ;
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        this.size = size;
        this.lifetime = Math.max(1, lifetime);
    }

    public static float[] unpackRgb(int packedRgb) {
        int rgb = packedRgb & 0xFFFFFF;
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        return new float[] {r, g, b};
    }
}
