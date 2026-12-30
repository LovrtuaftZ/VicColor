// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** P8 Tab 补全：大类 / 二级子命令。 */
public final class VicParticleSuggestions {

    public static final SuggestionProvider<CommandSourceStack> CATEGORIES =
            (ctx, builder) ->
                    SharedSuggestionProvider.suggest(
                            Arrays.asList(
                                    "explosion",
                                    "trail",
                                    "orbit",
                                    "plane",
                                    "curve",
                                    "emitter",
                                    "model",
                                    "pointcloud",
                                    "image",
                                    "hud",
                                    "effect",
                                    "legacy"),
                            builder);

    public static SuggestionProvider<CommandSourceStack> subStylesFor(
            VicParticleAssetCategory category) {
        return (ctx, builder) ->
                SharedSuggestionProvider.suggest(
                        VicParticleAssetDefinitions.subStyleIds(category), builder);
    }

    public static SuggestionProvider<CommandSourceStack> legacySubStyles() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(Arrays.asList("single", "shape"), builder);
    }

    private VicParticleSuggestions() {}
}
