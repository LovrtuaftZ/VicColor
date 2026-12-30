// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.viccolor.viccolor.preset.VicColorItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Legacy no-collision block ({@code viccolor:decorative_end_gateway}). Prefer
 * {@link DecorativeEndGatewayItem} which places {@code minecraft:end_gateway} for shader parity.
 */
public class DecorativeEndGatewayBlock extends AbstractDecorativeEndGatewayBlock {

    public DecorativeEndGatewayBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected Item dropItem() {
        return VicColorItems.DECORATIVE_END_GATEWAY_ITEM;
    }
}
