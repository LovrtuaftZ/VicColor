// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.VicColorFabric;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class VicParticleCpuClientSetup {

    private VicParticleCpuClientSetup() {}

    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> VicParticleCpuConfig.loadFromDisk());
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation(VicColorFabric.MOD_ID, "vic_particle_cpu_config");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager resourceManager) {
                        VicParticleCpuConfig.reload();
                    }
                });
    }
}
