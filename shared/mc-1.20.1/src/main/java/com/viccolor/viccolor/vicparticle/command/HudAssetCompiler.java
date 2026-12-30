// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import net.minecraft.commands.CommandSourceStack;

/** 将 hud 语义参数编译为 {@link VicParticleNetworkMessages.VicParticleTextSpawnPacket}。 */
public final class HudAssetCompiler {

    /** {@code font} 之后固定 3 个 {@code facing*} 参数，其后才是各子样式专用参数。 */
    private static final int IDX_AFTER_FACING = 5;

    private HudAssetCompiler() {}

    public static VicParticleNetworkMessages.VicParticleTextSpawnPacket compile(
            CommandContext<CommandSourceStack> ctx, VicParticleAssetSubStyleDef def)
            throws CommandSyntaxException {
        return switch (def.id()) {
            case "text" -> compileText(ctx);
            case "floating_text" -> compileFloatingText(ctx);
            case "damage_number" -> compileDamageNumber(ctx);
            case "subtitle" -> compileSubtitle(ctx);
            default -> compileText(ctx);
        };
    }

    private static VicParticleNetworkMessages.VicParticleTextSpawnPacket compileText(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.HUD_TEXT.dedicatedParams();
        String textContent = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        String font = VicParticleDedicatedArgs.string(ctx, p[1]);
        double glyphScale = VicParticleDedicatedArgs.dbl(ctx, p[IDX_AFTER_FACING]);
        int pixelStep = VicParticleDedicatedArgs.integer(ctx, p[IDX_AFTER_FACING + 1]);
        double charSpacing = VicParticleDedicatedArgs.dbl(ctx, p[IDX_AFTER_FACING + 2]);
        double lineSpacing = VicParticleDedicatedArgs.dbl(ctx, p[IDX_AFTER_FACING + 3]);
        return DisplayAssetCompilerSupport.compileTextPacket(
                ctx,
                textContent,
                font,
                glyphScale,
                pixelStep,
                charSpacing,
                lineSpacing,
                -1);
    }

    private static VicParticleNetworkMessages.VicParticleTextSpawnPacket compileFloatingText(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.HUD_FLOATING_TEXT.dedicatedParams();
        String textContent = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        String font = VicParticleDedicatedArgs.string(ctx, p[1]);
        VicParticleDedicatedArgs.dbl(ctx, p[IDX_AFTER_FACING]);
        VicParticleDedicatedArgs.dbl(ctx, p[IDX_AFTER_FACING + 1]);
        return DisplayAssetCompilerSupport.compileTextPacket(
                ctx,
                textContent,
                font,
                VicParticleCommandDefaults.GLYPH_SCALE,
                VicParticleCommandDefaults.PIXEL_STEP,
                VicParticleCommandDefaults.CHAR_SPACING,
                VicParticleCommandDefaults.LINE_SPACING,
                -1);
    }

    private static VicParticleNetworkMessages.VicParticleTextSpawnPacket compileDamageNumber(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.HUD_DAMAGE_NUMBER.dedicatedParams();
        String number = formatDamageNumber(VicParticleDedicatedArgs.requiredDbl(ctx, p[0]));
        int crit = VicParticleDedicatedArgs.integer(ctx, p[IDX_AFTER_FACING]);
        String textContent = crit != 0 ? number + "!" : number;
        String font = VicParticleDedicatedArgs.string(ctx, p[1]);
        return DisplayAssetCompilerSupport.compileTextPacket(
                ctx,
                textContent,
                font,
                VicParticleCommandDefaults.GLYPH_SCALE,
                VicParticleCommandDefaults.PIXEL_STEP,
                VicParticleCommandDefaults.CHAR_SPACING,
                VicParticleCommandDefaults.LINE_SPACING,
                -1);
    }

    private static VicParticleNetworkMessages.VicParticleTextSpawnPacket compileSubtitle(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VicParticleDedicatedParamDef[] p = VicParticleAssetDefinitions.HUD_SUBTITLE.dedicatedParams();
        String textContent = VicParticleDedicatedArgs.requiredString(ctx, p[0]);
        String font = VicParticleDedicatedArgs.string(ctx, p[1]);
        VicParticleDedicatedArgs.integer(ctx, p[IDX_AFTER_FACING]);
        int fadeIn = VicParticleDedicatedArgs.integer(ctx, p[IDX_AFTER_FACING + 1]);
        VicParticleDedicatedArgs.integer(ctx, p[IDX_AFTER_FACING + 2]);
        return DisplayAssetCompilerSupport.compileTextPacket(
                ctx,
                textContent,
                font,
                VicParticleCommandDefaults.GLYPH_SCALE,
                VicParticleCommandDefaults.PIXEL_STEP,
                VicParticleCommandDefaults.CHAR_SPACING,
                VicParticleCommandDefaults.LINE_SPACING,
                fadeIn);
    }

    private static String formatDamageNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        if (Math.rint(value) == value) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }
}
