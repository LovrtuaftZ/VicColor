// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.viccolor.viccolor.vicparticle.command.VicParticleDashUtil;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

/**
 * 解析 {@code colorBundle} Brigadier 参数：{@code spatialR|G|B|A|globalR|G|B|A}（shape）或 4 段单色（single）。
 * 段内 {@code _} / {@code -} / {@code default} 表示该通道默认 1.0；整包可写 {@code default} 或 {@code *}。
 * <p>参数位于命令中部时只消费本参数所需词元，不会吞掉后续参数。</p>
 * <p>{@code drawDuration:N} 与颜色段之间<strong>必须有空格</strong>（single / shape 一致），例如
 * {@code default drawDuration:60}、{@code 1|1|1|1 drawDuration:20}；无空格粘连无效。</p>
 */
public final class VicParticleColorBundles {

    private static final SimpleCommandExceptionType BAD_COUNT =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.color_bundle_count"));

    private static final SimpleCommandExceptionType BAD_DRAW_DURATION =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.draw_duration"));

    private static final SimpleCommandExceptionType BAD_DRAW_DURATION_SPACE =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.draw_duration_space"));

    private static final SimpleCommandExceptionType PREFIX_DRAW_DURATION_NOT_IN_COLOR =
            new SimpleCommandExceptionType(
                    Component.translatable(
                            "commands.viccolor.vicparticle.prefix_draw_duration_not_in_color"));

    /** 仅匹配「空格 + drawDuration:N」在整段参数末尾（single / shape 统一）。 */
    private static final Pattern DRAW_DURATION_TAIL =
            Pattern.compile("\\s+drawDuration:(\\d+)\\s*$", Pattern.CASE_INSENSITIVE);

    /** 检测无空格粘连的 drawDuration（如 {@code 1|1|1|1drawDuration:1}）。 */
    private static final Pattern DRAW_DURATION_GLUED =
            Pattern.compile("(?<!\\s)drawDuration:\\d+", Pattern.CASE_INSENSITIVE);

    private static final Pattern DRAW_DURATION_WORD =
            Pattern.compile("drawDuration:(\\d+)", Pattern.CASE_INSENSITIVE);

    private VicParticleColorBundles() {}

    public static ShapeColorBundleParseResult parseShapeGreedy(StringReader reader)
            throws CommandSyntaxException {
        DrawDurationStrip strip = stripDrawDuration(readColorBundleToken(reader), reader);
        String[] channels = parseRaw(strip.colorRaw(), 8, reader);
        return new ShapeColorBundleParseResult(channels, strip.drawDuration());
    }

