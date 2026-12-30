// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;

/** P8 全局前缀 Tab 补全（默认值置顶）。 */
public final class VicParticlePrefixSuggestions {

    public static final SuggestionProvider<CommandSourceStack> PARTICLE =
            (ctx, builder) ->
                    VicParticleSuggestionUtil.withDefaultFirst(
                            builder, "minecraft:end_rod", "minecraft:flame", "minecraft:heart");

    public static final SuggestionProvider<CommandSourceStack> ORIGIN =
            (ctx, builder) ->
                    VicParticleSuggestionUtil.withDefaultFirst(
                            builder, "~ ~1 ~", "~ ~ ~", "^ ^ ^", "0 0 0");

    public static final SuggestionProvider<CommandSourceStack> SCALE =
            (ctx, builder) -> VicParticleSuggestionUtil.withDefaultFirst(builder, "-", "1.0", "1.5", "2.0", "0.5");

    private VicParticlePrefixSuggestions() {}
}
