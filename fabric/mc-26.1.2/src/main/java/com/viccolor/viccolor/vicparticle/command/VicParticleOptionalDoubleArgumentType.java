// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;

/** 可选 double：{@code -} 表示使用默认值（解析为 NaN 哨兵）。 */
public final class VicParticleOptionalDoubleArgumentType implements ArgumentType<Double> {

    private static final VicParticleOptionalDoubleArgumentType INSTANCE =
            new VicParticleOptionalDoubleArgumentType(-1_000_000d, 1_000_000d);

    private final double min;
    private final double max;

    private VicParticleOptionalDoubleArgumentType(double min, double max) {
        this.min = min;
        this.max = max;
    }

    public static VicParticleOptionalDoubleArgumentType doubleArg() {
        return INSTANCE;
    }

    public static double getDouble(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, Double.class);
    }

    @Override
    public Double parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return Double.NaN;
        }
        return DoubleArgumentType.doubleArg(min, max).parse(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("-", "1.0");
    }
}
