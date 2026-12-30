// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.VicColorFabric;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** 资源重载时刷新 GPU 粒子精灵缓存。 */
public final class VicGpuSpriteClientSetup {

    private VicGpuSpriteClientSetup() {}

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation(VicColorFabric.MOD_ID, "gpu_particle_sprites");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager manager) {
                        VicGpuParticleSpriteRegistry.invalidate();
                    }
                });
        ClientLifecycleEvents.CLIENT_STARTED.register(
                client -> VicGpuParticleSpriteRegistry.invalidate());
    }
}
