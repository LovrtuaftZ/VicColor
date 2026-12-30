// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 plane 语义参数编译为 shape 采样表达式。 */
public final class PlaneAssetCompiler {

    private PlaneAssetCompiler() {}

    public static VicParticleNetworkMessages.VicParticleShapeSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        ShapeAssetCompilerSupport.ShapeGeometry shape = shapeFor(ctx, def);
        return ShapeAssetCompilerSupport.compileShapePacket(ctx, def, shape);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry shapeFor(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "shockwave" -> compileShockwave(ctx);
            case "magic_circle" -> compileMagicCircle(ctx);
            case "wave" -> compileWave(ctx);
            case "disk" -> compileDisk(ctx);
            case "rune" -> compileRune(ctx);
            default -> compileShockwave(ctx);
        };
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry ring(
            double radius, double thickness, int density, String exprY) {
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String t = ShapeAssetCompilerSupport.fmt(thickness);
        String exprX = "(" + r + "+" + t + "*sin(5*t_sample))*cos(t_sample)";
        String exprZ = "(" + r + "+" + t + "*sin(5*t_sample))*sin(t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, density, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileShockwave(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.PLANE_SHOCKWAVE.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double thickness = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int life = VicParticleDedicatedArgs.integer(ctx, p[3]);
        return ring(radius, thickness, Math.max(32, life * 4), "0");
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileMagicCircle(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.PLANE_MAGIC_CIRCLE.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double thickness = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double rotation = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        int runes = VicParticleDedicatedArgs.integer(ctx, p[3]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String t = ShapeAssetCompilerSupport.fmt(thickness);
        String rot = ShapeAssetCompilerSupport.fmt(rotation);
        String exprX =
                "("
                        + r
                        + "+"
                        + t
                        + "*sin("
                        + runes
                        + "*t_sample))*cos(t_sample+"
                        + rot
                        + ")";
        String exprY = "0";
        String exprZ =
                "("
                        + r
                        + "+"
                        + t
                        + "*sin("
                        + runes
                        + "*t_sample))*sin(t_sample+"
                        + rot
                        + ")";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, Math.max(64, runes * 16), exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileWave(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.PLANE_WAVE.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double amplitude = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double frequency = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        int rings = VicParticleDedicatedArgs.integer(ctx, p[3]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String a = ShapeAssetCompilerSupport.fmt(amplitude);
        String f = ShapeAssetCompilerSupport.fmt(frequency);
        String exprX = r + "*cos(t_sample)";
        String exprY = a + "*sin(" + f + "*t_sample)";
        String exprZ = r + "*sin(t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, Math.max(32, rings * 24), exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileDisk(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.PLANE_DISK.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double thickness = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double fill = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        double end = ShapeAssetCompilerSupport.TWO_PI * 2.5d;
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String f = ShapeAssetCompilerSupport.fmt(Math.max(0.1, fill));
        String exprX =
                r
                        + "*("
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "-t_sample)/"
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "*"
                        + f
                        + "*cos(t_sample)";
        String exprY = ShapeAssetCompilerSupport.fmt(thickness) + "*sin(t_sample)";
        String exprZ =
                r
                        + "*("
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "-t_sample)/"
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "*sin(t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, end, Math.max(64, (int) (radius * 40)), exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileRune(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.PLANE_RUNE.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        int pattern = Math.max(3, VicParticleDedicatedArgs.integer(ctx, p[1]));
        double rotation = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String rot = ShapeAssetCompilerSupport.fmt(rotation);
        String exprX =
                r
                        + "*(1+0.25*sin("
                        + pattern
                        + "*t_sample))*cos(t_sample+"
                        + rot
                        + ")";
        String exprY = "0";
        String exprZ =
                r
                        + "*(1+0.25*sin("
                        + pattern
                        + "*t_sample))*sin(t_sample+"
                        + rot
                        + ")";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, Math.max(48, pattern * 12), exprX, exprY, exprZ);
    }
}
