// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;

/** P8 前缀 {@code color}（single 4 通道）；不含 {@code drawDuration:N}。 */
public final class VicParticlePrefixSingleColorBundleArgumentType implements ArgumentType<String[]> {

    private static final VicParticlePrefixSingleColorBundleArgumentType INSTANCE =
            new VicParticlePrefixSingleColorBundleArgumentType();

    private VicParticlePrefixSingleColorBundleArgumentType() {}

    public static VicParticlePrefixSingleColorBundleArgumentType prefixSingleBundle() {
        return INSTANCE;
    }

    public static String[] getBundle(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String[].class);
    }

    @Override
    public String[] parse(StringReader reader) throws CommandSyntaxException {
        return VicParticleColorBundles.parseSinglePrefix(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        if ("default".startsWith(remaining)) {
            builder.suggest("default");
        }
        if ("1|0|0|1".startsWith(remaining)) {
            builder.suggest("1|0|0|1");
        }
        if ("_|_|_|_".startsWith(remaining)) {
            builder.suggest("_|_|_|_");
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("default", "1|0|0|1", "_|_|_|_");
    }
}
