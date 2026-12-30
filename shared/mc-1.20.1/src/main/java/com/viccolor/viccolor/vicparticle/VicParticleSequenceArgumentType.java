// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleConfigFileSuggestions;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/**
 * 序列 id：优先 {@code config/viccolor/sequences/&lt;id&gt;/}，亦可为资源包 {@code
 * namespace:id}。
 */
public final class VicParticleSequenceArgumentType implements ArgumentType<String> {

    private static final VicParticleSequenceArgumentType INSTANCE =
            new VicParticleSequenceArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.sequence_id_expected"));

    private VicParticleSequenceArgumentType() {}

    public static VicParticleSequenceArgumentType sequenceId() {
        return INSTANCE;
    }

    public static String getSequenceId(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        return VicParticleArgumentStrings.readResource(
                reader, EMPTY, VicParticleNetworkMessages.MAX_EXPR, true);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        List<String> ids = VicParticleSequencePaths.listSequenceIds();
        ids.add("viccolor:demo");
        return VicParticleConfigFileSuggestions.suggestIds(builder, "demo", ids, this);
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("demo", "intro", "viccolor:demo");
    }
}
