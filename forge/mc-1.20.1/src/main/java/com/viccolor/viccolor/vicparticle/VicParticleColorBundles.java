package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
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
        reader.skipWhitespace();
        if (reader.canRead()) {
            int nextStart = reader.getCursor();
            String next = readWord(reader);
            if (DRAW_DURATION_WORD.matcher(next).matches()) {
                raw = raw + " " + next;
            } else {
                reader.setCursor(nextStart);
            }
        }
        return raw;
    }

    private static DrawDurationStrip stripDrawDuration(String raw, StringReader reader)
            throws CommandSyntaxException {
        String trimmed = raw.trim();
        if (DRAW_DURATION_GLUED.matcher(trimmed).find()) {
            throw BAD_DRAW_DURATION_SPACE.createWithContext(reader);
        }
        Matcher matcher = DRAW_DURATION_TAIL.matcher(trimmed);
        if (matcher.find()) {
            int drawDuration = Integer.parseInt(matcher.group(1));
            if (drawDuration < 1) {
                throw BAD_DRAW_DURATION.createWithContext(reader);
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
