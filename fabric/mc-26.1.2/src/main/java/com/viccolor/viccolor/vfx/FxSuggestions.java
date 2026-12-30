// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;

final class FxSuggestions {
    private FxSuggestions() {}

    static CompletableFuture<Suggestions> names(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return names(builder, ctx.getSource().getServer() == null ? FxLibrary.BUILTINS : FxLibrary.local().names());
    }

    private static CompletableFuture<Suggestions> names(SuggestionsBuilder builder, Iterable<String> projects) {
        for (FxTemplate type : FxTemplate.values()) offer(builder, type.id(), msg("type." + type.id()));
        for (String id : projects) {
            var item = FxLibrary.builtin(id);
            if (item == null) offer(builder, id, msg("project"));
            else if (id.startsWith(builder.getRemainingLowerCase()) || item.name().startsWith(builder.getRemainingLowerCase())) {
                builder.suggest(id, msg(item.titleKey()).append(" · ").append(msg(item.seriesKey()))
                        .append(" · ").append(msg(item.rangeKey())));
            }
        }
        return builder.buildFuture();
    }

    /** Local previews share the field schema but never suggest a server placement or instance tag. */
    static CompletableFuture<Suggestions> preview(CommandContext<?> ctx, SuggestionsBuilder builder) {
        String input = builder.getRemaining();
        if (input.startsWith("show ")) {
            var value = builder.createOffset(builder.getStart()+5);
            for (var show : FxShow.values()) offer(value, show.id(), msg("show." + show.id()));
            return value.buildFuture();
        }
        if (input.startsWith("lighting ")) {
            var value = builder.createOffset(builder.getStart()+9);
            for (String mode : List.of("world", "stage"))
                offer(value, mode, msg("lighting.hint." + mode));
            return value.buildFuture();
        }
        if (input.startsWith("budget ")) {
            var value = builder.createOffset(builder.getStart()+7);
            for (String suggestion : List.of("65536","262144","524288","1048576","full"))
                offer(value, suggestion, msg("budget.help"));
            return value.buildFuture();
        }
        if (input.startsWith("profile ")) {
            var value = builder.createOffset(builder.getStart()+8);
            for (String suggestion : List.of("10","30","60","stop")) offer(value,suggestion,msg("profile.help"));
            return value.buildFuture();
        }
        int pos = input.indexOf(' ');
        if (pos<0) {
            offer(builder,"menu",net.minecraft.network.chat.Component.translatable("screen.viccolor.particle_menu.title"));
            offer(builder,"show",msg("stage.help"));
            offer(builder,"profile",msg("profile.help"));
            offer(builder,"budget",msg("budget.help"));
            offer(builder,"lighting",msg("lighting.help"));
        }
        if (pos < 0) return names(builder, FxLibrary.local().names());
        FxTemplate template = FxTemplate.named(input.substring(0, pos));
        if (template == null && !input.substring(0, pos).contains(":")) return builder.buildFuture();
        return fields(ctx, builder.createOffset(builder.getStart() + pos + 1), template, false);
    }

    static CompletableFuture<Suggestions> options(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder,
                                                  FxRequest.Action action) {
        if (action == null) {
            // The literal child of the ID already supplies "at", including on a synced command tree.
            return fields(ctx, builder, FxTemplate.named(FxCommands.name(ctx.getLastChild())), true);
        }
        String text = builder.getRemaining();
        int offset = FxOptions.lastStart(text);
        try {
            return controls(ctx, builder.createOffset(builder.getStart() + offset),
                    FxOptions.read(text.substring(0, offset)).values(), action);
        } catch (FxError invalid) { return builder.buildFuture(); }
    }

