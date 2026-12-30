// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public class ChromaBlockEditScreen extends Screen {

    private static final int PRESET_BUTTON_WIDTH = 200;
    private static final int PRESET_BUTTON_HEIGHT = 20;
    private static final int PREVIEW_SIZE = 28;
    private static final int ACTIVE_PRESET_BG = 0x66404C6B;

    private final InteractionHand editedHand;
    private ChromaColorSelection selection;
    private ChromaColorPickerWidget colorPicker;
    private Button[] presetButtons;

    public ChromaBlockEditScreen(InteractionHand hand) {
        super(Component.translatable("screen.viccolor.chroma_block.title"));
        this.editedHand = hand;
    }

    @Override
    protected void init() {
        ItemStack stack = minecraft.player.getItemInHand(editedHand);
        this.selection = ChromaBlockItemData.getColorSelection(stack);

        int centerX = this.width / 2;
        int topY = this.height / 5;

        this.addRenderableWidget(
                Button.builder(Component.translatable("screen.viccolor.chroma_block.hint"), button -> {})
                        .bounds(centerX - 170, topY, 340, 20)
                        .build())
                .active = false;

        int pickerX = centerX - 170;
        int pickerY = topY + 32;
        colorPicker = new ChromaColorPickerWidget(pickerX, pickerY, this::applyCustomColor);
        colorPicker.setColor(selection.getRgb());
        this.addRenderableWidget(colorPicker);

        int presetX = pickerX + colorPicker.getWidth() + 24;
        int presetY = pickerY;
        presetButtons = new Button[ChromaVariant.PRESETS.length];
        for (int i = 0; i < ChromaVariant.PRESETS.length; i++) {
            ChromaVariant variant = ChromaVariant.PRESETS[i];
            presetButtons[i] =
                    this.addRenderableWidget(
                            Button.builder(
                                            Component.translatable(variant.getTranslationKey()),
                                            button -> applyPreset(variant))
                                    .bounds(
                                            presetX,
                                            presetY + i * 24,
                                            PRESET_BUTTON_WIDTH,
                                            PRESET_BUTTON_HEIGHT)
                                    .build());
        }

        int doneY = pickerY + colorPicker.getHeight() + 20;
        this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, button -> saveAndClose())
                        .bounds(centerX - 100, doneY, 200, 20)
                        .build());
    }

    private void applyPreset(ChromaVariant variant) {
        selection = ChromaColorSelection.preset(variant);
        colorPicker.setColor(selection.getRgb());
    }

    private void applyCustomColor(int rgb) {
        selection = ChromaColorSelection.custom(rgb);
    }

    private void saveAndClose() {
        ItemStack stack = minecraft.player.getItemInHand(editedHand);
        ChromaBlockItemData.setColorSelection(stack, selection);
        ChromaBlockInventorySync.applyEditedStack(minecraft, editedHand, stack);
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.centeredText(font, title, width / 2, height / 5 - 24, 0xFFFFFF);

        if (presetButtons != null && presetButtons.length > 0) {
            int presetX = presetButtons[0].getX();
            int previewX = presetX + PRESET_BUTTON_WIDTH - PREVIEW_SIZE;
            int previewY = colorPicker.getY() - PREVIEW_SIZE - 12;
            int rgb = selection.getRgb();
            graphics.fill(
                    previewX - 1,
                    previewY - 1,
                    previewX + PREVIEW_SIZE + 1,
                    previewY + PREVIEW_SIZE + 1,
                    0xFF000000);
            graphics.fill(
                    previewX, previewY, previewX + PREVIEW_SIZE, previewY + PREVIEW_SIZE, 0xFF000000 | rgb);
            Component rgbLabel =
                    Component.translatable(
                            "screen.viccolor.chroma_block.rgb_value",
                            selection.getRed(),
                            selection.getGreen(),
                            selection.getBlue());
            graphics.text(font, rgbLabel, presetX, previewY - 10, 0xFFFFFF);

            for (int i = 0; i < presetButtons.length; i++) {
                Button button = presetButtons[i];
                if (!button.isHoveredOrFocused()
                        && !selection.isCustom()
                        && selection.getPreset() == ChromaVariant.PRESETS[i]) {
                    graphics.fill(
                            button.getX(),
                            button.getY(),
                            button.getX() + button.getWidth(),
                            button.getY() + button.getHeight(),
                            ACTIVE_PRESET_BG);
                }
            }
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }
}
