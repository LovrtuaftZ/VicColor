// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.kinetic;



import com.mojang.brigadier.StringReader;

import com.mojang.brigadier.arguments.ArgumentType;

import com.mojang.brigadier.context.CommandContext;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import com.mojang.brigadier.suggestion.Suggestions;

import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.util.Collection;

import java.util.List;

import java.util.concurrent.CompletableFuture;

import net.minecraft.commands.CommandSourceStack;

import net.minecraft.network.chat.Component;



/**

 * Reads one formula token: quoted string, a lone {@code -} (placeholder), or a run of non-whitespace

 * characters ({@code sin(t)*0.04}, {@code t_sample/6.28}, {@code 1-t_sample/6.28}).

 */

public final class KineticFormulaArgumentType implements ArgumentType<String> {



    private static final KineticFormulaArgumentType INSTANCE = new KineticFormulaArgumentType();



    private static final SimpleCommandExceptionType EMPTY =

            new SimpleCommandExceptionType(Component.translatable("commands.viccolor.kinetic.formula_expected"));



    private KineticFormulaArgumentType() {}



    public static KineticFormulaArgumentType formula() {

        return INSTANCE;

    }



    public static String getFormula(CommandContext<CommandSourceStack> ctx, String name) {

        return ctx.getArgument(name, String.class);

    }



    @Override

    public String parse(StringReader reader) throws CommandSyntaxException {

        reader.skipWhitespace();

        if (!reader.canRead()) {

            throw EMPTY.createWithContext(reader);

        }

        if (StringReader.isQuotedStringStart(reader.peek())) {

            String s = reader.readString();

            if (s.isEmpty()) {

                throw EMPTY.createWithContext(reader);

            }

            return s;

        }

        int start = reader.getCursor();

        if (reader.peek() == '-' || reader.peek() == '_') {

            reader.skip();

            if (!reader.canRead() || Character.isWhitespace(reader.peek())) {

                return "-";

            }

            reader.setCursor(start);

        }

        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {

            reader.skip();

        }

        String s = reader.getString().substring(start, reader.getCursor());

        if (s.isEmpty()) {

            throw EMPTY.createWithContext(reader);

        }

        return s;

    }



    @Override

    public <S> CompletableFuture<Suggestions> listSuggestions(

            com.mojang.brigadier.context.CommandContext<S> context, SuggestionsBuilder builder) {

        return Suggestions.empty();

    }



    @Override

    public Collection<String> getExamples() {

        return List.of("0", "-", "sin(localT)*0.04", "t_sample/6.28", "\"1-t_sample/6.28\"");

    }

}


