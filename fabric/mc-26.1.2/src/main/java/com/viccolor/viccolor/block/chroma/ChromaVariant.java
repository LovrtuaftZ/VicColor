// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.minecraft.util.StringRepresentable;

public enum ChromaVariant implements StringRepresentable {
    GREEN("green", 0, 255, 0),
    BLUE("blue", 0, 0, 255),
    RED("red", 255, 0, 0),
    CUSTOM("custom", 0, 0, 0);

    public static final ChromaVariant[] VALUES = values();
    public static final ChromaVariant[] PRESETS = {GREEN, BLUE, RED};

    private final String name;
    private final int red;
    private final int green;
    private final int blue;

    ChromaVariant(String name, int red, int green, int blue) {
        this.name = name;
        this.red = red;
        this.green = green;
        this.blue = blue;
    }

    public int getRed() {
        return red;
    }

    public int getGreen() {
        return green;
    }

    public int getBlue() {
        return blue;
    }

    public float getRedFloat() {
        return red / 255.0F;
    }

    public float getGreenFloat() {
        return green / 255.0F;
    }

    public float getBlueFloat() {
        return blue / 255.0F;
    }

    public int packRgb() {
        return (red << 16) | (green << 8) | blue;
    }

    public String getTranslationKey() {
        return "chroma.viccolor.variant." + name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public static ChromaVariant byName(String name) {
        for (ChromaVariant variant : VALUES) {
            if (variant.name.equals(name)) {
                return variant;
            }
        }
        return GREEN;
    }
}
