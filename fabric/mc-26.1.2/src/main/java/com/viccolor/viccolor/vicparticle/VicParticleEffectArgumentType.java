// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.scriptengine.ScriptEffectPaths;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** 读取 {@code config/viccolor/effects/} 下的 Python 特效 id。 */
public final class VicParticleEffectArgumentType implements ArgumentType<String> {

    private static final VicParticleEffectArgumentType INSTANCE = new VicParticleEffectArgumentType();
    private static final DynamicCommandExceptionType MISSING = new DynamicCommandExceptionType(
            id -> Component.translatable("commands.viccolor.vicparticle.effect_missing", id));
    private static final SimpleCommandExceptionType EXPECTED =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.effect_expected"));

    private VicParticleEffectArgumentType() {}

    public static VicParticleEffectArgumentType effect() {
        return INSTANCE;
    }

    public static String getEffect(CommandContext<CommandSourceStack> ctx, String name) {
        return ScriptEffectPaths.normalizeId(ctx.getArgument(name, String.class));
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw EXPECTED.createWithContext(reader);
        }
        String id = reader.getString().substring(start, reader.getCursor());
        if (id.length() > VicParticleNetworkMessages.MAX_EXPR || !ScriptEffectPaths.effectExists(id)) {
            reader.setCursor(start);
            throw MISSING.createWithContext(reader, id.substring(0, Math.min(id.length(), 100)));
        }
        return ScriptEffectPaths.normalizeId(id);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        for (String id : ScriptEffectPaths.scanEffectIds()) {
            if (id.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(id);
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("heart", "spiral", "circle", "beam");
    }
}
