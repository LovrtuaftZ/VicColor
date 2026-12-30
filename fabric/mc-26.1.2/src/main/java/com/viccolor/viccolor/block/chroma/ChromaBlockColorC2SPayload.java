// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.VicColorFabric;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

public record ChromaBlockColorC2SPayload(InteractionHand hand, ChromaColorSelection selection)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ChromaBlockColorC2SPayload> ID =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(VicColorFabric.MOD_ID, "chroma_item_color"));

    public static final StreamCodec<FriendlyByteBuf, ChromaBlockColorC2SPayload> CODEC = StreamCodec.ofMember(
            (payload, buf) -> {
                buf.writeEnum(payload.hand);
                ChromaBlockColorNetworking.writeSelection(buf, payload.selection);
            },
            buf -> new ChromaBlockColorC2SPayload(buf.readEnum(InteractionHand.class), ChromaBlockColorNetworking.readSelection(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
