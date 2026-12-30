// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandArgs;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacing;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacingEntityArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 文本类 HUD 共用：{@code font} 之后的 {@code facingYaw}/{@code facingPitch}/{@code facingEntity}。
 * {@code facingPitch} 为 yaw 后的局部横向 tilt，非世界 X 轴 pitch。 */
public final class VicParticleTextFacingParams {

    public static final VicParticleDedicatedParamDef FACING_YAW =
            VicParticleDedicatedParamDef.dbl("facingYaw", 0);
    public static final VicParticleDedicatedParamDef FACING_PITCH =
            VicParticleDedicatedParamDef.dbl("facingPitch", 0);
    public static final VicParticleDedicatedParamDef FACING_ENTITY =
            VicParticleDedicatedParamDef.facingEntity("facingEntity");

    public static final VicParticleDedicatedParamDef[] EARLY_PREFIX = {
        FACING_YAW, FACING_PITCH, FACING_ENTITY
    };

    private VicParticleTextFacingParams() {}

    public static VicParticleTextFacing.Spec resolve(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        Entity entity =
                VicParticleTextFacingEntityArgumentType.resolveEntity(ctx, FACING_ENTITY.name());
        if (entity != null) {
            Vec3 origin = VicParticleCommandArgs.resolvedTextOrigin(ctx);
            double targetY = entity.getY() + entity.getBbHeight() * 0.5d;
            double[] angles =
                    VicParticleTextFacing.lookAt(
                            origin.x,
                            origin.y,
                            origin.z,
                            entity.getX(),
                            targetY,
                            entity.getZ());
            return new VicParticleTextFacing.Spec(angles[0], angles[1]);
        }
        double yawDeg = VicParticleDedicatedArgs.dbl(ctx, FACING_YAW);
        double pitchDeg = VicParticleDedicatedArgs.dbl(ctx, FACING_PITCH);
        return new VicParticleTextFacing.Spec(Math.toRadians(yawDeg), Math.toRadians(pitchDeg));
    }
}
