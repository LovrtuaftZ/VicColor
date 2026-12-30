// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** 从 config/viccolor 目录扫描文件名供 Tab 补全。 */
public final class VicParticleConfigFileSuggestions {

    private VicParticleConfigFileSuggestions() {}

    public static CompletableFuture<Suggestions> suggestIds(
            SuggestionsBuilder builder, String defaultFirst, List<String> ids) {
        return suggestIds(builder, defaultFirst, ids, null);
    }

    public static CompletableFuture<Suggestions> suggestIds(
            SuggestionsBuilder builder, String defaultFirst, List<String> ids, ArgumentType<String> type) {
        String remaining = builder.getRemainingLowerCase();
        if (defaultFirst != null && defaultFirst.toLowerCase(Locale.ROOT).startsWith(remaining)) {
            builder.suggest(defaultFirst);
        }
        for (String id : ids) {
            if (defaultFirst != null && id.equalsIgnoreCase(defaultFirst)) {
                continue;
            }
            if (id.isBlank()) {
                continue;
            }
            String token = id.chars().anyMatch(Character::isWhitespace)
                            || StringReader.isQuotedStringStart(id.charAt(0))
                    ? StringArgumentType.escapeIfRequired(id) : id;
            if ((id.toLowerCase(Locale.ROOT).startsWith(remaining)
                            || token.toLowerCase(Locale.ROOT).startsWith(remaining))
                    && (type == null || canRead(type, token, id))) {
                builder.suggest(token);
            }
        }
        return builder.buildFuture();
    }

    /** 文件系统允许的名称可能超过网络字段的长度，或含有不合法的资源 ID 字符。 */
    private static boolean canRead(ArgumentType<String> type, String token, String expected) {
        StringReader reader = new StringReader(token);
        try {
            return expected.equals(type.parse(reader)) && !reader.canRead();
        } catch (CommandSyntaxException invalid) {
            return false;
        }
    }

    public static List<String> scanFileNames(Path directory, String... extensions) {
        List<String> names = new ArrayList<>();
        if (directory == null) {
            return names;
        }
        try {
            Files.createDirectories(directory);
        } catch (IOException ignored) {
            return names;
        }
        try (var stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> matchesExtension(name, extensions))
                    .sorted(Comparator.naturalOrder())
                    .forEach(names::add);
        } catch (IOException ignored) {
            // 扫描失败时仅保留默认值
        }
        return names;
    }

    private static boolean matchesExtension(String name, String... extensions) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String ext : extensions) {
            if (lower.endsWith(ext.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
