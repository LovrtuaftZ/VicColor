// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 image 语义参数编译为网络包（sprite/icon → 点云；sequence → 贴图面片）。 */
public final class ImageAssetCompiler {

    private ImageAssetCompiler() {}

    public static VicParticleNetworkMessages.VicParticleImageSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "icon" -> compileIcon(ctx);
            default -> compileSprite(ctx);
        };
    }

    public static VicParticleNetworkMessages.VicParticleSequenceSpawnPacket compileSequence(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.IMAGE_SEQUENCE.dedicatedParams();
        String sequenceId = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        double fps = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int loop = VicParticleDedicatedArgs.integer(ctx, p[2]);
        return DisplayAssetCompilerSupport.compileSequencePacket(ctx, sequenceId, fps, loop);
    }

    private static VicParticleNetworkMessages.VicParticleImageSpawnPacket compileSprite(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.IMAGE_SPRITE.dedicatedParams();
        String imageFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        double alphaThreshold = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        int rowSpacing = VicParticleDedicatedArgs.integer(ctx, p[2]);
        int colSpacing = VicParticleDedicatedArgs.integer(ctx, p[3]);
        return DisplayAssetCompilerSupport.compileImagePacket(
                ctx,
                imageFile,
                VicParticleCommandDefaults.MODEL_POINT_STEP,
                VicParticleCommandDefaults.MODEL_MAX_POINTS,
                VicParticleCommandDefaults.BRIGHTNESS,
                alphaThreshold,
                rowSpacing,
                colSpacing);
    }

    private static VicParticleNetworkMessages.VicParticleImageSpawnPacket compileIcon(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.IMAGE_ICON.dedicatedParams();
        String imageFile = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        double alphaThreshold = VicParticleDedicatedArgs.dbl(ctx, p[1]);
        return DisplayAssetCompilerSupport.compileImagePacket(
                ctx,
                imageFile,
                VicParticleCommandDefaults.MODEL_POINT_STEP,
                VicParticleCommandDefaults.MODEL_MAX_POINTS,
                VicParticleCommandDefaults.BRIGHTNESS,
                alphaThreshold,
                VicParticleCommandDefaults.IMAGE_ROW_SPACING,
                VicParticleCommandDefaults.IMAGE_COL_SPACING);
    }
}
