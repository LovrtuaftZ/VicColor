// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.phys.Vec3;

/** 将 curve 语义参数编译为 shape 采样表达式。 */
public final class CurveAssetCompiler {

    private CurveAssetCompiler() {}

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
            case "line" -> compileLine(ctx);
            case "arc" -> compileArc(ctx);
            case "bezier" -> compileBezier(ctx);
            case "spline" -> compileSpline(ctx);
            case "polyline" -> compilePolyline(ctx);
            default -> compileLine(ctx);
        };
    }

    private static Vec3 localVec(CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def)
            throws CommandSyntaxException {
        return VicParticleCommonTailReader.localOffset(VicParticleDedicatedArgs.localVec3(ctx, def));
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry lineBetween(
            Vec3 end, int density) {
        String exprX = ShapeAssetCompilerSupport.fmt(end.x) + "*t_sample";
        String exprY = ShapeAssetCompilerSupport.fmt(end.y) + "*t_sample";
        String exprZ = ShapeAssetCompilerSupport.fmt(end.z) + "*t_sample";
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, 1d, density, exprX, exprY, exprZ);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileLine(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.CURVE_LINE.dedicatedParams();
        Vec3 end = localVec(ctx, p[0]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[1]);
        return lineBetween(end, density);
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileArc(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.CURVE_ARC.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double startAngle = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double endAngle = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        String plane = VicParticleDedicatedArgs.stringEnum(ctx, p[3]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[4]);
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
        return new ShapeAssetCompilerSupport.ShapeGeometry(startAngle, endAngle, density, exprX, exprY, exprZ);
    }

    private static String bezierAxis(double p1, double p2, double p3) {
        String c1 = ShapeAssetCompilerSupport.fmt(3d * p1);
        String c2 = ShapeAssetCompilerSupport.fmt(3d * p2);
        String c3 = ShapeAssetCompilerSupport.fmt(p3);
        return c1
                + "*(1-t_sample)*(1-t_sample)*t_sample+"
                + c2
                + "*(1-t_sample)*t_sample*t_sample+"
                + c3
                + "*t_sample*t_sample*t_sample";
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileBezier(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.CURVE_BEZIER.dedicatedParams();
        Vec3 c1 = localVec(ctx, p[0]);
        Vec3 c2 = localVec(ctx, p[1]);
        Vec3 end = localVec(ctx, p[2]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[3]);
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d,
                1d,
                density,
                bezierAxis(c1.x, c2.x, end.x),
                bezierAxis(c1.y, c2.y, end.y),
                bezierAxis(c1.z, c2.z, end.z));
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compileSpline(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.CURVE_SPLINE.dedicatedParams();
        Vec3 p1 = localVec(ctx, p[0]);
        Vec3 p2 = localVec(ctx, p[1]);
        Vec3 p3 = localVec(ctx, p[2]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[3]);
        double tension = VicParticleDedicatedArgs.dbl(ctx, p[4]);
        Vec3 mid = new Vec3((p1.x + p3.x) * 0.5, (p1.y + p3.y) * 0.5, (p1.z + p3.z) * 0.5);
        Vec3 c1 = new Vec3(
                p1.x + (p2.x - mid.x) * tension,
                p1.y + (p2.y - mid.y) * tension,
                p1.z + (p2.z - mid.z) * tension);
        Vec3 c2 = new Vec3(
                p3.x + (p2.x - mid.x) * tension,
                p3.y + (p2.y - mid.y) * tension,
                p3.z + (p2.z - mid.z) * tension);
        return new ShapeAssetCompilerSupport.ShapeGeometry(
                0d,
                1d,
                density,
                bezierAxis(c1.x, c2.x, p3.x),
                bezierAxis(c1.y, c2.y, p3.y),
                bezierAxis(c1.z, c2.z, p3.z));
    }

    private static ShapeAssetCompilerSupport.ShapeGeometry compilePolyline(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.CURVE_POLYLINE.dedicatedParams();
        Vec3 point1 = localVec(ctx, p[0]);
        Vec3 point2 = localVec(ctx, p[1]);
        int density = VicParticleDedicatedArgs.integer(ctx, p[2]);
        double closed = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        Vec3 delta = point2.subtract(point1);
        String exprX =
                ShapeAssetCompilerSupport.fmt(point1.x)
                        + "+"
                        + ShapeAssetCompilerSupport.fmt(delta.x)
                        + "*t_sample";
        String exprY =
                ShapeAssetCompilerSupport.fmt(point1.y)
                        + "+"
                        + ShapeAssetCompilerSupport.fmt(delta.y)
                        + "*t_sample";
        String exprZ =
                ShapeAssetCompilerSupport.fmt(point1.z)
                        + "+"
                        + ShapeAssetCompilerSupport.fmt(delta.z)
                        + "*t_sample";
        if (closed > 0.5) {
            exprX =
                    exprX
                            + "+"
                            + ShapeAssetCompilerSupport.fmt(point1.x - point2.x)
                            + "*max(0,t_sample-0.5)*2";
            exprY =
                    exprY
                            + "+"
                            + ShapeAssetCompilerSupport.fmt(point1.y - point2.y)
                            + "*max(0,t_sample-0.5)*2";
            exprZ =
                    exprZ
                            + "+"
                            + ShapeAssetCompilerSupport.fmt(point1.z - point2.z)
                            + "*max(0,t_sample-0.5)*2";
        }
        return new ShapeAssetCompilerSupport.ShapeGeometry(0d, 1d, density, exprX, exprY, exprZ);
    }
}
