// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacing;
import com.viccolor.viccolor.vicparticle.VicParticleTransformSpec;
import net.minecraft.commands.CommandSourceStack;

/** 共享 model / pointcloud / image / hud 显示类 Asset 的网络包编译。 */
public final class DisplayAssetCompilerSupport {

    /** 计划 §6.7–6.10 中 maxAge 缺省 600 tick。 */
    public static final int DISPLAY_DEFAULT_LIFETIME = 600;

    private DisplayAssetCompilerSupport() {}

    public static VicParticleTimingArgs displayTiming(CommandContext<CommandSourceStack> ctx) {
        return VicParticleTimingArgs.resolve(ctx, DISPLAY_DEFAULT_LIFETIME);
    }

    public static VicParticleTransformSpec displayTransform(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveShape(ctx);
        return VicParticleAssetTransforms.identityShape(prefix.scale());
    }

    public static VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket compilePointcloudPacket(
            CommandContext<CommandSourceStack> ctx,
            String dataFile,
            int pointStep,
            int maxPoints,
            double brightness)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveShape(ctx);
        VicParticleTimingArgs timing = displayTiming(ctx);
        VicParticleTransformSpec transform = displayTransform(ctx);
        return new VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket(
                prefix.particleId(),
                prefix.origin().x,
                prefix.origin().y,
                prefix.origin().z,
                dataFile,
                timing.lifetime(),
                VicParticleCommandDefaults.SPEED_SCALE,
                prefix.scale(),
                pointStep,
                maxPoints,
                timing.drawDuration(),
                brightness,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                transform,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH);
    }

    public static VicParticleNetworkMessages.VicParticleModelSpawnPacket compileModelPacket(
            CommandContext<CommandSourceStack> ctx,
            String dataFile,
            int pointStep,
            int maxPoints,
            double brightness)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveShape(ctx);
        VicParticleTimingArgs timing = displayTiming(ctx);
        VicParticleTransformSpec transform = displayTransform(ctx);
        return new VicParticleNetworkMessages.VicParticleModelSpawnPacket(
                prefix.particleId(),
                prefix.origin().x,
                prefix.origin().y,
                prefix.origin().z,
                dataFile,
                timing.lifetime(),
                VicParticleCommandDefaults.SPEED_SCALE,
                prefix.scale(),
                pointStep,
                maxPoints,
                timing.drawDuration(),
                brightness,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                transform,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH);
    }

    public static VicParticleNetworkMessages.VicParticleImageSpawnPacket compileImagePacket(
            CommandContext<CommandSourceStack> ctx,
            String imageFile,
            int pointStep,
            int maxPoints,
            double brightness,
            double alphaThreshold,
            int rowSpacing,
            int colSpacing)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveShape(ctx);
        VicParticleTimingArgs timing = displayTiming(ctx);
        VicParticleTransformSpec transform = displayTransform(ctx);
        return new VicParticleNetworkMessages.VicParticleImageSpawnPacket(
                prefix.particleId(),
                prefix.origin().x,
                prefix.origin().y,
                prefix.origin().z,
                imageFile,
                timing.lifetime(),
                VicParticleCommandDefaults.SPEED_SCALE,
                prefix.scale(),
                pointStep,
                maxPoints,
                timing.drawDuration(),
                brightness,
                alphaThreshold,
                rowSpacing,
                colSpacing,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                transform,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH);
    }

    /**
     * 序列贴图面片：世界宽度 = {@link VicParticleCommandDefaults#SEQUENCE_DEFAULT_WIDTH_BLOCKS} ×
     * {@code scale}（默认 scale=1 → 16 格宽，适合 1080p 观影）。
     */
    public static VicParticleNetworkMessages.VicParticleSequenceSpawnPacket compileSequencePacket(
            CommandContext<CommandSourceStack> ctx, String sequenceId, double fps, int loop)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveShape(ctx);
        // 默认 maxAge=0：循环一直播，或播完（loop=0）后移除；可用 timing 前缀覆盖
        VicParticleTimingArgs timing = VicParticleTimingArgs.resolve(ctx, 0);
        double scaleMul = prefix.scale() > 0d ? prefix.scale() : 1.0d;
        double width = VicParticleCommandDefaults.SEQUENCE_DEFAULT_WIDTH_BLOCKS * scaleMul;
        return new VicParticleNetworkMessages.VicParticleSequenceSpawnPacket(
                prefix.particleId(),
                prefix.origin().x,
                prefix.origin().y,
                prefix.origin().z,
                sequenceId,
                timing.lifetime(),
                width,
                fps > 0d ? fps : VicParticleCommandDefaults.SEQUENCE_FPS,
                loop);
    }

    public static VicParticleNetworkMessages.VicParticleTextSpawnPacket compileTextPacket(
            CommandContext<CommandSourceStack> ctx,
            String textContent,
            String font,
            double glyphScale,
            int pixelStep,
            double charSpacing,
            double lineSpacing,
            int drawDurationOverride)
            throws CommandSyntaxException {
        VicParticleResolvedContext prefix = VicParticleResolvedContext.resolveText(ctx);
        String[] color = prefix.shapeColor().channels();
        VicParticleTimingArgs timing = displayTiming(ctx);
        VicParticleTransformSpec transform = displayTransform(ctx);
        VicParticleTextFacing.Spec facing = VicParticleTextFacingParams.resolve(ctx);
        int drawDuration =
                drawDurationOverride >= 0 ? drawDurationOverride : timing.drawDuration();
        return new VicParticleNetworkMessages.VicParticleTextSpawnPacket(
                prefix.particleId(),
                prefix.origin().x,
                prefix.origin().y,
                prefix.origin().z,
                textContent,
                font,
                timing.lifetime(),
                VicParticleCommandDefaults.SPEED_SCALE,
                glyphScale,
                pixelStep,
                charSpacing,
                lineSpacing,
                color[0],
                color[1],
                color[2],
                color[3],
                color[4],
                color[5],
                color[6],
                color[7],
                drawDuration,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                transform,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                VicParticleCommandDefaults.FORMULA_DASH,
                facing.yawRad(),
                facing.pitchRad(),
                null);
    }
}
