// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.phys.Vec3;

/** 将 trail 语义参数编译为 shape 采样表达式。 */
public final class TrailAssetCompiler {

    private TrailAssetCompiler() {}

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
            case "ribbon" -> compileRibbon(ctx);
            case "smoke" -> compileSmoke(ctx);
            case "magic" -> compileMagic(ctx);
            case "laser" -> compileLaser(ctx);
            case "beam" -> compileBeam(ctx);
            case "lightning" -> compileLightning(ctx);
            default -> compileRibbon(ctx);
        };
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry unitLine(
            double length, int segments, String exprX, String exprY, String exprZ) {
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, 1d, segments, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileRibbon(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.TRAIL_RIBBON.dedicatedParams();
        double length = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double width = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int segments = VicParticleDedicatedArgs.integer(ctx, p[2]);
        String l = ShapeAssetCompilerSupport.fmt(length);
        String w = ShapeAssetCompilerSupport.fmt(width);
        String exprX = l + "*t_sample";
        String exprY = "0";
        String exprZ = w + "*sin(" + ShapeAssetCompilerSupport.TWO_PI + "*t_sample)";
        return unitLine(length, segments, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileSmoke(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.TRAIL_SMOKE.dedicatedParams();
        double length = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double width = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[2]);
        double fade = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        String l = ShapeAssetCompilerSupport.fmt(length);
        String w = ShapeAssetCompilerSupport.fmt(width * fade);
        String exprX = l + "*t_sample";
        String exprY = w + "*sin(2*t_sample)";
        String exprZ = w + "*cos(3*t_sample)";
        return unitLine(length, density, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileMagic(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.TRAIL_MAGIC.dedicatedParams();
        double length = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double width = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double twist = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        double glow = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        int segments = 48;
        String l = ShapeAssetCompilerSupport.fmt(length);
        String w = ShapeAssetCompilerSupport.fmt(width * glow);
        String angle = ShapeAssetCompilerSupport.fmt(twist) + "*t_sample*6.283185307179586";
        String exprX = l + "*t_sample";
        String exprY = w + "*sin(" + angle + ")";
        String exprZ = w + "*cos(" + angle + ")";
        return unitLine(length, segments, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileDirected(
            CommandContext<CommandSourceStack> ctx,
            VicParticleDedicatedParamDef directionDef,
            double length,
            int segments,
            double widthScale)
            throws CommandSyntaxException {
        ModelLocalVec3 dir = VicParticleDedicatedArgs.localVec3(ctx, directionDef);
        Vec3 v = VicParticleCommonTailReader.localOffset(dir);
        double mag = Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z);
        if (mag < 1e-6) {
            v = new Vec3(1d, 0d, 0d);
            mag = 1d;
        }
        double scale = length / mag;
        String exprX = ShapeAssetCompilerSupport.fmt(v.x * scale) + "*t_sample";
        String exprY = ShapeAssetCompilerSupport.fmt(v.y * scale) + "*t_sample";
        String exprZ = ShapeAssetCompilerSupport.fmt(v.z * scale) + "*t_sample";
        if (widthScale > 1e-6) {
            String w = ShapeAssetCompilerSupport.fmt(widthScale);
            exprY = exprY + "+" + w + "*sin(20*t_sample)";
            exprZ = exprZ + "+" + w + "*cos(20*t_sample)";
        }
        return unitLine(length, segments, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileLaser(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.TRAIL_LASER.dedicatedParams();
        double length = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double width = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        double pulse = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        return compileDirected(ctx, p[0], length, 64, width * (1d + pulse));
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileBeam(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.TRAIL_BEAM.dedicatedParams();
        double length = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double width = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        int duration = VicParticleDedicatedArgs.integer(ctx, p[3]);
        return compileDirected(ctx, p[0], length, Math.max(16, duration * 4), width);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileLightning(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.TRAIL_LIGHTNING.dedicatedParams();
        ModelLocalVec3 target = VicParticleDedicatedArgs.localVec3(ctx, p[0]);
        int branches = VicParticleDedicatedArgs.integer(ctx, p[1]);
        double jitter = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        int duration = VicParticleDedicatedArgs.integer(ctx, p[3]);
        Vec3 end = VicParticleCommonTailReader.localOffset(target);
        String j = ShapeAssetCompilerSupport.fmt(jitter);
        String freq = ShapeAssetCompilerSupport.fmt(Math.max(3, branches) * 5d);
        String exprX =
                ShapeAssetCompilerSupport.fmt(end.x)
                        + "*t_sample+"
                        + j
                        + "*sin("
                        + freq
                        + "*t_sample)";
        String exprY =
                ShapeAssetCompilerSupport.fmt(end.y)
                        + "*t_sample+"
                        + j
                        + "*cos("
                        + freq
                        + "*t_sample*1.3)";
        String exprZ =
                ShapeAssetCompilerSupport.fmt(end.z)
                        + "*t_sample+"
                        + j
                        + "*sin("
                        + freq
                        + "*t_sample*0.7)";
        return unitLine(end.length(), Math.max(24, duration * 6), exprX, exprY, exprZ);
    }
}
