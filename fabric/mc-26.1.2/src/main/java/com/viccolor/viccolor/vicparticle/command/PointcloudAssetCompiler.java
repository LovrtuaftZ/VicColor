// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 pointcloud 语义参数编译为 {@link VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket}。 */
public final class PointcloudAssetCompiler {

    private PointcloudAssetCompiler() {}

    public static VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "file" -> compileFile(ctx, VicParticleAssetDefinitions.POINTCLOUD_FILE);
            case "ply" -> compileFile(ctx, VicParticleAssetDefinitions.POINTCLOUD_PLY);
            case "xyz" -> compileFile(ctx, VicParticleAssetDefinitions.POINTCLOUD_XYZ);
            default -> compileFile(ctx, VicParticleAssetDefinitions.POINTCLOUD_FILE);
        };
    }

    private static VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket compileFile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef styleDef)
            throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = styleDef.dedicatedParams();
        String dataFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        int pointStep = VicParticleDedicatedArgs.integer(ctx, p[1]);
        int maxPoints = VicParticleDedicatedArgs.integer(ctx, p[2]);
        return DisplayAssetCompilerSupport.compilePointcloudPacket(
                ctx,
                dataFile,
                pointStep,
                maxPoints,
                VicParticleCommandDefaults.BRIGHTNESS);
    }
}
