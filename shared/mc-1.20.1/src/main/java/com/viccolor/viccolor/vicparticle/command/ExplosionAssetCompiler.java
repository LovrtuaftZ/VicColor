// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 explosion 语义参数编译为 shape 采样表达式。 */
public final class ExplosionAssetCompiler {

    private ExplosionAssetCompiler() {}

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
            case "sphere" -> compileSphere(ctx);
            case "ring" -> compileRing(ctx);
            case "heart" -> compileHeart(ctx);
            case "cube" -> compileCube(ctx);
            case "star" -> compileStar(ctx);
            case "random" -> compileRandom(ctx);
            default -> compileSphere(ctx);
        };
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileSphere(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EXPLOSION_SPHERE.dedicatedParams();
        int count = VicParticleDedicatedArgs.integer(ctx, p[0]);
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String exprX = r + "*cos(t_sample)*cos(2.4*t_sample)";
        String exprY = r + "*sin(t_sample)";
        String exprZ = r + "*cos(t_sample)*sin(2.4*t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, count, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileRing(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EXPLOSION_RING.dedicatedParams();
        int count = VicParticleDedicatedArgs.integer(ctx, p[0]);
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double thickness = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String t = ShapeAssetCompilerSupport.fmt(thickness);
        String exprX = "(" + r + "+" + t + "*sin(3*t_sample))*cos(t_sample)";
        String exprY = "0";
        String exprZ = "(" + r + "+" + t + "*sin(3*t_sample))*sin(t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, count, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileHeart(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EXPLOSION_HEART.dedicatedParams();
        int count = VicParticleDedicatedArgs.integer(ctx, p[0]);
        double size = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double fill = VicParticleDedicatedArgs.dbl(ctx, p[4]);
        String s = ShapeAssetCompilerSupport.fmt(size * Math.max(0.1, fill));
        String exprX = s + "*sin(t_sample)*sin(t_sample)*sin(t_sample)";
        String exprY =
                s
                        + "*(13*cos(t_sample)-5*cos(2*t_sample)-2*cos(3*t_sample)-cos(4*t_sample))/16";
        String exprZ = "0";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, count, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileCube(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EXPLOSION_CUBE.dedicatedParams();
        int count = VicParticleDedicatedArgs.integer(ctx, p[0]);
        double size = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        String s = ShapeAssetCompilerSupport.fmt(size);
        String exprX = s + "*cos(t_sample)";
        String exprY = s + "*cos(2*t_sample)";
        String exprZ = s + "*cos(3*t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, count, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileStar(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EXPLOSION_STAR.dedicatedParams();
        int count = VicParticleDedicatedArgs.integer(ctx, p[0]);
        double size = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int points = Math.max(3, VicParticleDedicatedArgs.integer(ctx, p[2]));
        String s = ShapeAssetCompilerSupport.fmt(size);
        String exprX =
                s
                        + "*(1+0.45*cos("
                        + points
                        + "*t_sample))*cos(t_sample)";
        String exprY = "0";
        String exprZ =
                s
                        + "*(1+0.45*cos("
                        + points
                        + "*t_sample))*sin(t_sample)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, count, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileRandom(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EXPLOSION_RANDOM.dedicatedParams();
        int count = VicParticleDedicatedArgs.integer(ctx, p[0]);
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double spread = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String sp = ShapeAssetCompilerSupport.fmt(spread);
        String exprX = r + "*sin(12.9898*t_sample)*cos(78.233*t_sample)*" + sp;
        String exprY = r + "*sin(39.3468*t_sample)*" + sp;
        String exprZ = r + "*cos(11.1234*t_sample)*sin(45.6789*t_sample)*" + sp;
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, count, exprX, exprY, exprZ);
    }
}
