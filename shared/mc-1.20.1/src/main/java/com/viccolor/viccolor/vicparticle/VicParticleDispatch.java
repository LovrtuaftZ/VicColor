// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.context.CommandContext;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages.VicParticlePresetReloadPacket;
import io.netty.buffer.Unpooled;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class VicParticleDispatch {
    private VicParticleDispatch() {}

    public static void broadcast(CommandContext<CommandSourceStack> ctx, int type, Consumer<FriendlyByteBuf> encode) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            encode.accept(buf);
            VicParticleNetworking.sendToAllPlayers(ctx.getSource().getServer(), type, buf);
        } finally {
            buf.release();
        }
    }

    public static void joined(ServerPlayer player) {
        if (!VicParticleNetworking.local(player)) syncPresets(List.of(player));
    }

    public static void reloadPresets(MinecraftServer server) {
        syncPresets(server.getPlayerList().getPlayers());
    }

    private static void syncPresets(Collection<ServerPlayer> players) {
        // Only command authors need the source of a preset. A local player already shares
        // the server's library, so do not replace it with a partial page on the render thread.
        var authors = players.stream()
                .filter(p -> p.hasPermissions(2) && !VicParticleNetworking.local(p))
                .filter(VicParticleNetworking::canSend)
                .toList();
        if (authors.isEmpty()) return;

        int kind = VicParticleNetworking.PRESET_RELOAD;
        var presets = ParticlePresetManager.getInstance().getAllPresets();
        for (var page : VicParticlePresetReloadPacket.pages(presets)) {
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                VicParticlePresetReloadPacket.encode(page, buffer);
                for (var player : authors) VicParticleNetworking.sendToPlayer(player, kind, buffer);
            } finally {
                buffer.release();
            }
            kind = VicParticleNetworking.PRESET_APPEND;
        }
    }
}
