// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.VicColorMod;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 图集重载时刷新 GPU 粒子精灵缓存（MOD 事件总线）。 */
@Mod.EventBusSubscriber(
        modid = VicColorMod.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class VicGpuSpriteClientSetup {

    private VicGpuSpriteClientSetup() {}

    @SubscribeEvent
    public static void onTextureStitchPost(TextureStitchEvent.Post event) {
        ResourceLocation atlasId = event.getAtlas().location();
        if (TextureAtlas.LOCATION_PARTICLES.equals(atlasId)
                || TextureAtlas.LOCATION_BLOCKS.equals(atlasId)) {
            VicGpuParticleSpriteRegistry.invalidate();
        }
    }
}
