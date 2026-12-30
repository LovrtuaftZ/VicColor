// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import net.minecraft.client.Minecraft;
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

    static void onShaderPackToggled() {
        if (refreshDrawer != null) {
            refreshDrawer.resetInstanceBuffer();
        }
        VicGpuParticleRenderer.onShaderPackToggled();
        VicGpuInstancedShader.onShaderPackToggled();
        VicParticleManager.resyncGpuSimAfterDrawPathChange();
    }

    public static void onResourceReload(ResourceManager resourceManager) {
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
