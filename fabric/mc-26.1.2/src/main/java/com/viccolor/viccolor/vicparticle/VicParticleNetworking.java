// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.context.CommandContext;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.preset.VicColorPresetItem;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;

public final class VicParticleNetworking {

    public static final String PROTOCOL = "viccolor-vicparticle-16";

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
    /** 1080p 友好的 PNG 序列贴图面片播放。 */
    public static final int SEQUENCE_SPAWN = 13;
    public static final int PRESET_APPEND = 14;

    private VicParticleNetworking() {}

    /** Send a detached payload. The scratch buffer is never owned by the network layer. */
    public static void broadcast(CommandContext<CommandSourceStack> ctx, int type, Consumer<FriendlyByteBuf> encoder) {
        FriendlyByteBuf payload = createPayloadBuffer();
        try {
            encoder.accept(payload);
            sendToAllPlayers(ctx.getSource().getServer(), type, payload);
        } finally {
            payload.release();
        }
    }

    public static void registerPayloadHandlers() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!server.isSingleplayerOwner(handler.getPlayer().nameAndId())) {
                syncPresets(List.of(handler.getPlayer()));
            }
        });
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

    public static void reloadPresets(MinecraftServer server) {
        syncPresets(PlayerLookup.all(server));
    }

    private static void syncPresets(java.util.Collection<ServerPlayer> players) {
        // Particle visuals are broadcast. The preset source is only for permitted authors.
        var authors = players.stream()
                .filter(player -> player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .filter(player -> ServerPlayNetworking.canSend(player, VicParticleS2CPayload.ID))
                .toList();
        if (authors.isEmpty()) return;
        int type = PRESET_RELOAD;
        var presets = ParticlePresetManager.getInstance().getAllPresets();
        for (var page : VicParticleNetworkMessages.VicParticlePresetReloadPacket.pages(presets)) {
            FriendlyByteBuf buffer = createPayloadBuffer();
            try {
                VicParticleNetworkMessages.VicParticlePresetReloadPacket.encode(page, buffer);
                byte[] data = copyReadableBytes(buffer);
                for (var player : authors) sendToPlayer(player, type, data);
            } finally {
                buffer.release();
            }
            type = PRESET_APPEND;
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
