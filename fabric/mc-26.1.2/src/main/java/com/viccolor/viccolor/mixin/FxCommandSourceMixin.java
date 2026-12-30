// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.viccolor.viccolor.vfx.FxOrigin;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CommandSourceStack.class)
abstract class FxCommandSourceMixin implements FxOrigin {
    @Shadow @Final private CommandSource source;
    @Unique private CommandSourceStack viccolor$origin;

    // Preserve one root reference. No UUID lookups or coordinate formatting until a VFX command runs.
    @ModifyReturnValue(method = "/^with/ desc=/CommandSourceStack;$/", at = @At("RETURN"))
    private CommandSourceStack viccolor$inheritOrigin(CommandSourceStack result) {
        if ((Object) this != result) {
            ((FxCommandSourceMixin) (Object) result).viccolor$origin =
                    viccolor$origin == null ? (CommandSourceStack) (Object) this : viccolor$origin;
        }
        return result;
    }

    @Override
    public String viccolor$owner() {
        if (viccolor$origin != null) return ((FxOrigin) viccolor$origin).viccolor$owner();
        CommandSourceStack root = (CommandSourceStack) (Object) this;
        if (root.getEntity() != null) return "entity/" + root.getEntity().getUUID();
        if (source == root.getServer() || root.getLevel() == null) return "server";
        return "block/" + root.getLevel().dimension().identifier() + "/" + BlockPos.containing(root.getPosition()).asLong();
    }
}
