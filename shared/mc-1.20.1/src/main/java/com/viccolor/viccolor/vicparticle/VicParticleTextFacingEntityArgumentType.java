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
import com.viccolor.viccolor.vicparticle.command.VicParticleDashUtil;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** 文本 {@code facingEntity}：{@code -} 或单一实体选择器（{@code @p/@s/@r}、在线玩家名等）。 */
public final class VicParticleTextFacingEntityArgumentType implements ArgumentType<String> {

    private static final VicParticleTextFacingEntityArgumentType INSTANCE =
            new VicParticleTextFacingEntityArgumentType();

    private static final SimpleCommandExceptionType NOT_FOUND =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.facing_entity_not_found"));
    private static final SimpleCommandExceptionType TOO_MANY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.facing_entity_too_many"));

    private VicParticleTextFacingEntityArgumentType() {}

    public static VicParticleTextFacingEntityArgumentType facingEntity() {
        return INSTANCE;
    }

    public static String getRaw(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    public static Entity resolveEntity(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        if (!VicParticleCommandArgs.has(ctx, name)) {
            return null;
        }
        String raw = getRaw(ctx, name);
        if (VicParticleDashUtil.isStringDash(raw)) {
            return null;
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith("@")) {
            ServerPlayer player = ctx.getSource().getServer().getPlayerList().getPlayerByName(trimmed);
            if (player != null) {
                return player;
            }
        }
        EntitySelector selector = parseSelector(trimmed);
        List<? extends Entity> found = selector.findEntities(ctx.getSource());
        if (found.isEmpty()) {
            throw NOT_FOUND.create();
        }
        if (found.size() > 1) {
            throw TOO_MANY.create();
        }
        return found.get(0);
    }

    private static EntitySelector parseSelector(String raw) throws CommandSyntaxException {
        String trimmed = raw.trim();
        if (trimmed.startsWith("@")) {
            return new EntitySelectorParser(new StringReader(trimmed), true).parse();
        }
        return new EntitySelectorParser(new StringReader("@a[name=" + quoteName(trimmed) + ",limit=1]"), true)
                .parse();
    }

    private static String quoteName(String name) {
        if (name.indexOf(' ') >= 0 || name.indexOf('"') >= 0) {
            return "\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
        return name;
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return "-";
        }
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw NOT_FOUND.createWithContext(reader);
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        if ("@p".startsWith(remaining)) {
            builder.suggest("@p");
        }
        if ("@s".startsWith(remaining)) {
            builder.suggest("@s");
        }
        if ("@r".startsWith(remaining)) {
            builder.suggest("@r");
        }
        if (context.getSource() instanceof CommandSourceStack stack) {
            for (ServerPlayer player : stack.getServer().getPlayerList().getPlayers()) {
                String playerName = player.getGameProfile().getName();
                if (playerName.toLowerCase().startsWith(remaining)) {
                    builder.suggest(playerName);
                }
            }
        }
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("-", "@p", "@s", "@r", "Steve");
    }
}
