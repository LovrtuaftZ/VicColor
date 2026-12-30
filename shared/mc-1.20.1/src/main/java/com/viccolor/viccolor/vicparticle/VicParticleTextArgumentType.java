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
import com.viccolor.viccolor.vicparticle.command.VicParticleOriginArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleSuggestionUtil;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** 读取文字内容：引号内可含空格，否则读取单个无空格词。 */
public class VicParticleTextArgumentType implements ArgumentType<String> {

    private static final VicParticleTextArgumentType INSTANCE = new VicParticleTextArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.text_expected"));

    private VicParticleTextArgumentType() {}

    public static VicParticleTextArgumentType text() {
        return INSTANCE;
    }

    /**
     * 仅供 HUD 的首个快捷参数。带引号时总是文字，裸横杠保留给完整前缀。
     * 单独的 flame 可以是文字，但 flame - 123 应保留粒子、原点、文字三项。
     * 作为单独的参数类型注册，确保客户端重建命令树后仍执行同样的消歧。
     */
    public static final class Shortcut extends VicParticleTextArgumentType {
        public static final Shortcut INSTANCE = new Shortcut();

        private Shortcut() {}

        @Override
        public String parse(StringReader reader) throws CommandSyntaxException {
            reader.skipWhitespace();
            int start = reader.getCursor();
            boolean quoted = reader.canRead() && StringReader.isQuotedStringStart(reader.peek());
            String value = super.parse(reader);
            if (!quoted && ("-".equals(value) || startsParticlePrefix(value, reader))) {
                reader.setCursor(start);
                throw EMPTY.createWithContext(reader);
            }
            return value;
        }

        private static boolean startsParticlePrefix(String value, StringReader reader) {
            if (!reader.canRead()) {
                return false;
            }
            ResourceLocation id = ResourceLocation.tryParse(value);
            if (id == null || (value.indexOf(':') < 0 && !BuiltInRegistries.PARTICLE_TYPE.containsKey(id))) {
                return false;
            }
            StringReader lookahead = new StringReader(reader);
            lookahead.skipWhitespace();
            // 在补全中保留坐标提示，避免把尚未输完的相对坐标误认成字体。
            if (!lookahead.canRead() || lookahead.peek() == '~' || lookahead.peek() == '^') {
                return true;
            }
            try {
                VicParticleOriginArgumentType.origin().parse(lookahead);
                return !lookahead.canRead() || lookahead.peek() == ' ';
            } catch (CommandSyntaxException notCoordinates) {
                return false;
            }
        }
    }

    public static String getText(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        if (!reader.canRead()) {
            throw EMPTY.createWithContext(reader);
        }
        int start = reader.getCursor();
        String value;
        if (StringReader.isQuotedStringStart(reader.peek())) {
            value = readRawQuotedString(reader);
        } else {
            while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
                reader.skip();
            }
            value = reader.getString().substring(start, reader.getCursor());
        }
        if (value.isBlank()) {
            reader.setCursor(start);
            throw EMPTY.createWithContext(reader);
        }
        return VicParticleArgumentStrings.checked(
                reader, start, value, VicParticleNetworkMessages.VicParticleTextSpawnPacket.MAX_TEXT);
    }

    private static String readRawQuotedString(StringReader reader) throws CommandSyntaxException {
        char quote = reader.read();
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        while (reader.canRead()) {
            char c = reader.read();
            if (escaped) {
                switch (c) {
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case '\\' -> out.append('\\');
                    case '"', '\'' -> out.append(c);
                    default -> out.append(c);
                }
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == quote) {
                return out.toString();
            }
            out.append(c);
        }
        throw EMPTY.createWithContext(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        return VicParticleSuggestionUtil.withDefaultFirst(
                builder, "\"Hello\"", "\"VicColor\"", "Hello", "\"Line1\\nLine2\"");
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("Hello", "\"VicColor\"", "\"Line1\\nLine2\"", "\"**Bold** *italic*\"");
    }
}
