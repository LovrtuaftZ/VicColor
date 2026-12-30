// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** 指令中的字符串按解码后的长度检查，与 FriendlyByteBuf.writeUtf 的单位一致。 */
final class VicParticleArgumentStrings {
    private static final Dynamic2CommandExceptionType TOO_LONG =
            new Dynamic2CommandExceptionType(
                    (actual, max) -> Component.translatable(
                            "commands.viccolor.vicparticle.argument_too_long", actual, max));

    private VicParticleArgumentStrings() {}

    static String checked(StringReader reader, int start, String value, int max)
            throws CommandSyntaxException {
        if (value.length() > max) {
            reader.setCursor(start);
            throw TOO_LONG.createWithContext(reader, value.length(), max);
        }
        return value;
    }

    /** 资源在客户端解析。允许本地非 ASCII 文件名，服务端只检查语法和包长度。 */
    static String readResource(
            StringReader reader, SimpleCommandExceptionType expected, int max, boolean sequence)
            throws CommandSyntaxException {
        reader.skipWhitespace();
        int start = reader.getCursor();
        boolean quoted = reader.canRead() && StringReader.isQuotedStringStart(reader.peek());
        String value;
        if (quoted) {
            value = reader.readQuotedString();
        } else {
            while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
                reader.skip();
            }
            value = reader.getString().substring(start, reader.getCursor());
        }
        checked(reader, start, value, max);
        String leaf = value.substring(Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\')) + 1);
        if (leaf.isBlank() || ".".equals(leaf) || "..".equals(leaf) || (!quoted && "-".equals(value))
                || leaf.chars().anyMatch(c -> Character.isISOControl(c) || "<>\"|?*".indexOf(c) >= 0)
                || (sequence ? !validSequenceId(value) : leaf.indexOf(':') >= 0)) {
            reader.setCursor(start);
            throw expected.createWithContext(reader);
        }
        return value;
    }

    private static boolean validSequenceId(String value) {
        if (value.contains("..")) {
            return false;
        }
        int colon = value.indexOf(':');
        return colon < 0 || (colon > 0 && colon < value.length() - 1 && ResourceLocation.tryParse(value) != null);
    }
}