    private static CompletableFuture<Suggestions> fields(CommandContext<?> ctx, SuggestionsBuilder builder,
                                                         FxTemplate type, boolean server) {
        String text = builder.getRemaining();
        int offset = FxOptions.lastStart(text);
        SuggestionsBuilder word = builder.createOffset(builder.getStart() + offset);
        try {
            Map<String, String> used = FxOptions.read(text.substring(0, offset)).values();
            if (server && !used.containsKey("tag")) offer(word, "tag=opening", msg("param.tag"));
            boolean named = type == null;
            if (named) {
                if (!used.containsKey("hash")) offer(word, "hash=", msg("param.hash"));
                type = FxTemplate.RING; // All array-capable templates share these fields.
            }
            String prefix = word.getRemaining();
            int equals = prefix.indexOf('=');
            if (equals >= 0) {
                String key = prefix.substring(0, equals);
                if (named && !FxFormation.OPTIONS.contains(key)) return word.buildFuture();
                if (used.containsKey(key) || !type.condition(key, used).isEmpty()) return word.buildFuture();
                FxParam field = type.fields().get(key);
                if (field == null) return word.buildFuture();
                var value = word.createOffset(word.getStart() + equals + 1);
                if (field.kind() == FxParam.Kind.TARGET) {
                    if (server) return EntityArgument.entity().listSuggestions(ctx, value).thenApply(result ->
                            new Suggestions(result.getRange(), result.getList().stream()
                                    .map(FxSuggestions::singleTarget).toList()));
                    for (String target : new String[] {"@s", "@p", "@e[limit=1]"}) offer(value, target, hint(field));
                    return value.buildFuture();
                }
                var candidates = new LinkedHashSet<>(field.choices());
                if (key.equals("copies")) candidates.addAll(List.of("4","8","16","32","64","128","256"));
                if (candidates.isEmpty()) candidates.add(field.initial());
                if (field.kind() == FxParam.Kind.TIME) appendUnits(candidates, value.getRemaining());
                // Apply the same cross-field rules as play, e.g. fade <= life and streak vs. rod.
                var args = new LinkedHashMap<>(used);
                if (server) args.remove("tag");
                if (named) args.remove("hash");
                Component hint = hint(field);
                for (String choice : candidates) {
                    if (!choice.toLowerCase(Locale.ROOT).startsWith(value.getRemainingLowerCase())) continue;
                    args.put(key, choice);
                    try {
                        FxSpec.of(type, args, FxTemplate.DEFAULT_SEED);
                        value.suggest(choice, hint);
                    } catch (FxError invalid) { /* An incomplete command can still be edited manually. */ }
                }
                return value.buildFuture();
            }
            for (FxParam field : type.fields().values()) {
                if (named && !FxFormation.OPTIONS.contains(field.key())) continue;
                if (used.containsKey(field.key()) || !type.condition(field.key(), used).isEmpty()) continue;
                offer(word, field.key() + "=", hint(field));
            }
        } catch (IllegalArgumentException e) {
            // Brigadier invokes completion on incomplete input. Execution provides a precise diagnostic.
        }
        return word.buildFuture();
    }

    private static Suggestion singleTarget(Suggestion s) {
        // Keep vanilla selector editing and tab completion for filters, but don't offer a bare group.
        return switch (s.getText()) {
            case "@a", "@e" -> new Suggestion(s.getRange(), s.getText() + "[limit=1]", s.getTooltip());
            default -> s;
        };
    }

    private static void appendUnits(Set<String> candidates, String input) {
        if (input.isEmpty() || !Character.isDigit(input.charAt(input.length() - 1))) return;
        candidates.add(input + "s");
        candidates.add(input + "t");
    }

    private static Component hint(FxParam p) {
        return msg("param." + p.key()).append("  " + p.initial() + "  " + p.hint());
    }

    private static CompletableFuture<Suggestions> controls(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder word,
                                                            Map<String, String> used, FxRequest.Action action) {
        CommandSourceStack source = ctx.getSource();
        List<FxServer.Status> entries = source.getServer() == null ? List.of() : FxServer.get(source.getServer()).list(source);
        if (!used.containsKey("id") && !used.containsKey("tag")) {
            var tags = new LinkedHashSet<String>();
            for (FxServer.Status s : entries) {
                offer(word, "id=" + s.id(), Component.literal(s.name()));
                if (!s.tag().isEmpty() && tags.add(s.tag())) offer(word, "tag=" + FxOptions.quote(s.tag()), msg("param.tag"));
            }
            offer(word, "id=", msg("param.id"));
            offer(word, "tag=", msg("param.tag"));
        }
        if (action == FxRequest.Action.SEEK && !used.containsKey("time")) {
            int limit = FxTemplate.MAX_DURATION;
            for (FxServer.Status s : entries) {
                if (s.tag().equals(used.get("tag")) || Integer.toString(s.id()).equals(used.get("id"))) {
                    limit = Math.min(limit, s.duration());
                }
            }
            var times = new LinkedHashSet<String>();
            times.add(FxParam.time(Math.min(20, limit)));
            if (word.getRemaining().startsWith("time=")) appendUnits(times, word.getRemaining().substring(5));
            for (String time : times) {
                try {
                    FxParam.ticks("time", time, 0, limit);
                    offer(word, "time=" + time, msg("param.time"));
                } catch (FxError invalid) { /* Only offer valid group positions. */ }
            }
        }
        return word.buildFuture();
    }

    private static void offer(SuggestionsBuilder builder, String value, Component hint) {
        if (value.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase())) builder.suggest(value, hint);
    }
}
