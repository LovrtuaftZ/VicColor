// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.commands.CommandSourceStack;

/** Captured before 'execute as/at/in' can change the entity, location or dimension. */
public interface FxOrigin {
    String viccolor$owner();

    static String of(CommandSourceStack source) {
        if (source instanceof FxOrigin origin) return origin.viccolor$owner();
        throw new FxError("owner", "owner");
    }
}
