package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 image 语义参数编译为 {@link VicParticleNetworkMessages.VicParticleImageSpawnPacket}。 */
public final class ImageAssetCompiler {

    private ImageAssetCompiler() {}

    public static VicParticleNetworkMessages.VicParticleImageSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "sprite" -> compileSprite(ctx);
            case "icon" -> compileIcon(ctx);
            case "sequence" -> compileSequence(ctx);
            default -> compileSprite(ctx);
        };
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

    private static VicParticleNetworkMessages.VicParticleImageSpawnPacket compileSequence(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.IMAGE_SEQUENCE.dedicatedParams();
        String sequenceId = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        VicParticleDedicatedArgs.dbl(ctx, p[1]);
        VicParticleDedicatedArgs.integer(ctx, p[2]);
        return DisplayAssetCompilerSupport.compileImagePacket(
                ctx,
                sequenceId,
                VicParticleCommandDefaults.MODEL_POINT_STEP,
                VicParticleCommandDefaults.MODEL_MAX_POINTS,
                VicParticleCommandDefaults.BRIGHTNESS,
                VicParticleCommandDefaults.ALPHA_THRESHOLD,
                VicParticleCommandDefaults.IMAGE_ROW_SPACING,
                VicParticleCommandDefaults.IMAGE_COL_SPACING);
    }
}
