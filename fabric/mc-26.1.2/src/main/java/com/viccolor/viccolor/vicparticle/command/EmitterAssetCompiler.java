// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleSingleOrbitSpec;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.phys.Vec3;

/** 将 emitter 语义参数编译为 {@link VicParticleNetworkMessages.VicParticleSingleSpawnPacket}。 */
public final class EmitterAssetCompiler {

    private static final String MOTION_LINEAR_DRIFT = "@motion:linear_drift";

    public static VicParticleNetworkMessages.VicParticleSingleSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveSingle(ctx);
        String[] color = prefix.singleColor();
        Vec3 origin = prefix.origin();

        EmitterMotion motion = motionFor(ctx, def, origin);
        int lifetime = VicParticleTimingArgs.resolve(ctx).lifetime();

        return new VicParticleNetworkMessages.VicParticleSingleSpawnPacket(
                prefix.particleId(),
                origin.x,
                origin.y,
                origin.z,
                motion.startX(),
                motion.startY(),
                motion.startZ(),
                lifetime,
                VicParticleCommandDefaults.SPEED_SCALE,
                motion.exprX(),
                motion.exprY(),
                motion.exprZ(),
                color[0],
                color[1],
                color[2],
                color[3],
                VicParticleCommonTailReader.scaleFormula(prefix.scale()),
                motion.orbitSpec());
    }

    private static EmitterMotion motionFor(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def, Vec3 origin)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "point" -> compilePoint(ctx, origin);
            case "linear" -> compileLinear(ctx, origin);
            case "projectile" -> compileProjectile(ctx, origin);
            case "fountain" -> compileFountain(ctx, origin);
            case "cone" -> compileCone(ctx, origin);
            case "sphere" -> compileSphere(ctx, origin);
            case "box" -> compileBox(ctx, origin);
            case "cylinder" -> compileCylinder(ctx, origin);
            default -> compilePoint(ctx, origin);
        };
    }

    private static EmitterMotion compilePoint(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        ModelLocalVec3 startLocal =
                VicParticleDedicatedArgs.localVec3(
                        ctx, VicParticleAssetDefinitions.EMITTER_POINT.dedicatedParams()[0]);
        Vec3 start = VicParticleCommonTailReader.worldFromLocal(origin, startLocal);
        return new EmitterMotion(
                start.x,
                start.y,
                start.z,
                VicParticleCommandDefaults.EXPR_CURRENT_X,
                VicParticleCommandDefaults.EXPR_CURRENT_Y,
                VicParticleCommandDefaults.EXPR_CURRENT_Z,
                VicParticleAssetTransforms.identitySingle());
    }

    private static EmitterMotion compileLinear(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_LINEAR.dedicatedParams();
        Vec3 start = VicParticleCommonTailReader.worldFromLocal(origin, VicParticleDedicatedArgs.localVec3(ctx, p[0]));
        Vec3 vel = VicParticleCommonTailReader.localOffset(VicParticleDedicatedArgs.localVec3(ctx, p[1]));
        return new EmitterMotion(
                start.x,
                start.y,
                start.z,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                VicParticleAssetTransforms.singleDrift(vel.x, vel.y, vel.z));
    }

    private static EmitterMotion compileProjectile(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_PROJECTILE.dedicatedParams();
        Vec3 start = VicParticleCommonTailReader.worldFromLocal(origin, VicParticleDedicatedArgs.localVec3(ctx, p[0]));
        Vec3 vel = VicParticleCommonTailReader.localOffset(VicParticleDedicatedArgs.localVec3(ctx, p[1]));
        double gravity = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        String vx = fmt(vel.x);
        String vy = fmt(vel.y);
        String vz = fmt(vel.z);
        String g = fmt(gravity);
        String exprX = "startX+" + vx + "*localT";
        String exprY = "startY+" + vy + "*localT-0.5*" + g + "*localT*localT";
        String exprZ = "startZ+" + vz + "*localT";
        return new EmitterMotion(
                start.x, start.y, start.z, exprX, exprY, exprZ, VicParticleAssetTransforms.identitySingle());
    }

    private static EmitterMotion compileFountain(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_FOUNTAIN.dedicatedParams();
        double spread = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double upSpeed = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        double gravity = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        String g = fmt(gravity);
        String vy = fmt(upSpeed);
        String sx = fmt(spread * 0.5);
        String exprX = "startX+" + sx;
        String exprY = "startY+" + vy + "*localT-0.5*" + g + "*localT*localT";
        String exprZ = "startZ";
        return new EmitterMotion(
                origin.x,
                origin.y,
                origin.z,
                exprX,
                exprY,
                exprZ,
                VicParticleAssetTransforms.identitySingle());
    }

    private static EmitterMotion compileCone(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_CONE.dedicatedParams();
        Vec3 dir = normalize(VicParticleCommonTailReader.localOffset(VicParticleDedicatedArgs.localVec3(ctx, p[0])));
        double speed = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        Vec3 vel = dir.scale(speed);
        return new EmitterMotion(
                origin.x,
                origin.y,
                origin.z,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                VicParticleAssetTransforms.singleDrift(vel.x, vel.y, vel.z));
    }

    private static EmitterMotion compileSphere(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_SPHERE.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double speed = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        Vec3 start = origin.add(radius, 0, 0);
        return new EmitterMotion(
                start.x,
                start.y,
                start.z,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                VicParticleAssetTransforms.singleDrift(speed, 0, 0));
    }

    private static EmitterMotion compileBox(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_BOX.dedicatedParams();
        double size = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        Vec3 dir = normalize(VicParticleCommonTailReader.localOffset(VicParticleDedicatedArgs.localVec3(ctx, p[1])));
        double speed = VicParticleDedicatedArgs.dbl(ctx, p[2]);
        Vec3 start = origin.add(size * 0.25, size * 0.25, size * 0.25);
        Vec3 vel = dir.scale(speed);
        return new EmitterMotion(
                start.x,
                start.y,
                start.z,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                VicParticleAssetTransforms.singleDrift(vel.x, vel.y, vel.z));
    }

    private static EmitterMotion compileCylinder(CommandContext<CommandSourceStack> ctx, Vec3 origin)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.EMITTER_CYLINDER.dedicatedParams();
        double radius = VicParticleDedicatedArgs.dbl(ctx, p[0]);
        double speed = VicParticleDedicatedArgs.dbl(ctx, p[3]);
        Vec3 start = origin.add(radius, 0, 0);
        return new EmitterMotion(
                start.x,
                start.y,
                start.z,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                MOTION_LINEAR_DRIFT,
                VicParticleAssetTransforms.singleDrift(speed, 0, 0));
    }

    private static Vec3 normalize(Vec3 v) {
        double len = v.length();
        if (len < 1e-6) {
            return new Vec3(0, 1, 0);
        }
        return v.scale(1.0 / len);
    }

    private static String fmt(double value) {
        if (Math.rint(value) == value) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    private record EmitterMotion(
            double startX,
            double startY,
            double startZ,
            String exprX,
            String exprY,
            String exprZ,
            VicParticleSingleOrbitSpec orbitSpec) {}
}
