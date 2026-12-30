// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class ChromaBlockColorNetworking {

    private ChromaBlockColorNetworking() {}

    public static void registerServerReceiver() {
        ServerPlayNetworking.registerGlobalReceiver(
                ChromaBlockColorC2SPayload.ID,
                (payload, context) -> context.server().execute(
                        () -> applySelection(context.player(), payload.hand(), payload.selection())));
    }

    public static void applySelection(ServerPlayer player, InteractionHand hand, ChromaColorSelection selection) {
        ItemStack stack = player.getItemInHand(hand);
        if (!ChromaBlockItemData.isChromaBlockItem(stack)) {
            return;
        }
        ChromaBlockItemData.setColorSelection(stack, selection);
    }

    public static void writeSelection(FriendlyByteBuf buf, ChromaColorSelection selection) {
        buf.writeBoolean(selection.isCustom());
        if (selection.isCustom()) {
            buf.writeVarInt(selection.getRgb());
            return;
        }
        buf.writeEnum(selection.getPreset());
    }

    public static ChromaColorSelection readSelection(FriendlyByteBuf buf) {
        if (buf.readBoolean()) {
            return ChromaColorSelection.custom(buf.readVarInt());
        }
        return ChromaColorSelection.preset(buf.readEnum(ChromaVariant.class));
    }
}
