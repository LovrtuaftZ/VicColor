// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class VicGpuShaderClientSetup {

    private static VicGpuInstancedDrawer billboardDrawer;
    private static VicRefreshInstancedDrawer refreshDrawer;
    private static final VicGpuLegacyRenderBatch LEGACY = new VicGpuLegacyRenderBatch();

    private VicGpuShaderClientSetup() {}

    static VicGpuInstancedDrawer drawer() {
        if (billboardDrawer == null && VicGpuInstancedShader.shouldUseInstancing()) {
            billboardDrawer = new VicGpuInstancedDrawer();
        }
        return billboardDrawer;
    }

    public static VicRefreshInstancedDrawer refreshDrawer() {
        if (refreshDrawer == null && VicGpuInstancedShader.shouldUseRefreshInstancing()) {
            refreshDrawer = new VicRefreshInstancedDrawer();
        }
        return refreshDrawer;
    }

    static VicGpuLegacyRenderBatch legacy() {
        return LEGACY;
    }

    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> reloadShaders(client.getResourceManager()));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public Identifier getFabricId() {
                                return Identifier.fromNamespaceAndPath(
                                        VicColorFabric.MOD_ID, "gpu_instanced_shaders");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager manager) {
                                onResourceReload(manager);
                            }
                        });
    }

    static void onShaderPackToggled() {
        if (refreshDrawer != null) {
            refreshDrawer.resetInstanceBuffer();
        }
        VicGpuParticleRenderer.onShaderPackToggled();
        VicGpuInstancedShader.onShaderPackToggled();
        VicParticleManager.resyncGpuSimAfterDrawPathChange();
    }

    static void onResourceReload(ResourceManager resourceManager) {
        if (billboardDrawer != null) {
            billboardDrawer.destroy();
            billboardDrawer = null;
        }
        if (refreshDrawer != null) {
            refreshDrawer.destroy();
            refreshDrawer = null;
        }
        reloadShaders(resourceManager);
    }

    private static void reloadShaders(ResourceManager resourceManager) {
        if (resourceManager == null) {
            return;
        }
        VicGpuComputePipeline.initShaders(resourceManager);
        VicGpuInstancedShader.reload(resourceManager);
        if (VicGpuComputeConfig.useSsboInstancedDraw()) {
            VicGpuSsboInstancedShader.reload(resourceManager);
        } else {
            VicGpuSsboInstancedShader.unload();
        }
    }
}
