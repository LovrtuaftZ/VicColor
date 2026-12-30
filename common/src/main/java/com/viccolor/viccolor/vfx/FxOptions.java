// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Flat key=value grammar. Quoted values support \" and \\; '=' inside selectors is data. */
public final class FxOptions {
    public static final int MAX_LENGTH = 4096;
    private record Token(int start, int end, String value) {}
    private final Map<String, Token> words = new LinkedHashMap<>();

    private FxOptions() {}

    public static FxOptions read(String text) {
        FxOptions options = new FxOptions();
        int n = text.length();
        if (n > MAX_LENGTH) throw new FxError("…", "length", "" + MAX_LENGTH).at(MAX_LENGTH, n);
        int i = 0;
        while (i < n) {
            if (space(text.charAt(i))) { i++; continue; }
            int start = i;
            while (i < n && !space(text.charAt(i)) && text.charAt(i) != '=') i++;
            String key = text.substring(start, i);
            if (!key.matches("[a-z][a-z0-9_]{0,31}") || i == n || text.charAt(i) != '=') {
                throw new FxError(key, "assignment").at(start, Math.max(i, start + 1));
            }
            int valueStart = ++i;
            String value;
            if (i < n && text.charAt(i) == '"') {
                i++;
                StringBuilder decoded = new StringBuilder();
                while (i < n && text.charAt(i) != '"') {
                    char ch = text.charAt(i++);
                    if (ch == '\\') {
                        if (i >= n || (text.charAt(i) != '"' && text.charAt(i) != '\\')) {
                            throw new FxError(key, "escape").at(i - 1, Math.min(i + 1, n));
                        }
                        ch = text.charAt(i++);
                    }
                    decoded.append(ch);
                }
                if (i == n || (++i < n && !space(text.charAt(i)))) {
                    throw new FxError(key, "quote").at(valueStart, Math.min(i + 1, n));
                }
                value = decoded.toString();
            } else {
                while (i < n && !space(text.charAt(i))) i++;
                value = text.substring(valueStart, i);
                if (value.indexOf('"') >= 0 || value.indexOf('\\') >= 0) {
                    throw new FxError(key, "quote").at(valueStart, i);
                }
            }
            if (value.isBlank() || value.codePoints().anyMatch(Character::isISOControl)) {
                throw new FxError(key, "value").at(start, i);
            }
            if (options.words.putIfAbsent(key, new Token(start, i, value)) != null) {
                throw new FxError(key, "duplicate").at(start, i);
            }
        }
        return options;
    }

    public Map<String, String> values() {
        Map<String, String> values = new LinkedHashMap<>();
        words.forEach((k, token) -> values.put(k, token.value));
        return Collections.unmodifiableMap(values);
    }

    public FxError locate(FxError error) {
        Token token = words.get(error.key());
        return token == null ? error : error.at(token.start, token.end);
    }

    public static String quote(String value) {
        if (value.indexOf('"') < 0 && value.indexOf('\\') < 0 && value.chars().noneMatch(Character::isWhitespace)) {
            return value;
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /** Completion edits only the active token, including when the preceding selector was quoted. */
    public static int lastStart(String text) {
        boolean quoted = false;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted && ch == '\\') i++;
            else if (ch == '"') quoted = !quoted;
            else if (!quoted && space(ch)) start = i + 1;
        }
        return start;
    }

    public static FxError unknown(String key, String value, Set<String> allowed) {
        String closest = null;
        int score = 3;
        if (key.length() <= 32) {
            for (String name : allowed) {
                int distance = distance(key, name);
                if (distance < score) {
                    score = distance;
                    closest = name;
                }
            }
        }
        return closest == null ? new FxError(key, "unsupported", String.join(", ", allowed))
                : new FxError(key, "typo", closest + "=" + quote(value));
    }

    private static boolean space(char ch) { return ch == ' ' || ch == '\t'; }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j < row.length; j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int last = row[0]++;
            for (int j = 1; j < row.length; j++) {
                int old = row[j];
                int diff = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                row[j] = Math.min(Math.min(row[j - 1], old) + 1, last + diff);
                last = old;
            }
        }
        return row[b.length()];
    }
}
