// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.preset.VicColorPresetItem;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod.EventBusSubscriber(modid = "viccolor", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VicParticleNetworking {
    private static final String PROTOCOL = "viccolor-vicparticle-15";
    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation("viccolor", "vic_particle"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .simpleChannel();

    public static final int CLEAR = 0;
    public static final int SINGLE_SPAWN = 1;
    public static final int SHAPE_SPAWN = 2;
    public static final int TEXT_SPAWN = 3;
    public static final int PRESET_RELOAD = 4;
    public static final int POINTCLOUD_SPAWN = 5;
    public static final int MODEL_SPAWN = 6;
    public static final int IMAGE_SPAWN = 7;
    public static final int GIVE_PRESET_ITEM = 8;
    public static final int EFFECTS_RELOAD = 9;
    public static final int EFFECT_SPAWN = 10;
    /** 服务端 {@code /viccolor stats} → 客户端打印粒子统计。 */
    public static final int STATS_REQUEST = 11;
    /** 服务端 {@code /viccolor gpu_audit} → 客户端打印 GPU sim 审计。 */
    public static final int GPU_AUDIT_REQUEST = 12;
    public static final int SEQUENCE_SPAWN = 13;
    public static final int PRESET_APPEND = 14;

    private VicParticleNetworking() {}

    private record Event(int type, byte[] bytes) {}

    static boolean local(ServerPlayer player) {
        return player.connection.connection.isMemoryConnection();
    }

    static boolean canSend(ServerPlayer player) {
        return local(player) || CHANNEL.isRemotePresent(player.connection.connection);
    }

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {
        CHANNEL.messageBuilder(Event.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((e, b) -> b.writeVarInt(e.type).writeBytes(e.bytes))
                .decoder(b -> {
                    int type = b.readVarInt();
                    byte[] bytes = new byte[b.readableBytes()];
                    b.readBytes(bytes);
                    return new Event(type, bytes);
                })
                .consumerMainThread((e, ctx) -> {
                    if (ctx.get().getNetworkManager().isConnected()) deliver(e);
                }).add();
        CHANNEL.messageBuilder(VicParticleNetworkMessages.VicParticleGivePresetItemPacket.class, 1,
                        NetworkDirection.PLAY_TO_SERVER)
                .encoder(VicParticleNetworkMessages.VicParticleGivePresetItemPacket::encode)
                .decoder(VicParticleNetworkMessages.VicParticleGivePresetItemPacket::decode)
                .consumerMainThread((msg, ctx) -> {
                    ServerPlayer player = ctx.get().getSender();
                    if (player != null) handleGivePresetItem(player, msg);
                }).add();
    }

    private static void deliver(Event event) {
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.wrappedBuffer(event.bytes));
        try {
            VicParticleClientPayload.handleClientPacket(event.type, b);
        } finally {
            b.release();
        }
    }

    private static void handleGivePresetItem(
            ServerPlayer player, VicParticleNetworkMessages.VicParticleGivePresetItemPacket msg) {
        if (!player.canUseGameMasterBlocks()) return;
        Optional<VicColorPreset> preset = ParticlePresetManager.getInstance().findByName(msg.presetName());
        if (preset.isEmpty()) {
            return;
        }
        ItemStack stack = VicColorPresetItem.createPresetStack(preset.get());
        if (!player.getInventory().add(stack.copy())) {
            player.drop(stack, false);
        }
    }

    private static Event snapshot(int type, FriendlyByteBuf source) {
        byte[] data = new byte[source.readableBytes()];
        source.getBytes(source.readerIndex(), data);
        return new Event(type, data);
    }

    public static void sendToAllPlayers(MinecraftServer server, int type, FriendlyByteBuf payload) {
        Event event = snapshot(type, payload);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, event);
    }

    public static void sendToPlayer(ServerPlayer player, int type, FriendlyByteBuf payload) {
        send(player, snapshot(type, payload));
    }

    private static void send(ServerPlayer player, Event event) {
        var connection = player.connection.connection;
        if (canSend(player)) {
            CHANNEL.sendTo(event, connection, NetworkDirection.PLAY_TO_CLIENT);
        }
    }
}
