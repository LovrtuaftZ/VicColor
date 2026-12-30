// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.preset.VicColorPresetItem;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class VicParticleNetworking {

    public static final String PROTOCOL = "viccolor-vicparticle-15";
    public static final ResourceLocation CHANNEL =
            new ResourceLocation(VicColorFabric.MOD_ID, "vic_particle");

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

    static boolean local(ServerPlayer player) {
        return player.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    static boolean canSend(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, CHANNEL);
    }

    public static void registerPayloadHandlers() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                VicParticleDispatch.joined(handler.getPlayer()));
        ServerPlayNetworking.registerGlobalReceiver(
                CHANNEL,
                (server, player, handler, buf, responseSender) -> {
                    int type = buf.readVarInt();
                    if (type != GIVE_PRESET_ITEM) {
                        return;
                    }
                    VicParticleNetworkMessages.VicParticleGivePresetItemPacket msg =
                            VicParticleNetworkMessages.VicParticleGivePresetItemPacket.decode(buf);
                    server.execute(() -> handleGivePresetItem(player, msg));
                });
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

    public static void sendToAllPlayers(ServerPlayer source, int type, FriendlyByteBuf payload) {
        sendToAllPlayers(source.getServer(), type, payload);
    }

    public static void sendToAllPlayers(MinecraftServer server, int type, FriendlyByteBuf payload) {
        byte[] data = new byte[payload.readableBytes()];
        payload.getBytes(payload.readerIndex(), data);
        for (ServerPlayer player : PlayerLookup.all(server)) {
            if (canSend(player)) sendToPlayer(player, type, data);
        }
    }

    public static void sendToPlayer(ServerPlayer player, int type, FriendlyByteBuf payload) {
        byte[] data = new byte[payload.readableBytes()];
        payload.getBytes(payload.readerIndex(), data);
        sendToPlayer(player, type, data);
    }

    private static void sendToPlayer(ServerPlayer player, int type, byte[] data) {
        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeVarInt(type);
        if (data.length > 0) {
            out.writeBytes(data);
        }
        ServerPlayNetworking.send(player, CHANNEL, out);
    }
}
