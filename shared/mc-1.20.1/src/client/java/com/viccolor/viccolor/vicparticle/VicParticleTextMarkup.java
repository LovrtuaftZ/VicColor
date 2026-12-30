// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 解析 textContent 中的反斜杠转义与 Markdown 风格样式标记。
 *
 * <p>换行：引号内 \\n、真实换行符。
 *
 * <p>样式（成对开关）：**粗体**、*斜体*、__下划线__、~~删除线~~。
 *
 * <p>反斜杠可转义字面量字符，例如 \\*、\\_、\\~。
 */
final class VicParticleTextMarkup {

    private VicParticleTextMarkup() {}

    static List<StyledLine> parse(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        ParseContext ctx = new ParseContext();
        parseRange(text, 0, text.length(), new StyleState(), ctx);
        if (!ctx.currentLine.runs.isEmpty()) {
            ctx.finishLine();
        } else if (ctx.lines.isEmpty()) {
            ctx.lines.add(new StyledLine(List.of()));
        }
        return List.copyOf(ctx.lines);
    }

    private static void parseRange(
            String text, int start, int end, StyleState state, ParseContext ctx) {
        StringBuilder currentRun = new StringBuilder();
        int index = start;
        while (index < end) {
            char c = text.charAt(index);

            if (c == '\r' || c == '\n') {
                flushRun(currentRun, state, ctx);
                ctx.finishLine();
                if (c == '\r' && index + 1 < end && text.charAt(index + 1) == '\n') {
                    index += 2;
                } else {
                    index++;
                }
                continue;
            }

            if (c == '\\') {
                if (index + 1 >= end) {
                    currentRun.append('\\');
                    index++;
                    continue;
                }
                char next = text.charAt(index + 1);
                if (next == 'n') {
                    flushRun(currentRun, state, ctx);
                    ctx.finishLine();
                    index += 2;
                    continue;
                }
                if (next == 'r') {
                    flushRun(currentRun, state, ctx);
                    ctx.finishLine();
                    index += 2;
                    if (index < end && text.charAt(index) == '\n') {
                        index++;
                    }
                    continue;
                }
                if (next == 't') {
                    currentRun.append('\t');
                    index += 2;
                    continue;
                }
                currentRun.append(next);
                index += 2;
                continue;
            }

            LatexCommand latex = matchLatexCommand(text, index);
            if (latex != null && latex.contentEnd <= end) {
                flushRun(currentRun, state, ctx);
                StyleState inner = state.copy();
                latex.applyStyle(inner);
                parseRange(text, latex.contentStart, latex.contentEnd, inner, ctx);
                index = skipWhitespace(text, latex.afterIndex);
                continue;
            }

            if (c == '*' && index + 1 < end && text.charAt(index + 1) == '*') {
                flushRun(currentRun, state, ctx);
                state.bold = !state.bold;
                index += 2;
                continue;
            }
            if (c == '*') {
                flushRun(currentRun, state, ctx);
                state.italic = !state.italic;
                index++;
                continue;
            }
            if (c == '_' && index + 1 < end && text.charAt(index + 1) == '_') {
                flushRun(currentRun, state, ctx);
                state.underline = !state.underline;
                index += 2;
                continue;
            }
            if (c == '~' && index + 1 < end && text.charAt(index + 1) == '~') {
                flushRun(currentRun, state, ctx);
                state.strikethrough = !state.strikethrough;
                index += 2;
                continue;
            }

            currentRun.append(c);
            index++;
        }
        flushRun(currentRun, state, ctx);
    }

    private static LatexCommand matchLatexCommand(String text, int index) {
        if (text.charAt(index) != '\\') {
            return null;
        }
        int nameStart = index + 1;
        int nameEnd = nameStart;
        while (nameEnd < text.length() && Character.isLetter(text.charAt(nameEnd))) {
            nameEnd++;
        }
        if (nameEnd == nameStart) {
            return null;
        }
        String name = text.substring(nameStart, nameEnd).toLowerCase(Locale.ROOT);
        StyleFlag flag =
                switch (name) {
                    case "textbf", "bf" -> StyleFlag.BOLD;
                    case "textit", "emph", "it" -> StyleFlag.ITALIC;
                    case "underline" -> StyleFlag.UNDERLINE;
                    case "sout", "st" -> StyleFlag.STRIKETHROUGH;
                    default -> null;
                };
        if (flag == null) {
            return null;
        }
        int braceStart = skipWhitespace(text, nameEnd);
        if (braceStart >= text.length() || text.charAt(braceStart) != '{') {
            return null;
        }
        int braceEnd = findMatchingBrace(text, braceStart);
        if (braceEnd < 0) {
            return null;
        }
        return new LatexCommand(flag, braceStart + 1, braceEnd, braceEnd + 1);
    }

    private static int findMatchingBrace(String text, int openIndex) {
        int depth = 0;
        for (int i = openIndex; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                i++;
                continue;
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static int skipWhitespace(String text, int index) {
        while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
            index++;
        }
        return index;
    }

    private static void flushRun(StringBuilder currentRun, StyleState state, ParseContext ctx) {
        if (currentRun.isEmpty()) {
            return;
        }
        ctx.currentLine.runs.add(
                new StyledRun(
                        currentRun.toString(),
                        state.bold,
                        state.italic,
                        state.underline,
                        state.strikethrough));
        currentRun.setLength(0);
    }

    private static final class ParseContext {
        final List<StyledLine> lines = new ArrayList<>();
        StyledLineBuilder currentLine = new StyledLineBuilder();

        void finishLine() {
            lines.add(currentLine.build());
            currentLine = new StyledLineBuilder();
        }
    }

    private enum StyleFlag {
        BOLD,
        ITALIC,
        UNDERLINE,
        STRIKETHROUGH
    }

    private record LatexCommand(StyleFlag flag, int contentStart, int contentEnd, int afterIndex) {
        void applyStyle(StyleState state) {
            switch (flag) {
                case BOLD -> state.bold = true;
                case ITALIC -> state.italic = true;
                case UNDERLINE -> state.underline = true;
                case STRIKETHROUGH -> state.strikethrough = true;
                default -> {}
            }
        }
    }

    private static final class StyleState {
        boolean bold;
        boolean italic;
        boolean underline;
        boolean strikethrough;

        StyleState copy() {
            StyleState copy = new StyleState();
            copy.bold = bold;
            copy.italic = italic;
            copy.underline = underline;
            copy.strikethrough = strikethrough;
            return copy;
        }
    }

    private static final class StyledLineBuilder {
        final List<StyledRun> runs = new ArrayList<>();

        StyledLine build() {
            return new StyledLine(List.copyOf(runs));
        }
    }

    static record StyledLine(List<StyledRun> runs) {}

    static record StyledRun(
            String text,
            boolean bold,
            boolean italic,
            boolean underline,
            boolean strikethrough) {}
}
