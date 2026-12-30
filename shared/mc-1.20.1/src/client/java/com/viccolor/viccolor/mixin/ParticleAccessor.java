// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 访问 {@link Particle} 的上一帧坐标，供 VicColor 托管粒子正确插值渲染。 */
@Mixin(Particle.class)
public interface ParticleAccessor {

    @Accessor("x")
    double viccolor$getX();

    @Accessor("y")
    double viccolor$getY();

    @Accessor("z")
    double viccolor$getZ();

    @Accessor("xo")
    void viccolor$setXo(double value);

    @Accessor("yo")
    void viccolor$setYo(double value);

    @Accessor("zo")
    void viccolor$setZo(double value);

    @Accessor("rCol")
    void viccolor$setRCol(float value);

    @Accessor("gCol")
    void viccolor$setGCol(float value);

    @Accessor("bCol")
    void viccolor$setBCol(float value);

    @Accessor("alpha")
    float viccolor$getAlpha();

    @Accessor("alpha")
    void viccolor$setAlpha(float value);

    @Accessor("age")
    int viccolor$getAge();

    @Accessor("age")
    void viccolor$setAge(int value);

    @Accessor("lifetime")
    int viccolor$getLifetime();
}
