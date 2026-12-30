// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.chat.Component;

/** 字符串枚举参数基类；每种枚举须单独成类以便客户端 ArgumentType 同步不串线。 */
abstract class AbstractVicParticleStringEnumArgumentType implements ArgumentType<String> {

    private final String[] values;
    private final DynamicCommandExceptionType expected;

    AbstractVicParticleStringEnumArgumentType(String langKey, String... values) {
        this.values = values;
        this.expected =
                new DynamicCommandExceptionType(
                        found ->
                                Component.translatable(
                                        langKey, found == null ? "" : found.toString()));
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleDashUtil.STRING_DASH;
        }
        reader.skipWhitespace();
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw expected.createWithContext(reader, "");
        }
        String raw = reader.getString().substring(start, reader.getCursor());
        String normalized = raw.toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (value.equals(normalized)) {
                return value;
            }
        }
        throw expected.createWithContext(reader, raw);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        for (String value : values) {
            if (value.startsWith(remaining)) {
                builder.suggest(value);
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return Arrays.asList(values);
    }
}
