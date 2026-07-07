package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.preset.VicColorPresetItem;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class VicParticleNetworking {

    public static final String PROTOCOL = "viccolor-vicparticle-15";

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

    private VicParticleNetworking() {}

    public static void registerPayloadHandlers() {
        ServerPlayNetworking.registerGlobalReceiver(
                VicParticleC2SPayload.ID,
                (payload, context) -> {
                    if (payload.messageType() != GIVE_PRESET_ITEM) {
                        return;
                    }
                    FriendlyByteBuf buf = VicParticleC2SPayload.decodePayload(payload);
                    try {
                        VicParticleNetworkMessages.VicParticleGivePresetItemPacket msg =
                                VicParticleNetworkMessages.VicParticleGivePresetItemPacket.decode(buf);
                        context.server().execute(() -> handleGivePresetItem(context.player(), msg));
                    } finally {
                        buf.release();
                    }
                });
    }

    private static void handleGivePresetItem(
            ServerPlayer player, VicParticleNetworkMessages.VicParticleGivePresetItemPacket msg) {
        Optional<VicColorPreset> preset = ParticlePresetManager.getInstance().findByName(msg.presetName());
        if (preset.isEmpty()) {
            return;
        }
        ItemStack stack = VicColorPresetItem.createPresetStack(preset.get());
        if (!player.getInventory().add(stack.copy())) {
            player.drop(stack, false);
        }
    }

    public static void sendToAllPlayers(ServerPlayer source, int type, FriendlyByteBuf payload) {
        sendToAllPlayers(source.level().getServer(), type, payload);
    }

    public static void sendToAllPlayers(MinecraftServer server, int type, FriendlyByteBuf payload) {
        byte[] data = copyReadableBytes(payload);
        for (ServerPlayer player : PlayerLookup.all(server)) {
            sendToPlayer(player, type, data);
        }
    }

    public static void sendToPlayer(ServerPlayer player, int type, FriendlyByteBuf payload) {
        sendToPlayer(player, type, copyReadableBytes(payload));
    }

    private static void sendToPlayer(ServerPlayer player, int type, byte[] data) {
        ServerPlayNetworking.send(player, new VicParticleS2CPayload(type, data));
    }

    private static byte[] copyReadableBytes(FriendlyByteBuf payload) {
        byte[] data = new byte[payload.readableBytes()];
        payload.getBytes(payload.readerIndex(), data);
        return data;
    }

    public static FriendlyByteBuf createPayloadBuffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }
}
