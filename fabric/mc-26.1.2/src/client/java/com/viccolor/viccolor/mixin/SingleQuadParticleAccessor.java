// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 访问 {@link SingleQuadParticle} 的 quadSize，供托管粒子统一尺寸。 */
@Mixin(SingleQuadParticle.class)
public interface SingleQuadParticleAccessor {

    @Accessor("quadSize")
    float viccolor$getQuadSize();

    @Accessor("quadSize")
    void viccolor$setQuadSize(float value);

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

    @Invoker("getLayer")
    SingleQuadParticle.Layer viccolor$getLayer();
}
