// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 orbit 语义参数编译为 {@link VicParticleNetworkMessages.VicParticleShapeSpawnPacket}。 */
public final class OrbitAssetCompiler {

    private OrbitAssetCompiler() {}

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
            case "circle" -> compileCircle(ctx);
            case "orbit" -> compileOrbit(ctx);
            case "galaxy" -> compileGalaxy(ctx);
            case "dna" -> compileDna(ctx);
            case "helix" -> compileHelix(ctx);
            case "infinity" -> compileInfinity(ctx);
            default -> compileCircle(ctx);
        };
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileCircle(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        double radius =
                VicParticleDedicatedArgs.dbl(
                        ctx, VicParticleAssetDefinitions.ORBIT_CIRCLE.dedicatedParams()[0]);
        int density =
                VicParticleDedicatedArgs.integer(
                        ctx, VicParticleAssetDefinitions.ORBIT_CIRCLE.dedicatedParams()[1]);
        String plane =
                VicParticleDedicatedArgs.stringEnum(
                        ctx, VicParticleAssetDefinitions.ORBIT_CIRCLE.dedicatedParams()[2]);
        double phase =
                VicParticleDedicatedArgs.dbl(
                        ctx, VicParticleAssetDefinitions.ORBIT_CIRCLE.dedicatedParams()[3]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String exprX;
        String exprY;
        String exprZ;
        switch (plane) {
            case "xz" -> {
                exprX = r + "*cos(t_sample)";
                exprY = "0";
                exprZ = r + "*sin(t_sample)";
            }
            case "yz" -> {
                exprX = "0";
                exprY = r + "*cos(t_sample)";
                exprZ = r + "*sin(t_sample)";
            }
            default -> {
                exprX = r + "*cos(t_sample)";
                exprY = r + "*sin(t_sample)";
                exprZ = "0";
            }
        }
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                phase, phase + ShapeAssetCompilerSupport.TWO_PI, density, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileHelix(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.ORBIT_HELIX.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double pitch = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double height = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        double turns = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[4]);
        double end = Math.max(0.01, turns) * ShapeAssetCompilerSupport.TWO_PI;
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String exprX = r + "*cos(t_sample)";
        String exprZ = r + "*sin(t_sample)";
        String exprY =
                height > 0.001
                        ? ShapeAssetCompilerSupport.fmt(height)
                                + "*t_sample/("
                                + ShapeAssetCompilerSupport.fmt(end)
                                + ")"
                        : ShapeAssetCompilerSupport.fmt(pitch)
                                + "*t_sample/(2*3.141592653589793)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, end, density, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileOrbit(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.ORBIT_ORBIT.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double height = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String exprX = r + "*cos(t_sample)";
        String exprY = height > 0.001 ? ShapeAssetCompilerSupport.fmt(height) : r + "*sin(t_sample)";
        String exprZ = r + "*sin(t_sample)";
        if ("x".equals(VicParticleDedicatedArgs.stringEnum(ctx, p[3]))) {
            exprX = r + "*cos(t_sample)";
            exprY = r + "*sin(t_sample)";
            exprZ = height > 0.001 ? ShapeAssetCompilerSupport.fmt(height) : "0";
        } else if ("z".equals(VicParticleDedicatedArgs.stringEnum(ctx, p[3]))) {
            exprX = r + "*sin(t_sample)";
            exprY = r + "*cos(t_sample)";
            exprZ = height > 0.001 ? ShapeAssetCompilerSupport.fmt(height) : "0";
        }
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d, ShapeAssetCompilerSupport.TWO_PI, 32, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileGalaxy(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.ORBIT_GALAXY.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        int arms = Math.max(1, VicParticleDedicatedArgs.integer(ctx, p[1]));
        int density = VicParticleDedicatedArgs.integer(ctx, p[2]);
        double spin = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        double flatten = VicParticleDedicatedArgs.dbl(ctx, p[4]);
        double end = ShapeAssetCompilerSupport.TWO_PI * 3d;
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String f = ShapeAssetCompilerSupport.fmt(Math.max(0.05, flatten));
        String angle = arms + "*t_sample+" + ShapeAssetCompilerSupport.fmt(spin) + "*t_sample";
        String exprX =
                r
                        + "*("
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "-t_sample)/"
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "*"
                        + f
                        + "*cos("
                        + angle
                        + ")";
        String exprZ =
                r
                        + "*("
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "-t_sample)/"
                        + ShapeAssetCompilerSupport.fmt(end)
                        + "*sin("
                        + angle
                        + ")";
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, end, density, exprX, "0", exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileDna(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.ORBIT_DNA.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double pitch = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double turns = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[3]);
        double end = Math.max(0.5, turns) * ShapeAssetCompilerSupport.TWO_PI;
        String r = ShapeAssetCompilerSupport.fmt(radius);
        String exprX = r + "*cos(t_sample)";
        String exprZ = r + "*sin(t_sample)";
        String exprY =
                ShapeAssetCompilerSupport.fmt(pitch) + "*t_sample/(2*3.141592653589793)";
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, end, density, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileInfinity(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.ORBIT_INFINITY.dedicatedParams();
        double size = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[3]);
        double end = ShapeAssetCompilerSupport.TWO_PI;
        String a = ShapeAssetCompilerSupport.fmt(size);
        String exprX = a + "*cos(t_sample)/(1+sin(t_sample)*sin(t_sample))";
        String exprZ = a + "*sin(t_sample)*cos(t_sample)/(1+sin(t_sample)*sin(t_sample))";
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, end, density, exprX, "0", exprZ);
    }
}
