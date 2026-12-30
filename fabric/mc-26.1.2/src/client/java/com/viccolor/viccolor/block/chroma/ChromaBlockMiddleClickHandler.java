// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ChromaBlockMiddleClickHandler {

    private ChromaBlockMiddleClickHandler() {}

    /** MC 26.1：在 {@code keyPickItem} 按下且手持色度块时打开颜色编辑器。 */
    public static boolean shouldInterceptPickItem(Minecraft minecraft) {
        if (minecraft == null) {
            return false;
        }
        var window = minecraft.getWindow();
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL)) {
            return false;
        }
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null || minecraft.getOverlay() != null) {
            return false;
        }
        return resolveEditedHand(player) != null;
    }

    public static boolean holdsChromaBlockItem(Player player) {
        return player != null && resolveEditedHand(player) != null;
    }

    public static void openHeldItemEditor() {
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
