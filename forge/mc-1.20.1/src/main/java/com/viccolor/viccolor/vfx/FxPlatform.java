// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Optional S2C channels let players with older versions join without decoding newer shapes. */
final class FxPlatform {
    private static final SimpleChannel[] CHANNELS = new SimpleChannel[FxDocument.VERSION];

    private FxPlatform() {}

    static void register() {
        for (int version = 1; version <= CHANNELS.length; version++) {
            final int format = version;
            String protocol = "viccolor-vfx-" + format;
            var channel = NetworkRegistry.ChannelBuilder.named(FxPayload.channel(format))
                    .networkProtocolVersion(() -> protocol)
                    .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(protocol))
                    .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(protocol))
                    .simpleChannel();
            channel.messageBuilder(FxPayload.V4.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                    .encoder((message, buffer) -> FxPayload.encode(format, buffer, message.state(), message.yaw()))
                    .decoder(buffer -> FxPayload.decode(format, buffer))
                    .consumerMainThread((message, context) -> {
                        if (context.get().getNetworkManager().isConnected()) FxPayload.deliver(message);
                    }).add();
            CHANNELS[format - 1] = channel;
        }
        MinecraftForge.EVENT_BUS.addListener(FxPlatform::serverTick);
        MinecraftForge.EVENT_BUS.addListener(FxPlatform::serverStopped);
    }

    private static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) FxServer.endTick(event.getServer());
    }

    private static void serverStopped(ServerStoppedEvent event) {
        FxServer.stopped(event.getServer());
    }

    static boolean canView(ServerPlayer viewer, int format) {
        var connection = viewer.connection.connection;
        return connection.isMemoryConnection() || CHANNELS[format - 1].isRemotePresent(connection);
    }

    static void send(ServerPlayer viewer, int format, FxPayload packet, float yaw) {
        CHANNELS[format - 1].sendTo(new FxPayload.V4(packet, yaw), viewer.connection.connection,
                NetworkDirection.PLAY_TO_CLIENT);
    }
}
