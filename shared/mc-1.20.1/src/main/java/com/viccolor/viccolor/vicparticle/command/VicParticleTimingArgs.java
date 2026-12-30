// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.viccolor.viccolor.vicparticle.VicParticleCommandArgs;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import net.minecraft.commands.CommandSourceStack;

/** P8 全局时序段：{@code drawDuration} / {@code fadeDuration} / {@code lifetime}（单位 tick）。 */
public record VicParticleTimingArgs(int drawDuration, int fadeDuration, int lifetime) {

    public static VicParticleTimingArgs resolve(CommandContext<CommandSourceStack> ctx) {
        return resolve(ctx, VicParticleCommandDefaults.DEFAULT_LIFETIME);
    }

    public static VicParticleTimingArgs resolve(
            CommandContext<CommandSourceStack> ctx, int defaultLifetime) {
        int drawDuration = 0;
        int fadeDuration = 0;
        if (VicParticleCommandArgs.has(ctx, "drawDuration")) {
            int value = IntegerArgumentType.getInteger(ctx, "drawDuration");
            drawDuration =
                    VicParticleDashUtil.isIntegerDash(value) ? 0 : value;
        }
        if (VicParticleCommandArgs.has(ctx, "fadeDuration")) {
            int value = IntegerArgumentType.getInteger(ctx, "fadeDuration");
            fadeDuration =
                    VicParticleDashUtil.isIntegerDash(value) ? 0 : value;
        }
        int lifetime;
        if (VicParticleCommandArgs.has(ctx, "lifetime")) {
            int value = IntegerArgumentType.getInteger(ctx, "lifetime");
            lifetime =
                    VicParticleDashUtil.isIntegerDash(value) ? defaultLifetime : value;
        } else if (drawDuration != 0 || fadeDuration != 0) {
            lifetime = Math.abs(drawDuration) + Math.abs(fadeDuration);
        } else {
            lifetime = defaultLifetime;
        }
        return new VicParticleTimingArgs(drawDuration, fadeDuration, lifetime);
    }
}
