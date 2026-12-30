// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import net.minecraft.client.gui.components.MultilineTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(MultilineTextField.class)
public interface MultilineTextFieldAccessor {

    @Accessor("displayLines")
    List<?> viccolor$getDisplayLines();

    @Accessor("cursor")
    int viccolor$getCursor();

    @Accessor("selectCursor")
    int viccolor$getSelectCursor();
}