    /** P8 前缀 {@code color}：仅读一个词元（或引号整段），不含 {@code drawDuration:N}。 */
    public static ShapeColorBundleParseResult parseShapePrefix(StringReader reader)
            throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return new ShapeColorBundleParseResult(VicParticleCommandDefaults.shapeColorBundle(), 0);
        }
        String raw = readPrefixColorToken(reader);
        rejectEmbeddedDrawDuration(raw, reader);
        String[] channels = parseRaw(raw.trim(), 8, reader);
        return new ShapeColorBundleParseResult(channels, 0);
    }

    /** P8 前缀 {@code color}（single 4 通道）。 */
    public static String[] parseSinglePrefix(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleCommandDefaults.singleColorBundle();
        }
        String raw = readPrefixColorToken(reader);
        rejectEmbeddedDrawDuration(raw, reader);
        return parseRaw(raw.trim(), 4, reader);
    }

    public static String[] parseGreedy(StringReader reader, int expected) throws CommandSyntaxException {
        DrawDurationStrip strip = stripDrawDuration(readColorBundleToken(reader), reader);
        // drawDuration 仅 shape 生效；single 若写出（带空格）则剥离后忽略，避免误当成颜色段
        return parseRaw(strip.colorRaw(), expected, reader);
    }

    /**
     * 读取颜色包：引号整段，或 1~2 个无空格词（第二词须为独立的 {@code drawDuration:N}，与第一词以空格拼接）。
     */
    private static String readColorBundleToken(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        if (!reader.canRead()) {
            throw BAD_COUNT.createWithContext(reader);
        }
        if (StringReader.isQuotedStringStart(reader.peek())) {
            return reader.readString();
        }
        String raw = readWord(reader);
        // Brigadier 在参数之间自行消费分隔空格。只有匹配旧动画后缀才跨过该空格。
        int separator = reader.getCursor();
        reader.skipWhitespace();
        if (!reader.canRead()) {
            return raw;
        }
        String next = readWord(reader);
        if (DRAW_DURATION_WORD.matcher(next).matches()) {
            return raw + " " + next;
        }
        reader.setCursor(separator);
        return raw;
    }

    /** P8 前缀颜色：单个词元或引号字符串，不读取后续 drawDuration 词。 */
    private static String readPrefixColorToken(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        if (!reader.canRead()) {
            throw BAD_COUNT.createWithContext(reader);
        }
        if (StringReader.isQuotedStringStart(reader.peek())) {
            return reader.readString();
        }
        return readWord(reader);
    }

    private static void rejectEmbeddedDrawDuration(String raw, StringReader reader)
            throws CommandSyntaxException {
        String trimmed = raw.trim();
        if (DRAW_DURATION_GLUED.matcher(trimmed).find()
                || DRAW_DURATION_TAIL.matcher(trimmed).find()
                || DRAW_DURATION_WORD.matcher(trimmed).matches()) {
            throw PREFIX_DRAW_DURATION_NOT_IN_COLOR.createWithContext(reader);
        }
    }

    private static DrawDurationStrip stripDrawDuration(String raw, StringReader reader)
            throws CommandSyntaxException {
        String trimmed = raw.trim();
        if (DRAW_DURATION_GLUED.matcher(trimmed).find()) {
            throw reader != null
                    ? BAD_DRAW_DURATION_SPACE.createWithContext(reader)
                    : BAD_DRAW_DURATION_SPACE.create();
        }
        Matcher matcher = DRAW_DURATION_TAIL.matcher(trimmed);
        if (matcher.find()) {
            int drawDuration;
            try {
                drawDuration = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException outOfRange) {
                throw reader != null ? BAD_DRAW_DURATION.createWithContext(reader) : BAD_DRAW_DURATION.create();
            }
            if (drawDuration < 1) {
                throw reader != null ? BAD_DRAW_DURATION.createWithContext(reader) : BAD_DRAW_DURATION.create();
            }
            String colorRaw = trimmed.substring(0, matcher.start()).trim();
            return new DrawDurationStrip(colorRaw, drawDuration);
        }
        return new DrawDurationStrip(trimmed, 0);
    }

    private static String readWord(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw BAD_COUNT.createWithContext(reader);
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    public static String[] parseShape(String raw) throws CommandSyntaxException {
        DrawDurationStrip strip = stripDrawDuration(raw, null);
        return parseRaw(strip.colorRaw(), 8, null);
    }

    public static String[] parseSingle(String raw) throws CommandSyntaxException {
        DrawDurationStrip strip = stripDrawDuration(raw, null);
        return parseRaw(strip.colorRaw(), 4, null);
    }

    private static String[] parseRaw(String raw, int expected, StringReader reader)
            throws CommandSyntaxException {
        if (raw == null || raw.isBlank()) {
            throw reader != null ? BAD_COUNT.createWithContext(reader) : BAD_COUNT.create();
        }
        String trimmed = raw.trim();
        if ("default".equalsIgnoreCase(trimmed) || "*".equals(trimmed)) {
            String[] out = new String[expected];
            Arrays.fill(out, "-");
            return out;
        }
        return splitChannels(trimmed, expected, reader);
    }

    private static String[] splitChannels(String raw, int expected, StringReader reader)
            throws CommandSyntaxException {
        String[] parts = raw.split("\\|", -1);
        if (parts.length != expected) {
            throw reader != null ? BAD_COUNT.createWithContext(reader) : BAD_COUNT.create();
        }
        String[] out = new String[expected];
        for (int i = 0; i < expected; i++) {
            String s = parts[i].trim();
            if (s.isEmpty()
                    || "_".equals(s)
                    || "-".equals(s)
                    || "default".equalsIgnoreCase(s)) {
                out[i] = "-";
            } else {
                out[i] = s;
            }
        }
        return out;
    }

    private record DrawDurationStrip(String colorRaw, int drawDuration) {}
}
