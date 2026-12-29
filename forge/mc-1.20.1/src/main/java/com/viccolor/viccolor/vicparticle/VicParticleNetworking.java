package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.VicColorMod;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VicParticleNetworking {

    private static final String PROTOCOL = "viccolor-vicparticle-13";
    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(VicColorMod.MOD_ID, "vic_particle"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(s -> true)
            .serverAcceptedVersions(s -> true)
            .simpleChannel();

    private VicParticleNetworking() {}

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            int id = 0;
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticleClearPacket.class,
                    VicParticleNetworkMessages.VicParticleClearPacket::encode,
                    VicParticleNetworkMessages.VicParticleClearPacket::decode,
                    VicParticleNetworkMessages.VicParticleClearPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticleSingleSpawnPacket.class,
                    VicParticleNetworkMessages.VicParticleSingleSpawnPacket::encode,
                    VicParticleNetworkMessages.VicParticleSingleSpawnPacket::decode,
                    VicParticleNetworkMessages.VicParticleSingleSpawnPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticleShapeSpawnPacket.class,
                    VicParticleNetworkMessages.VicParticleShapeSpawnPacket::encode,
                    VicParticleNetworkMessages.VicParticleShapeSpawnPacket::decode,
                    VicParticleNetworkMessages.VicParticleShapeSpawnPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticleTextSpawnPacket.class,
                    VicParticleNetworkMessages.VicParticleTextSpawnPacket::encode,
                    VicParticleNetworkMessages.VicParticleTextSpawnPacket::decode,
                    VicParticleNetworkMessages.VicParticleTextSpawnPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticlePresetReloadPacket.class,
                    VicParticleNetworkMessages.VicParticlePresetReloadPacket::encode,
                    VicParticleNetworkMessages.VicParticlePresetReloadPacket::decode,
                    VicParticleNetworkMessages.VicParticlePresetReloadPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket.class,
                    VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket::encode,
                    VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket::decode,
                    VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticleModelSpawnPacket.class,
                    VicParticleNetworkMessages.VicParticleModelSpawnPacket::encode,
                    VicParticleNetworkMessages.VicParticleModelSpawnPacket::decode,
                    VicParticleNetworkMessages.VicParticleModelSpawnPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id++,
                    VicParticleNetworkMessages.VicParticleImageSpawnPacket.class,
                    VicParticleNetworkMessages.VicParticleImageSpawnPacket::encode,
                    VicParticleNetworkMessages.VicParticleImageSpawnPacket::decode,
                    VicParticleNetworkMessages.VicParticleImageSpawnPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_CLIENT));
            CHANNEL.registerMessage(
                    id,
                    VicParticleNetworkMessages.VicParticleGivePresetItemPacket.class,
                    VicParticleNetworkMessages.VicParticleGivePresetItemPacket::encode,
                    VicParticleNetworkMessages.VicParticleGivePresetItemPacket::decode,
                    VicParticleNetworkMessages.VicParticleGivePresetItemPacket::handle,
                    Optional.of(NetworkDirection.PLAY_TO_SERVER));
        });
    }
}
