// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3;
import com.viccolor.viccolor.vicparticle.VicParticleSingleOrbitSpec;
import com.viccolor.viccolor.vicparticle.VicParticleTransformSpec;
import net.minecraft.commands.CommandSourceStack;

/** P8 Asset 内置变换：无通用公转/自转尾，由各二级命令专用参数决定。 */
public final class VicParticleAssetTransforms {

    private VicParticleAssetTransforms() {}

    public static VicParticleTransformSpec identityShape(double prefixScale) {
        return new VicParticleTransformSpec(
                ModelLocalVec3.allDefault(),
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                ModelLocalVec3.allDefault(),
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                prefixScale,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d);
    }

    public static VicParticleSingleOrbitSpec identitySingle() {
        return new VicParticleSingleOrbitSpec(
                ModelLocalVec3.allDefault(),
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d);
    }

    public static VicParticleSingleOrbitSpec singleDrift(double vx, double vy, double vz) {
        return new VicParticleSingleOrbitSpec(
                ModelLocalVec3.allDefault(),
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                vx,
                vy,
                vz);
    }

    public static VicParticleTransformSpec forShapeAsset(
            CommandContext<CommandSourceStack> ctx,
            VicParticleAssetSubStyleDef def,
            double prefixScale)
            throws CommandSyntaxException {
        if ("orbit".equals(def.id()) && def.category() == VicParticleAssetCategory.ORBIT) {
            return orbitSpinTransform(ctx, prefixScale);
        }
        return identityShape(prefixScale);
    }

    private static VicParticleTransformSpec orbitSpinTransform(
            CommandContext<CommandSourceStack> ctx, double prefixScale)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.ORBIT_ORBIT.dedicatedParams();
        double angularSpeed = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        String axis = VicParticleDedicatedArgs.stringEnum(ctx, p[3]);
        String direction = VicParticleDedicatedArgs.stringEnum(ctx, p[4]);
        double speed = "ccw".equals(direction) ? -angularSpeed : angularSpeed;
        double orbitRotSpeedX = 0d;
        double orbitRotSpeedY = 0d;
        double orbitRotSpeedZ = 0d;
        switch (axis) {
            case "x" -> orbitRotSpeedX = speed;
            case "z" -> orbitRotSpeedZ = speed;
            default -> orbitRotSpeedY = speed;
        }
        return new VicParticleTransformSpec(
                ModelLocalVec3.allDefault(),
                0d,
                0d,
                0d,
                0d,
                0d,
                0d,
                ModelLocalVec3.allDefault(),
                0d,
                0d,
                0d,
                orbitRotSpeedX,
                orbitRotSpeedY,
                orbitRotSpeedZ,
                prefixScale,
                0d,
                0d,
                0d,
                0d,
                0d,
                0d);
    }
}
