// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** Tab 补全：默认值置顶第一位。 */
public final class VicParticleSuggestionUtil {

    private VicParticleSuggestionUtil() {}

    public static CompletableFuture<Suggestions> withDefaultFirst(
            SuggestionsBuilder builder, String defaultValue, Collection<String> others) {
        String remaining = builder.getRemainingLowerCase();
        if (matchesPrefix(defaultValue, remaining)) {
            builder.suggest(defaultValue);
        }
        for (String value : others) {
            if (value.equals(defaultValue)) {
                continue;
            }
            if (matchesPrefix(value, remaining)) {
                builder.suggest(value);
            }
        }
        return builder.buildFuture();
    }

    public static CompletableFuture<Suggestions> withDefaultFirst(
            SuggestionsBuilder builder, String defaultValue, String... others) {
        String remaining = builder.getRemainingLowerCase();
        if (matchesPrefix(defaultValue, remaining)) {
            builder.suggest(defaultValue);
        }
        for (String value : others) {
            if (value.equals(defaultValue)) {
                continue;
            }
            if (matchesPrefix(value, remaining)) {
                builder.suggest(value);
            }
        }
        return builder.buildFuture();
    }

    public static String formatDoubleDefault(double value) {
        if (Math.rint(value) == value) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    private static boolean matchesPrefix(String value, String remaining) {
        return value.toLowerCase(Locale.ROOT).startsWith(remaining);
    }
}
