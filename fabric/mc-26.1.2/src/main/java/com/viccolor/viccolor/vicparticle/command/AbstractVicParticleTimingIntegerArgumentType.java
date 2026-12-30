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
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** 时序整数参数基类；draw / fade / lifetime 须各自注册独立类。 */
abstract class AbstractVicParticleTimingIntegerArgumentType implements ArgumentType<Integer> {

    private static final int MIN = -600_000;
    private static final int MAX = 600_000;

    private final List<String> examples;

    AbstractVicParticleTimingIntegerArgumentType(List<String> examples) {
        this.examples = examples;
    }

    @Override
    public Integer parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleDashUtil.INTEGER_DASH;
        }
        return IntegerArgumentType.integer(MIN, MAX).parse(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        for (String example : examples) {
            if (example.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(example);
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return examples;
    }
}
