// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** Presets use ordinary item icons. Both sides must intercept a marked stack before vanilla item use. */
public final class VicColorPresetInteractionHandler {
    private VicColorPresetInteractionHandler() {}

    public static void register() {
        UseBlockCallback.EVENT.register(VicColorPresetInteractionHandler::onUseBlock);
    }

    private static InteractionResult onUseBlock(
            Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        if (!VicColorPresetItem.isPresetStack(player.getItemInHand(hand))) return InteractionResult.PASS;
        if (!player.canUseGameMasterBlocks()) return InteractionResult.FAIL;
        // Fabric forwards SUCCESS to the server. Only the server resolves and writes the actual command.
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        if (!world.mayInteract(player, hit.getBlockPos())) return InteractionResult.FAIL;
        if (!player.isSecondaryUseActive()) {
            var clicked = world.getBlockState(hit.getBlockPos());
            var result = clicked.useWithoutItem(world, player, hit);
            if (result.consumesAction()) return result;
        }
        return VicColorPresetItem.placePresetFromStack(new UseOnContext(player, hand, hit));
    }
}
