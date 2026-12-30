// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.viccolor.viccolor.VicColorFabric;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class ChromaBlockColorNetworking {

    public static final ResourceLocation CHANNEL =
            new ResourceLocation(VicColorFabric.MOD_ID, "chroma_item_color");

    private ChromaBlockColorNetworking() {}

    public static void registerServerReceiver() {
        ServerPlayNetworking.registerGlobalReceiver(
                CHANNEL,
                (server, player, handler, buf, responseSender) -> {
                    InteractionHand hand = buf.readEnum(InteractionHand.class);
                    ChromaColorSelection selection = decodeSelection(buf);
                    server.execute(() -> applySelection(player, hand, selection));
                });
    }

    public static FriendlyByteBuf encodeSelection(InteractionHand hand, ChromaColorSelection selection) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeEnum(hand);
        writeSelection(buf, selection);
        return buf;
    }

    public static void applySelection(ServerPlayer player, InteractionHand hand, ChromaColorSelection selection) {
        ItemStack stack = player.getItemInHand(hand);
        if (!ChromaBlockItemData.isChromaBlockItem(stack)) {
            return;
        }
        ChromaBlockItemData.setColorSelection(stack, selection);
    }

    private static void writeSelection(FriendlyByteBuf buf, ChromaColorSelection selection) {
        buf.writeBoolean(selection.isCustom());
        if (selection.isCustom()) {
            buf.writeVarInt(selection.getRgb());
            return;
        }
        buf.writeEnum(selection.getPreset());
    }

    private static ChromaColorSelection decodeSelection(FriendlyByteBuf buf) {
        if (buf.readBoolean()) {
            return ChromaColorSelection.custom(buf.readVarInt());
        }
        return ChromaColorSelection.preset(buf.readEnum(ChromaVariant.class));
    }
}
