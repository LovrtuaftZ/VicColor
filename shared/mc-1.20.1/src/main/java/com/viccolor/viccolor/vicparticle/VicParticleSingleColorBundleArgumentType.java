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

/** single 的 4 段颜色包（位于 {@code maxAge} 与 {@code speedScale} 之间）：{@code R|G|B|A}，或 {@code default} / {@code *}。 */
public final class VicParticleSingleColorBundleArgumentType implements ArgumentType<String[]> {

    public static final VicParticleSingleColorBundleArgumentType INSTANCE =
            new VicParticleSingleColorBundleArgumentType();

    private VicParticleSingleColorBundleArgumentType() {}

    public static VicParticleSingleColorBundleArgumentType singleBundle() {
        return INSTANCE;
    }

    public static String[] getBundle(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String[].class);
    }

    @Override
    public String[] parse(StringReader reader) throws CommandSyntaxException {
        return VicParticleColorBundles.parseGreedy(reader, 4);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            com.mojang.brigadier.context.CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("default".startsWith(remaining)) {
            builder.suggest("default");
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("default", "_|_|_|_", "-|-|-|-");
    }
}
