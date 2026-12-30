// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Fabric 1.20.1 advertises a channel for each installed client receiver. */
final class FxPlatform {
    private FxPlatform() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(FxServer::endTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(FxServer::stopped);
    }

    static boolean canView(ServerPlayer viewer, int format) {
        return ServerPlayNetworking.canSend(viewer, FxPayload.channel(format));
    }

    static void send(ServerPlayer viewer, int format, FxPayload packet, float yaw) {
        var buffer = PacketByteBufs.create();
        FxPayload.encode(format, buffer, packet, yaw);
        ServerPlayNetworking.send(viewer, FxPayload.channel(format), buffer);
    }
}
