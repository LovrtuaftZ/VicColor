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

/**
 * shape 颜色包（位于 {@code exprShapeZ} 与 {@code rotCenter} 之间）+ 可选 {@code drawDuration:N}。
 * 显示尺寸公式 {@code exprSpatialScale}、{@code exprGlobalScale} 在 {@code wholeRotZ} 之后（命令末尾）。
 */
public final class VicParticleShapeColorBundleArgumentType
        implements ArgumentType<ShapeColorBundleParseResult> {

    public static final VicParticleShapeColorBundleArgumentType INSTANCE =
            new VicParticleShapeColorBundleArgumentType();

    private VicParticleShapeColorBundleArgumentType() {}

    public static VicParticleShapeColorBundleArgumentType shapeBundle() {
        return INSTANCE;
    }

    public static ShapeColorBundleParseResult getBundle(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, ShapeColorBundleParseResult.class);
    }

    @Override
    public ShapeColorBundleParseResult parse(StringReader reader) throws CommandSyntaxException {
        return VicParticleColorBundles.parseShapeGreedy(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            com.mojang.brigadier.context.CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("default".startsWith(remaining)) {
            builder.suggest("default");
        }
        if ("default drawduration:10".startsWith(remaining)) {
            builder.suggest("default drawDuration:10");
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of(
                "default",
                "_|_|_|_|_|_|_|_",
                "default drawDuration:60",
                "_|_|_|_|_|_|_|_ drawDuration:20");
    }
}
