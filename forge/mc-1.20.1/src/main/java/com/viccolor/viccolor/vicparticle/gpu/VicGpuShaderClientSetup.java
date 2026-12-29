package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.VicColorMod;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(
        modid = VicColorMod.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class VicGpuShaderClientSetup {

    private static VicGpuInstancedDrawer drawer;
    private static final VicGpuLegacyRenderBatch LEGACY = new VicGpuLegacyRenderBatch();

    private VicGpuShaderClientSetup() {}

    static VicGpuInstancedDrawer drawer() {
        if (drawer == null) {
            drawer = new VicGpuInstancedDrawer();
        }
        return drawer;
    }

    static VicGpuLegacyRenderBatch legacy() {
        return LEGACY;
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(
                () -> {
                    ResourceManager resources = net.minecraft.client.Minecraft.getInstance().getResourceManager();
                    if (resources != null) {
                        VicGpuInstancedShader.reload(resources);
                        VicGpuComputePipeline.initShaders(resources);
                        VicGpuSsboInstancedShader.reload(resources);
                    }
                });
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(
                new net.minecraft.server.packs.resources.SimplePreparableReloadListener<Object>() {
                    @Override
                    protected Object prepare(
                            ResourceManager resourceManager,
                            net.minecraft.util.profiling.ProfilerFiller profiler) {
                        return null;
                    }

                    @Override
                    protected void apply(
                            Object object,
                            ResourceManager resourceManager,
                            net.minecraft.util.profiling.ProfilerFiller profiler) {
                        onResourceReload(resourceManager);
                    }
                });
    }

    static void onResourceReload(ResourceManager resourceManager) {
        if (drawer != null) {
            drawer.destroy();
            drawer = null;
        }
        VicGpuInstancedShader.reload(resourceManager);
        VicGpuComputePipeline.initShaders(resourceManager);
        VicGpuSsboInstancedShader.reload(resourceManager);
    }
}
