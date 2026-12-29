package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.VicColorMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(
        modid = VicColorMod.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class VicGpuComputeClientSetup {

    private VicGpuComputeClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(
                () -> {
                    VicGpuGlCapabilities.probe();
                    VicGpuComputeConfig.loadFromDisk();
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    if (mc.getResourceManager() != null) {
                        VicGpuComputePipeline.initShaders(mc.getResourceManager());
                        VicGpuCullPipeline.initShaders(mc.getResourceManager());
                        VicGpuParticleSimPool.applyVramBudget();
                        VicGpuSsboInstancedShader.reload(mc.getResourceManager());
                    }
                });
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(
                new net.minecraft.server.packs.resources.SimplePreparableReloadListener<Object>() {
                    @Override
                    protected Object prepare(
                            net.minecraft.server.packs.resources.ResourceManager resourceManager,
                            net.minecraft.util.profiling.ProfilerFiller profiler) {
                        return null;
                    }

                    @Override
                    protected void apply(
                            Object object,
                            net.minecraft.server.packs.resources.ResourceManager resourceManager,
                            net.minecraft.util.profiling.ProfilerFiller profiler) {
                        VicGpuGlCapabilities.resetForReload();
                        VicGpuComputeConfig.reload();
                        VicGpuCullPipeline.clear();
                        VicGpuComputePipeline.initShaders(resourceManager);
                        VicGpuCullPipeline.initShaders(resourceManager);
                        VicGpuParticleSimPool.applyVramBudget();
                        VicGpuSsboInstancedShader.reload(resourceManager);
                    }
                });
    }
}
