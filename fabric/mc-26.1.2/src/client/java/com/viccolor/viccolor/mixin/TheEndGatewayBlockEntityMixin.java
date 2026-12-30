// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.mixin;

import com.viccolor.viccolor.block.DecorativeEndGatewayAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TheEndGatewayBlockEntity.class)
public class TheEndGatewayBlockEntityMixin implements DecorativeEndGatewayAccess {

    @Unique
    private static final String DECORATIVE_TAG = "viccolor:Decorative";

    @Unique
    private static final String SOLID_TAG = "viccolor:Solid";

    @Unique
    private boolean viccolor$decorative;

    @Unique
    private boolean viccolor$solid;

    @Override
    public boolean viccolor$isDecorative() {
        return viccolor$decorative;
    }

    @Override
    public void viccolor$setDecorative(boolean decorative) {
        this.viccolor$decorative = decorative;
    }

    @Override
    public boolean viccolor$isSolid() {
        return viccolor$solid;
    }

    @Override
    public void viccolor$setSolid(boolean solid) {
        this.viccolor$solid = solid;
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void viccolor$saveDecorative(ValueOutput view, CallbackInfo ci) {
        if (viccolor$decorative) {
            view.putBoolean(DECORATIVE_TAG, true);
        }
        if (viccolor$solid) {
            view.putBoolean(SOLID_TAG, true);
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void viccolor$loadDecorative(ValueInput view, CallbackInfo ci) {
        viccolor$decorative = view.getBooleanOr(DECORATIVE_TAG, false);
        viccolor$solid = view.getBooleanOr(SOLID_TAG, false);
    }

    @Inject(method = "setExitPosition", at = @At("HEAD"), cancellable = true)
    private void viccolor$blockExitPortal(BlockPos exitPortal, boolean exactTeleport, CallbackInfo ci) {
        if (viccolor$decorative) {
            ci.cancel();
        }
    }

    @Inject(method = "teleportTick", at = @At("HEAD"), cancellable = true)
    private static void viccolor$decorativeTeleportTick(
            Level level,
            BlockPos pos,
            BlockState state,
            TheEndGatewayBlockEntity blockEntity,
            CallbackInfo ci) {
        if (DecorativeEndGatewayAccess.isDecorative(blockEntity)) {
            TheEndGatewayBlockEntity.beamAnimationTick(level, pos, state, blockEntity);
            ci.cancel();
        }
    }
}
