// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.VicColorFabric;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class VicGpuComputeClientSetup {

    private VicGpuComputeClientSetup() {}

    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> onClientStarted(client));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation(VicColorFabric.MOD_ID, "gpu_compute");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager resourceManager) {
                        VicGpuGlCapabilities.resetForReload();
                        VicGpuComputeConfig.reload();
                        VicGpuCullPipeline.clear();
                        VicGpuAttributeCullPipeline.clear();
                        VicGpuComputePipeline.initShaders(resourceManager);
                        VicGpuCullPipeline.initShaders(resourceManager);
                        VicGpuAttributeCullPipeline.initShaders(resourceManager);
                        VicRefreshGpuTransformPipeline.initShaders(resourceManager);
                        VicGpuParticleSimPool.applyVramBudget();
                        reloadSsboDrawShader(resourceManager);
                    }
                });
    }

    private static void onClientStarted(Minecraft mc) {
        VicGpuGlCapabilities.probe();
        VicGpuComputeConfig.loadFromDisk();
        ResourceManager resources = mc.getResourceManager();
        if (resources != null) {
            VicGpuComputePipeline.initShaders(resources);
            VicGpuCullPipeline.initShaders(resources);
            VicGpuAttributeCullPipeline.initShaders(resources);
            VicRefreshGpuTransformPipeline.initShaders(resources);
            VicGpuParticleSimPool.applyVramBudget();
            reloadSsboDrawShader(resources);
        }
    }

    private static void reloadSsboDrawShader(ResourceManager resourceManager) {
        if (!VicGpuComputeConfig.useSsboInstancedDraw()) {
            VicGpuSsboInstancedShader.unload();
            return;
        }
        VicGpuSsboInstancedShader.reload(resourceManager);
    }
}
