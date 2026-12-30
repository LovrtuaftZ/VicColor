// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;

/** 可选 integer：{@code -} 表示使用默认值（解析为 INTEGER_DASH 哨兵）。 */
public final class VicParticleOptionalIntegerArgumentType implements ArgumentType<Integer> {

    private static final VicParticleOptionalIntegerArgumentType INSTANCE =
            new VicParticleOptionalIntegerArgumentType(0, 2_000_000);

    private final int min;
    private final int max;

    private VicParticleOptionalIntegerArgumentType(int min, int max) {
        this.min = min;
        this.max = max;
    }

    public static VicParticleOptionalIntegerArgumentType integer() {
        return INSTANCE;
    }

    public static int getInteger(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, Integer.class);
    }

    @Override
    public Integer parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleDashUtil.INTEGER_DASH;
        }
        return IntegerArgumentType.integer(min, max).parse(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("-", "60");
    }
}
