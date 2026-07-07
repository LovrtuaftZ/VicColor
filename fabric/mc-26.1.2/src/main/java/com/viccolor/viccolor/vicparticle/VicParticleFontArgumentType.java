package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleConfigFileSuggestions;
import com.viccolor.viccolor.vicparticle.command.VicParticleDashUtil;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** 字体标识：{@code default} 使用原版字体；其它名称预留为 config 字体文件名（不含扩展名）。 */
public final class VicParticleFontArgumentType implements ArgumentType<String> {

    private static final VicParticleFontArgumentType INSTANCE = new VicParticleFontArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.font_expected"));

    private VicParticleFontArgumentType() {}

    public static VicParticleFontArgumentType font() {
        return INSTANCE;
    }

    public static String getFont(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleFontPaths.DEFAULT_FONT_ID;
        }
        reader.skipWhitespace();
        if (!reader.canRead()) {
            throw EMPTY.createWithContext(reader);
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

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        return VicParticleConfigFileSuggestions.suggestIds(
                builder, VicParticleFontPaths.DEFAULT_FONT_ID, VicParticleFontPaths.scanFontIds());
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("default");
    }
}
