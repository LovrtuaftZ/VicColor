package com.viccolor.viccolor.mixin;

import net.minecraft.client.particle.TextureSheetParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TextureSheetParticle.class)
public interface TextureSheetParticleAccessor {

    @Invoker("getU0")
    float viccolor$getU0();

    @Invoker("getU1")
    float viccolor$getU1();

    @Invoker("getV0")
    float viccolor$getV0();

    @Invoker("getV1")
    float viccolor$getV1();
}
