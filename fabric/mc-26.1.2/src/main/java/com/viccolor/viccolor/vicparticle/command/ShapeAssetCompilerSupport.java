// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandArgs;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleTransformSpec;
import net.minecraft.commands.CommandSourceStack;

/** 共享 shape 几何采样与 {@link VicParticleNetworkMessages.VicParticleShapeSpawnPacket} 编译。 */
public final class ShapeAssetCompilerSupport {

    public static final double TWO_PI = 6.283185307179586d;

    private ShapeAssetCompilerSupport() {}

    public record ShapeGeometry(
            double sampleStart,
            double sampleEnd,
            int sampleRate,
            String exprX,
            String exprY,
            String exprZ) {}

    public static String fmt(double value) {
        if (Math.rint(value) == value) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    public static VicParticleNetworkMessages.VicParticleShapeSpawnPacket compileShapePacket(
            CommandContext<CommandSourceStack> ctx,
            VicParticleAssetSubStyleDef def,
            ShapeGeometry shape)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveShape(ctx);
        String[] color = prefix.shapeColor().channels();
        VicParticleTimingArgs timing = VicParticleTimingArgs.resolve(ctx);
        VicParticleTransformSpec transform =
                VicParticleAssetTransforms.forShapeAsset(ctx, def, prefix.scale());

        return new VicParticleNetworkMessages.VicParticleShapeSpawnPacket(
                prefix.particleId(),
                prefix.origin().x,
                prefix.origin().y,
                prefix.origin().z,
                timing.lifetime(),
                VicParticleCommandArgs.speedScale(ctx),
                shape.sampleStart(),
                shape.sampleEnd(),
                shape.sampleRate(),
                shape.exprX(),
                shape.exprY(),
                shape.exprZ(),
                color[0],
                color[1],
                color[2],
                color[3],
                color[4],
                color[5],
                color[6],
                color[7],
                timing.drawDuration(),
                timing.fadeDuration(),
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                transform,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH);
    }
}
