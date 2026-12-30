// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class ChromaColorPickerWidget extends AbstractWidget {

    private static final int SV_SIZE = 100;
    private static final int HUE_BAR_HEIGHT = 10;
    private static final int SECTION_GAP = 6;
    private static final int CURSOR_SIZE = 4;

    private float hue;
    private float saturation = 1.0F;
    private float value = 1.0F;
    private final IntConsumer onColorChanged;

    private enum DragTarget {
        NONE,
        SV,
        HUE
    }

    private DragTarget dragTarget = DragTarget.NONE;

    public ChromaColorPickerWidget(int x, int y, IntConsumer onColorChanged) {
        super(
                x,
                y,
                SV_SIZE,
                SV_SIZE + SECTION_GAP + HUE_BAR_HEIGHT,
                Component.translatable("screen.viccolor.chroma_block.custom_color"));
        this.onColorChanged = onColorChanged;
        setColor(ChromaVariant.GREEN.packRgb());
    }

    public void setColor(int rgb) {
        float[] hsv = rgbToHsv(rgb & 0xFFFFFF);
        hue = hsv[0];
        saturation = hsv[1];
        value = hsv[2];
    }

    public int getColor() {
        return hsvToRgb(hue, saturation, value);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || !this.active || !this.visible || !this.isHovered()) {
            return false;
        }
        if (inSvArea(event.x(), event.y())) {
            dragTarget = DragTarget.SV;
            updateSv(event.x(), event.y());
            return true;
        }
        if (inHueArea(event.x(), event.y())) {
            dragTarget = DragTarget.HUE;
            updateHue(event.x());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() != 0 || dragTarget == DragTarget.NONE) {
            return false;
        }
        if (dragTarget == DragTarget.SV) {
            updateSv(event.x(), event.y());
            return true;
        }
        updateHue(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            dragTarget = DragTarget.NONE;
        }
        return super.mouseReleased(event);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderSvSquare(graphics);
        renderHueBar(graphics);
        renderCursors(graphics);
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(
                NarratedElementType.TITLE, Component.translatable("screen.viccolor.chroma_block.custom_color"));
    }

    private void updateSv(double mouseX, double mouseY) {
        saturation = clamp01((float) (mouseX - getX()) / SV_SIZE);
        value = clamp01(1.0F - (float) (mouseY - getY()) / SV_SIZE);
        onColorChanged.accept(getColor());
    }

    private void updateHue(double mouseX) {
        hue = clamp01((float) (mouseX - getX()) / SV_SIZE);
        onColorChanged.accept(getColor());
    }

    private boolean inSvArea(double mouseX, double mouseY) {
        return mouseX >= getX()
                && mouseX < getX() + SV_SIZE
                && mouseY >= getY()
                && mouseY < getY() + SV_SIZE;
    }

    private boolean inHueArea(double mouseX, double mouseY) {
        int hueY = getY() + SV_SIZE + SECTION_GAP;
        return mouseX >= getX()
                && mouseX < getX() + SV_SIZE
                && mouseY >= hueY
                && mouseY < hueY + HUE_BAR_HEIGHT;
    }

    private void renderSvSquare(GuiGraphicsExtractor graphics) {
        int x = getX();
        int y = getY();
        graphics.fill(x - 1, y - 1, x + SV_SIZE + 1, y + SV_SIZE + 1, 0xFF000000);
        for (int row = 0; row < SV_SIZE; row++) {
            float rowValue = 1.0F - (float) row / SV_SIZE;
            int left = hsvToArgb(hue, 0.0F, rowValue);
            int right = hsvToArgb(hue, 1.0F, rowValue);
            graphics.fillGradient(x, y + row, x + SV_SIZE, y + row + 1, left, right);
        }
    }

    private void renderHueBar(GuiGraphicsExtractor graphics) {
        int x = getX();
        int y = getY() + SV_SIZE + SECTION_GAP;
        graphics.fill(x - 1, y - 1, x + SV_SIZE + 1, y + HUE_BAR_HEIGHT + 1, 0xFF000000);
        for (int column = 0; column < SV_SIZE; column++) {
            float columnHue = (float) column / SV_SIZE;
            graphics.fill(x + column, y, x + column + 1, y + HUE_BAR_HEIGHT, hsvToArgb(columnHue, 1.0F, 1.0F));
        }
    }

    private void renderCursors(GuiGraphicsExtractor graphics) {
        int svCursorX = getX() + Math.round(saturation * (SV_SIZE - 1));
        int svCursorY = getY() + Math.round((1.0F - value) * (SV_SIZE - 1));
        drawCursor(graphics, svCursorX, svCursorY);

        int hueY = getY() + SV_SIZE + SECTION_GAP + HUE_BAR_HEIGHT / 2;
        int hueCursorX = getX() + Math.round(hue * (SV_SIZE - 1));
        drawCursor(graphics, hueCursorX, hueY);
    }

    private static void drawCursor(GuiGraphicsExtractor graphics, int centerX, int centerY) {
        int left = centerX - CURSOR_SIZE;
        int top = centerY - CURSOR_SIZE;
        int right = centerX + CURSOR_SIZE + 1;
        int bottom = centerY + CURSOR_SIZE + 1;
        graphics.fill(left, top, right, bottom, 0xFFFFFFFF);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF000000);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static int hsvToArgb(float h, float s, float v) {
        return hsvToRgb(h, s, v) | 0xFF000000;
    }

    private static int hsvToRgb(float h, float s, float v) {
        h = clamp01(h);
        s = clamp01(s);
        v = clamp01(v);

        if (s <= 0.0F) {
            int channel = Math.round(v * 255.0F);
            return (channel << 16) | (channel << 8) | channel;
        }

        float hueSegment = h * 6.0F;
        int segment = (int) hueSegment;
        float fraction = hueSegment - segment;
        float p = v * (1.0F - s);
        float q = v * (1.0F - s * fraction);
        float t = v * (1.0F - s * (1.0F - fraction));

        return switch (segment % 6) {
            case 0 -> packRgb(v, t, p);
            case 1 -> packRgb(q, v, p);
            case 2 -> packRgb(p, v, t);
            case 3 -> packRgb(p, q, v);
            case 4 -> packRgb(t, p, v);
            default -> packRgb(v, p, q);
        };
    }

    private static float[] rgbToHsv(int rgb) {
        float red = ((rgb >> 16) & 0xFF) / 255.0F;
        float green = ((rgb >> 8) & 0xFF) / 255.0F;
        float blue = (rgb & 0xFF) / 255.0F;

        float max = Math.max(red, Math.max(green, blue));
        float min = Math.min(red, Math.min(green, blue));
        float delta = max - min;

        float hue;
        if (delta <= 0.00001F) {
            hue = 0.0F;
        } else if (max == red) {
            hue = (green - blue) / delta;
            if (green < blue) {
                hue += 6.0F;
            }
            hue /= 6.0F;
        } else if (max == green) {
            hue = ((blue - red) / delta + 2.0F) / 6.0F;
        } else {
            hue = ((red - green) / delta + 4.0F) / 6.0F;
        }

        float saturation = max <= 0.00001F ? 0.0F : delta / max;
        return new float[] {hue, saturation, max};
    }

    private static int packRgb(float red, float green, float blue) {
        int r = Math.round(clamp01(red) * 255.0F);
        int g = Math.round(clamp01(green) * 255.0F);
        int b = Math.round(clamp01(blue) * 255.0F);
        return (r << 16) | (g << 8) | b;
    }
}
