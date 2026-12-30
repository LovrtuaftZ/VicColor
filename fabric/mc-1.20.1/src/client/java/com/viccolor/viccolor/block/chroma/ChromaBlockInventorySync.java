// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class ChromaBlockInventorySync {

    private ChromaBlockInventorySync() {}

    public static void applyEditedStack(Minecraft minecraft, InteractionHand hand, ItemStack stack) {
        ItemStack copy = stack.copy();
        ChromaColorSelection selection = ChromaBlockItemData.getColorSelection(copy);
        minecraft.player.setItemInHand(hand, copy);

        if (minecraft.getSingleplayerServer() != null) {
            ServerPlayer serverPlayer =
                    minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
            if (serverPlayer != null) {
                ChromaBlockColorNetworking.applySelection(serverPlayer, hand, selection);
            }
        }

        ClientPlayNetworking.send(ChromaBlockColorNetworking.CHANNEL, ChromaBlockColorNetworking.encodeSelection(hand, selection));
    }
}
