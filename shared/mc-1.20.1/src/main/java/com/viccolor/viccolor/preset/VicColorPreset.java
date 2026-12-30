// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public class VicColorPreset {

    private static final Set<String> ALLOWED_BLOCK_TYPES = Set.of("pulse", "repeat", "chain");
    public static final String TAG_PATTERN = "pattern";
    public static final String TAG_ANIMATION = "animation";
    public static final String TAG_TEXT = "text";

    private final String name;
    private final String command;
    private final String blockType;
    private final String icon;
    private final boolean isBuiltin;
    private final String fileStem;
    private final String categoryTag;
    private final boolean conditional;
    private final boolean alwaysActive;

    public VicColorPreset(String name, String command, String blockType, String icon, boolean isBuiltin) {
        this(name, command, blockType, icon, isBuiltin, sanitize(name), TAG_PATTERN);
    }

    public VicColorPreset(String name, String command, String blockType, String icon, boolean isBuiltin, String fileStem) {
        this(name, command, blockType, icon, isBuiltin, fileStem, TAG_PATTERN);
    }

    public VicColorPreset(String name, String command, String blockType, String icon, boolean isBuiltin, String fileStem, String categoryTag) {
        this(name, command, blockType, icon, isBuiltin, fileStem, categoryTag, false, false);
    }

    public VicColorPreset(
            String name,
            String command,
            String blockType,
            String icon,
            boolean isBuiltin,
            String fileStem,
            String categoryTag,
            boolean conditional,
            boolean alwaysActive) {
        this.name = sanitize(name);
        this.command = normalizeLegacyText(sanitize(command));
        this.blockType = sanitize(blockType).toLowerCase(Locale.ROOT);
        this.icon = sanitize(icon);
        this.isBuiltin = isBuiltin;
        this.fileStem = sanitizeFileStem(fileStem);
        this.categoryTag = normalizeTag(categoryTag);
        this.conditional = conditional;
        this.alwaysActive = alwaysActive;
    }

    public String getName() {
        return name;
    }

    public String getCommand() {
        return command;
    }

    public String getBlockType() {
        return blockType;
    }

    public String getIcon() {
        return icon;
    }

    public boolean isBuiltin() {
        return isBuiltin;
    }

    public String getFileStem() {
        return fileStem;
    }

    public String getCategoryTag() {
        return categoryTag;
    }

    public boolean isAnimationTag() {
        return TAG_ANIMATION.equals(categoryTag);
    }

    public boolean isPatternTag() {
        return TAG_PATTERN.equals(categoryTag);
    }

    public boolean isTextTag() {
        return TAG_TEXT.equals(categoryTag);
    }

    /** 导出界面标签按钮：图案 → 动画 → 文本 → 图案 */
    public static String cycleTag(String current) {
        if (TAG_PATTERN.equals(current)) {
            return TAG_ANIMATION;
        }
        if (TAG_ANIMATION.equals(current)) {
            return TAG_TEXT;
        }
        return TAG_PATTERN;
    }

    public static String tagDisplayLabel(String tag) {
        if (TAG_ANIMATION.equals(tag)) {
            return "动画";
        }
        if (TAG_TEXT.equals(tag)) {
            return "文本";
        }
        return "图案";
    }

    public boolean isConditional() {
        return conditional;
    }

    public boolean isAlwaysActive() {
        return alwaysActive;
    }

    /** Keep large wire-only presets readable, but never write an unrepresentable NBT string. */
    public static boolean fitsCommandBlock(String command) {
        if (command == null || command.length() > VicParticleNetworkMessages.MAX_PRESET_COMMAND) return false;
        int bytes = 0;
        for (int i = 0; i < command.length(); i++) {
            char ch = command.charAt(i);
            if (ch == '\n' || ch == '\r') return false;
            // Modified UTF-8, just as in DataOutput.writeUTF used by StringTag.
            bytes += ch >= 1 && ch <= 0x7F ? 1 : ch <= 0x7FF ? 2 : 3;
            if (bytes > 65_535) return false;
        }
        return true;
    }

    public boolean isValid() {
        return !name.isEmpty()
                && name.length() <= VicParticleNetworkMessages.MAX_EXPR
                && !command.isEmpty()
                && command.length() <= VicParticleNetworkMessages.MAX_PRESET_COMMAND
                && !icon.isEmpty()
                && icon.length() <= VicParticleNetworkMessages.MAX_EXPR
                && fileStem.length() <= VicParticleNetworkMessages.MAX_EXPR
                && ALLOWED_BLOCK_TYPES.contains(blockType);
    }

    public boolean isAllowedBlockType() {
        return ALLOWED_BLOCK_TYPES.contains(blockType);
    }

    public static boolean isAllowedBlockType(String blockType) {
        if (blockType == null) {
            return false;
        }
        return ALLOWED_BLOCK_TYPES.contains(blockType.toLowerCase(Locale.ROOT));
    }

    // The 1.x manual's rising-text sample put two redundant dashes around six
    // formula slots. Correct only that published tail in memory. No file is rewritten.
    private static String normalizeLegacyText(String value) {
        if (!value.startsWith("/particlevic text ") && !value.startsWith("particlevic text ")) {
            return value;
        }
        String transform = " drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0";
        String rise = "1.5*(1-pow(1-groupT/(groupT+60),3))";
        String legacy = transform + " - - " + rise + " - - - - -";
        if (!value.endsWith(legacy) || value.length() > VicParticleNetworkMessages.MAX_PRESET_COMMAND) {
            return value;
        }
        return value.substring(0, value.length() - legacy.length()) + transform + " - " + rise + " - - - -";
    }

    private static String sanitize(String value) {
        return value == null ? "" : value.trim();
    }

    private static String sanitizeFileStem(String value) {
        String sanitized = sanitize(value);
        if (sanitized.endsWith(".pvic")) {
            sanitized = sanitized.substring(0, sanitized.length() - ".pvic".length());
        }
        if (sanitized.endsWith(".png")) {
            sanitized = sanitized.substring(0, sanitized.length() - ".png".length());
        }
        return sanitized;
    }

    private static String normalizeTag(String value) {
        String sanitized = sanitize(value);
        if (sanitized.isEmpty()) {
            return TAG_PATTERN;
        }
        String lower = sanitized.toLowerCase(Locale.ROOT);
        if (TAG_ANIMATION.equals(lower) || "animated".equals(lower) || "动画".equals(sanitized)) {
            return TAG_ANIMATION;
        }
        if (TAG_TEXT.equals(lower) || "文本".equals(sanitized)) {
            return TAG_TEXT;
        }
        if (TAG_PATTERN.equals(lower) || "shape".equals(lower) || "图案".equals(sanitized)) {
            return TAG_PATTERN;
        }
        return TAG_PATTERN;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof VicColorPreset that)) {
            return false;
        }
        return isBuiltin == that.isBuiltin
                && Objects.equals(name, that.name)
                && Objects.equals(command, that.command)
                && Objects.equals(blockType, that.blockType)
                && Objects.equals(icon, that.icon)
                && Objects.equals(fileStem, that.fileStem)
                && Objects.equals(categoryTag, that.categoryTag)
                && conditional == that.conditional
                && alwaysActive == that.alwaysActive;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, command, blockType, icon, isBuiltin, fileStem, categoryTag, conditional, alwaysActive);
    }
}
