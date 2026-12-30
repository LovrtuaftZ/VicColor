// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 model 语义参数编译为 {@link VicParticleNetworkMessages.VicParticleModelSpawnPacket}。 */
public final class ModelAssetCompiler {

    private ModelAssetCompiler() {}

    public static VicParticleNetworkMessages.VicParticleModelSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "static" -> compileStatic(ctx);
            case "animated" -> compileAnimated(ctx);
            case "voxel" -> compileVoxel(ctx);
            case "mesh" -> compileMesh(ctx);
            default -> compileStatic(ctx);
        };
    }

    private static VicParticleNetworkMessages.VicParticleModelSpawnPacket compileStatic(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.MODEL_STATIC.dedicatedParams();
        String modelFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        int pointStep = VicParticleDedicatedArgs.integer(ctx, p[1]);
        int maxPoints = VicParticleDedicatedArgs.integer(ctx, p[2]);
        return DisplayAssetCompilerSupport.compileModelPacket(
                ctx,
                modelFile,
                pointStep,
                maxPoints,
                VicParticleCommandDefaults.BRIGHTNESS);
    }

    private static VicParticleNetworkMessages.VicParticleModelSpawnPacket compileAnimated(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.MODEL_ANIMATED.dedicatedParams();
        String modelFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        VicParticleDedicatedArgs.dbl(ctx, p[1]);
        VicParticleDedicatedArgs.integer(ctx, p[2]);
        int pointStep = VicParticleDedicatedArgs.integer(ctx, p[3]);
        int maxPoints = VicParticleDedicatedArgs.integer(ctx, p[4]);
        return DisplayAssetCompilerSupport.compileModelPacket(
                ctx,
                modelFile,
                pointStep,
                maxPoints,
                VicParticleCommandDefaults.BRIGHTNESS);
    }

    private static VicParticleNetworkMessages.VicParticleModelSpawnPacket compileVoxel(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.MODEL_VOXEL.dedicatedParams();
        String modelFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int pointStep = VicParticleDedicatedArgs.integer(ctx, p[2]);
        return DisplayAssetCompilerSupport.compileModelPacket(
                ctx,
                modelFile,
                pointStep,
                VicParticleCommandDefaults.MODEL_MAX_POINTS,
                VicParticleCommandDefaults.BRIGHTNESS);
    }

    private static VicParticleNetworkMessages.VicParticleModelSpawnPacket compileMesh(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.MODEL_MESH.dedicatedParams();
        String modelFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        VicParticleDedicatedArgs.integer(ctx, p[1]);
        int pointStep = VicParticleDedicatedArgs.integer(ctx, p[2]);
        int maxPoints = VicParticleDedicatedArgs.integer(ctx, p[3]);
        return DisplayAssetCompilerSupport.compileModelPacket(
                ctx,
                modelFile,
                pointStep,
                maxPoints,
                VicParticleCommandDefaults.BRIGHTNESS);
    }
}
