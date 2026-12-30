// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;



import com.viccolor.viccolor.VicColorFabric;

import io.netty.buffer.Unpooled;

import net.minecraft.network.FriendlyByteBuf;

import net.minecraft.network.codec.StreamCodec;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.minecraft.resources.Identifier;



public record VicParticleC2SPayload(int messageType, byte[] data) implements CustomPacketPayload {



    public static final CustomPacketPayload.Type<VicParticleC2SPayload> ID =

            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, "vic_particle_c2s"));



    public static final StreamCodec<FriendlyByteBuf, VicParticleC2SPayload> CODEC = StreamCodec.ofMember(

            (payload, buf) -> {

                buf.writeVarInt(payload.messageType);

                buf.writeByteArray(payload.data);

            },

            buf -> new VicParticleC2SPayload(buf.readVarInt(), buf.readByteArray()));



    @Override

    public Type<? extends CustomPacketPayload> type() {

        return ID;

    }



    public static FriendlyByteBuf decodePayload(VicParticleC2SPayload payload) {

        return new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data));

    }

}


