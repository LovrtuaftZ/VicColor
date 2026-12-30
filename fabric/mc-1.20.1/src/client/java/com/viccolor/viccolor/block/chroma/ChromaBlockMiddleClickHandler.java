// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ChromaBlockMiddleClickHandler {

    private ChromaBlockMiddleClickHandler() {}

    public static boolean handleMiddleClick() {
        if (!shouldOverrideMiddleClick()) {
            return false;
        }
        openHeldItemEditor();
        return true;
    }

    private static boolean shouldOverrideMiddleClick() {
        if (Screen.hasControlDown()) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null || minecraft.getOverlay() != null) {
            return false;
        }
        return resolveEditedHand(player) != null;
    }

    private static void openHeldItemEditor() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        InteractionHand hand = resolveEditedHand(player);
        if (hand == null) {
            return;
        }

        minecraft.setScreen(new ChromaBlockEditScreen(hand));
    }

    private static InteractionHand resolveEditedHand(Player player) {
        if (ChromaBlockItemData.isChromaBlockItem(player.getMainHandItem())) {
            return InteractionHand.MAIN_HAND;
        }
        if (ChromaBlockItemData.isChromaBlockItem(player.getOffhandItem())) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }
}
