// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.VicColorMod;
import com.viccolor.viccolor.preset.VicColorItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DecorativeEndGatewayEvents {

    private DecorativeEndGatewayEvents() {}

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        var blockEntity = level.getBlockEntity(pos);
        if (!DecorativeEndGatewayAccess.isDecorative(blockEntity)) {
            return;
        }
        if (event.getPlayer() != null && event.getPlayer().isCreative()) {
            return;
        }
        ItemStack drop =
                DecorativeEndGatewayAccess.isSolid(blockEntity)
                        ? new ItemStack(VicColorItems.DECORATIVE_END_GATEWAY_SOLID_ITEM.get())
                        : new ItemStack(VicColorItems.DECORATIVE_END_GATEWAY_ITEM.get());
        ItemEntity itemEntity =
                new ItemEntity(
                        level,
                        pos.getX() + 0.5D,
                        pos.getY() + 0.5D,
                        pos.getZ() + 0.5D,
                        drop);
        itemEntity.setDefaultPickUpDelay();
        level.addFreshEntity(itemEntity);
    }
}
