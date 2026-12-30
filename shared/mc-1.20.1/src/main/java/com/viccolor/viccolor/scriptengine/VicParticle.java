// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

/**
 * VicColor Script Engine 粒子数据模型。位置与速度更新全部由 Java 执行，Python 仅通过
 * {@link EmitterContext#spawn(double, double, double, double, double, double, long, double, int)} 创建。
 */
public final class VicParticle {

    public double x;
    public double y;
    public double z;

    public double vx;
    public double vy;
    public double vz;

    public float size;

    public float r;
    public float g;
    public float b;
    public float a;

    public int age;
    public int lifetime;

    public boolean alive = true;

    public void tick(double velocityScale) {
        if (!alive) {
            return;
        }
        x += vx * velocityScale;
        y += vy * velocityScale;
        z += vz * velocityScale;
        age++;
        if (age >= lifetime) {
            alive = false;
        }
    }
}
