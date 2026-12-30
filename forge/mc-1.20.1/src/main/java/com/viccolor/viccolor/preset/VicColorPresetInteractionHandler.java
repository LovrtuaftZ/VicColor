// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.VicColorMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID)
public final class VicColorPresetInteractionHandler {

    private VicColorPresetInteractionHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack heldStack = event.getItemStack();
        if (VicColorPresetItem.getPreset(heldStack).isEmpty()) {
            return;
        }

        Player player = event.getEntity();
        BlockPos pos = event.getPos();
        Direction face = event.getFace();
        if (face == null) {
            return;
        }
        BlockHitResult hitResult = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        UseOnContext context = new UseOnContext(player, event.getHand(), hitResult);
        BlockPlaceContext placeContext = new BlockPlaceContext(context);

        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState clickedState = serverLevel.getBlockState(pos);
        if (!player.isSecondaryUseActive()) {
            InteractionResult blockUseResult = clickedState.use(serverLevel, player, event.getHand(), hitResult);
            if (blockUseResult.consumesAction()) {
                event.setCancellationResult(blockUseResult);
                event.setCanceled(true);
                return;
            }
        }
        if (!clickedState.canBeReplaced(placeContext)) {
            BlockPos placePos = pos.relative(face);
            if (!serverLevel.isInWorldBounds(placePos) || !serverLevel.getBlockState(placePos).canBeReplaced(placeContext)) {
                return;
            }
        }

        InteractionResult result = VicColorPresetItem.placePresetFromStack(context);
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }
}
