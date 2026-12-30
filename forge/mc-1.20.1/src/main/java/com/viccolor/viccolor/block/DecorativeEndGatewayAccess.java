// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;

public interface DecorativeEndGatewayAccess {

    boolean viccolor$isDecorative();

    void viccolor$setDecorative(boolean decorative);

    boolean viccolor$isSolid();

    void viccolor$setSolid(boolean solid);

    static void mark(BlockEntity blockEntity) {
        if (blockEntity instanceof DecorativeEndGatewayAccess access) {
            access.viccolor$setDecorative(true);
        }
    }

    static void markSolid(BlockEntity blockEntity) {
        if (blockEntity instanceof DecorativeEndGatewayAccess access) {
            access.viccolor$setDecorative(true);
            access.viccolor$setSolid(true);
        }
    }

    static boolean isDecorative(BlockEntity blockEntity) {
        return blockEntity instanceof DecorativeEndGatewayAccess access && access.viccolor$isDecorative();
    }

    static boolean isSolid(BlockEntity blockEntity) {
        return blockEntity instanceof DecorativeEndGatewayAccess access
                && access.viccolor$isDecorative()
                && access.viccolor$isSolid();
    }

    /** @deprecated use {@link #mark(BlockEntity)} */
    @Deprecated
    static void mark(TheEndGatewayBlockEntity blockEntity) {
        mark((BlockEntity) blockEntity);
    }

    /** @deprecated use {@link #isDecorative(BlockEntity)} */
    @Deprecated
    static boolean isDecorative(TheEndGatewayBlockEntity blockEntity) {
        return isDecorative((BlockEntity) blockEntity);
    }
}
