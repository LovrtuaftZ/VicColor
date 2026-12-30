// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.List;

/** A localizable diagnostic. Offsets refer to the original, unescaped options string. */
public final class FxError extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;
    private final String code;
    private final String key;
    private final List<String> details;
    private final int start;
    private final int end;

    public FxError(String key, String code, String... details) {
        this(key, code, List.of(details), -1, -1);
    }

    private FxError(String key, String code, List<String> details, int start, int end) {
        super(key + " [" + code + "] " + String.join(" ", details));
        this.key = key;
        this.code = code;
        this.details = details;
        this.start = start;
        this.end = end;
    }

    public String code() { return code; }
    public String key() { return key; }
    public List<String> details() { return details; }
    public int start() { return start; }
    public int end() { return end; }

    public FxError at(int start, int end) {
        return new FxError(key, code, details, start, end);
    }

    public FxError in(String layer) {
        return new FxError(layer + "." + key, code, details, start, end);
    }
}
