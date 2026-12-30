// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

public final class ChromaColorSelection {

    private final ChromaVariant preset;
    private final int rgb;

    private ChromaColorSelection(ChromaVariant preset, int rgb) {
        this.preset = preset;
        this.rgb = rgb & 0xFFFFFF;
    }

    public static ChromaColorSelection preset(ChromaVariant variant) {
        return new ChromaColorSelection(variant, variant.packRgb());
    }

    public static ChromaColorSelection custom(int rgb) {
        return new ChromaColorSelection(null, rgb);
    }

    public boolean isCustom() {
        return preset == null;
    }

    public ChromaVariant getPreset() {
        return preset;
    }

    public ChromaVariant blockVariant() {
        return preset != null ? preset : ChromaVariant.CUSTOM;
    }

    public int getRgb() {
        return rgb;
    }

    public int getRed() {
        return (rgb >> 16) & 0xFF;
    }

    public int getGreen() {
        return (rgb >> 8) & 0xFF;
    }

    public int getBlue() {
        return rgb & 0xFF;
    }

    public float getRedFloat() {
        return getRed() / 255.0F;
    }

    public float getGreenFloat() {
        return getGreen() / 255.0F;
    }

    public float getBlueFloat() {
        return getBlue() / 255.0F;
    }
}
