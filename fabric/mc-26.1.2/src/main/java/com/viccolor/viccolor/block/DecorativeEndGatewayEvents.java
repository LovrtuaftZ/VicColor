// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.preset.VicColorItems;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class DecorativeEndGatewayEvents {

    private DecorativeEndGatewayEvents() {}

    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register(
                (world, player, pos, state, blockEntity) -> {
                    if (world.isClientSide() || !(world instanceof ServerLevel level)) {
                        return true;
                    }
                    if (!DecorativeEndGatewayAccess.isDecorative(blockEntity)) {
                        return true;
                    }
                    if (player != null && player.isCreative()) {
                        return true;
                    }
                    ItemStack drop =
                            DecorativeEndGatewayAccess.isSolid(blockEntity)
                                    ? new ItemStack(VicColorItems.DECORATIVE_END_GATEWAY_SOLID_ITEM)
                                    : new ItemStack(VicColorItems.DECORATIVE_END_GATEWAY_ITEM);
                    ItemEntity itemEntity =
                            new ItemEntity(
                                    level,
                                    pos.getX() + 0.5D,
                                    pos.getY() + 0.5D,
                                    pos.getZ() + 0.5D,
                                    drop);
                    itemEntity.setDefaultPickUpDelay();
                    level.addFreshEntity(itemEntity);
                    return true;
                });
    }
}
