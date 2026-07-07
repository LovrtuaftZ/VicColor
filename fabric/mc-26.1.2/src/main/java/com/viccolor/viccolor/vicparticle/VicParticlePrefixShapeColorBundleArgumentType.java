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

/** P8 前缀 {@code color}（shape 8 通道）；不含 {@code drawDuration:N}，后续时序为独立参数。 */
public final class VicParticlePrefixShapeColorBundleArgumentType
        implements ArgumentType<ShapeColorBundleParseResult> {

    private static final VicParticlePrefixShapeColorBundleArgumentType INSTANCE =
            new VicParticlePrefixShapeColorBundleArgumentType();

    private VicParticlePrefixShapeColorBundleArgumentType() {}

    public static VicParticlePrefixShapeColorBundleArgumentType prefixShapeBundle() {
        return INSTANCE;
    }

    public static ShapeColorBundleParseResult getBundle(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, ShapeColorBundleParseResult.class);
    }

    @Override
    public ShapeColorBundleParseResult parse(StringReader reader) throws CommandSyntaxException {
        return VicParticleColorBundles.parseShapePrefix(reader);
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
        if ("_|_|_|_|_|_|_|_".startsWith(remaining)) {
            builder.suggest("_|_|_|_|_|_|_|_");
        }
        if ("1|0|0|1|0|0|0|0".startsWith(remaining)) {
            builder.suggest("1|0|0|1|0|0|0|0");
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("default", "_|_|_|_|_|_|_|_", "1|0|0|1|0|0|0|0");
    }
}
