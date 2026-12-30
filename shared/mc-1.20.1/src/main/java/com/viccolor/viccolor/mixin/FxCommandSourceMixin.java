// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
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
    @Inject(method = {"withEntity", "withPosition", "withRotation", "withLevel", "withSource",
            "withAnchor", "withSuppressedOutput", "withPermission", "withMaximumPermission",
            "withSigningContext", "withChatMessageChainer", "withReturnValueConsumer",
            "withCallback(Lcom/mojang/brigadier/ResultConsumer;)Lnet/minecraft/commands/CommandSourceStack;",
            "withCallback(Lcom/mojang/brigadier/ResultConsumer;Ljava/util/function/BinaryOperator;)Lnet/minecraft/commands/CommandSourceStack;"},
            at = @At("RETURN"))
    private void viccolor$inheritOrigin(CallbackInfoReturnable<CommandSourceStack> callback) {
        CommandSourceStack result = callback.getReturnValue();
        if ((Object) this != result) {
            ((FxCommandSourceMixin) (Object) result).viccolor$origin =
                    viccolor$origin == null ? (CommandSourceStack) (Object) this : viccolor$origin;
        }
    }

    @Override
    public String viccolor$owner() {
        if (viccolor$origin != null) return ((FxOrigin) viccolor$origin).viccolor$owner();
        CommandSourceStack root = (CommandSourceStack) (Object) this;
        if (root.getEntity() != null) return "entity/" + root.getEntity().getUUID();
        if (source == root.getServer() || root.getLevel() == null) return "server";
        return "block/" + root.getLevel().dimension().location() + "/" + BlockPos.containing(root.getPosition()).asLong();
    }
}
