// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;

public final class VicParticleClientNetworking {

    private VicParticleClientNetworking() {}

    public static void sendToServer(int type, FriendlyByteBuf payload) {
        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeVarInt(type);
        out.writeBytes(payload);
        ClientPlayNetworking.send(VicParticleNetworking.CHANNEL, out);
    }

    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(
                VicParticleNetworking.CHANNEL,
                (client, handler, buf, responseSender) -> {
                    int type = buf.readVarInt();
                    // 必须在回调返回前复制 payload：Fabric 会在回调结束后释放 buf，
                    // client.execute 异步执行时直接读 buf 会触发 refCnt: 0。
                    byte[] payload = new byte[buf.readableBytes()];
                    buf.readBytes(payload);
                    client.execute(() -> {
                        FriendlyByteBuf copy = PacketByteBufs.create();
                        copy.writeBytes(payload);
                        try {
                            if (client.getConnection() == handler) VicParticleClientPayload.handleClientPacket(type, copy);
                        } finally {
                            copy.release();
                        }
                    });
                });
    }

}
