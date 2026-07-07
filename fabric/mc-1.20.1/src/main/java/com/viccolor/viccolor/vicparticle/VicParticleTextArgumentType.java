package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleSuggestionUtil;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** 读取文字内容：引号内可含空格，否则读取单个无空格词。 */
public final class VicParticleTextArgumentType implements ArgumentType<String> {

    private static final VicParticleTextArgumentType INSTANCE = new VicParticleTextArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.text_expected"));

    private VicParticleTextArgumentType() {}

    public static VicParticleTextArgumentType text() {
        return INSTANCE;
    }

    public static String getText(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        if (!reader.canRead()) {
            throw EMPTY.createWithContext(reader);
        }
        if (StringReader.isQuotedStringStart(reader.peek())) {
            return readRawQuotedString(reader);
        }
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw EMPTY.createWithContext(reader);
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    private static String readRawQuotedString(StringReader reader) throws CommandSyntaxException {
        char quote = reader.read();
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        while (reader.canRead()) {
            char c = reader.read();
            if (escaped) {
                switch (c) {
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case '\\' -> out.append('\\');
                    case '"', '\'' -> out.append(c);
                    default -> out.append(c);
                }
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == quote) {
                return out.toString();
            }
            out.append(c);
        }
        throw EMPTY.createWithContext(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        return VicParticleSuggestionUtil.withDefaultFirst(
                builder, "\"Hello\"", "\"VicColor\"", "Hello", "\"Line1\\nLine2\"");
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("Hello", "\"VicColor\"", "\"Line1\\nLine2\"", "\"**Bold** *italic*\"");
    }
}
