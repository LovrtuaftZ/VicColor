// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import com.viccolor.viccolor.vicparticle.VicParticleClientNetworking;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleNetworking;
import com.viccolor.viccolor.vfx.FxStudioScreen;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class VicColorParticleMenuScreen extends Screen {

    private static final int BG_COLOR = 0xF41C2129;
    private static final int BUTTON_COLOR = 0x00000000;
    private static final int BUTTON_HOVER_COLOR = 0x663F3F3F;
    private static final int TEXT_WHITE = 0xFFFFFFFF;
    private static final int TEXT_BLUE = 0xFF8FB7FF;
    private static final int TEXT_GRAY = 0xFF9A9A9A;
    private static final int TEXT_PATTERN = 0xFF9BFFA3;
    private static final int TEXT_ANIMATION = 0xFFFFA6E7;
    private static final int TEXT_TEXT = 0xFFFFD27A;
    private static final int TEXT_BUILTIN = 0xFFBFC9FF;
    private static final int TEXT_CUSTOM = 0xFF7FD58A;
    private static final int THUMB_SIZE = 16;
    private static final int ACTION_WIDTH = 38;
    private static final String MENU = "screen.viccolor.particle_menu.";
    private static final int THUMB_LEFT_PADDING = 5;

    private final List<VicColorPreset> presets = new ArrayList<>();
    private final List<VicColorPreset> filteredPresets = new ArrayList<>();
    private final List<Button> presetButtons = new ArrayList<>();
    private final Map<VicColorPreset, Identifier> presetThumbnails = new HashMap<>();
    private final PresetThumbnailResolver thumbnailResolver = new PresetThumbnailResolver();
    private int scrollOffset;
    private SourceFilter sourceFilter = SourceFilter.ALL;
    private TagFilter tagFilter = TagFilter.ALL;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int listTop;
    private int listHeight;
    private int visibleRows;
    private static final int ROW_HEIGHT = 22;

    public VicColorParticleMenuScreen() {
        super(Component.translatable("screen.viccolor.particle_menu.title"));
    }

    public void refreshPresets() {
        rebuildWidgets();
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        presetButtons.clear();
        this.panelWidth = Math.min(420, this.width - 40);
        this.panelHeight = Math.min(320, this.height - 40);
        this.panelX = (this.width - panelWidth) / 2;
        this.panelY = (this.height - panelHeight) / 2;

        this.listTop = panelY + 78;
        this.listHeight = panelHeight - 92;
        this.visibleRows = Math.max(1, listHeight / ROW_HEIGHT);

        if (!VicParticleClientNetworking.hasServerPresets()) {
            ParticlePresetManager.getInstance().reloadAllPresets();
        }
        this.presets.clear();
        this.presets.addAll(ParticlePresetManager.getInstance().getAllPresets());
        reloadThumbnails();
        rebuildFilteredPresets();
        this.scrollOffset = Math.min(this.scrollOffset, maxScrollOffset());

        int actionWidth = (panelWidth - 36) / 3;
        this.addRenderableWidget(new FlatActionButton(
                panelX + 14,
                panelY + 24,
                actionWidth,
                18,
                Component.translatable("screen.viccolor.particle_menu.open_folder"),
                button -> openCustomPresetFolder()));
        this.addRenderableWidget(new FlatActionButton(
                panelX + 18 + actionWidth,
                panelY + 24,
                actionWidth,
                18,
                Component.translatable(MENU + "export"),
                button -> openExportScreen()));
        this.addRenderableWidget(new FlatActionButton(
                panelX + 22 + actionWidth * 2,
                panelY + 24,
                actionWidth,
                18,
                Component.translatable("vfx.viccolor.ui.title").withColor(0x65EBD3),
                button -> minecraft.setScreen(new FxStudioScreen(this))));
        this.addRenderableWidget(new SourceFilterButton(panelX + 14, panelY + 46, 40, SourceFilter.ALL));
        this.addRenderableWidget(new SourceFilterButton(panelX + 56, panelY + 46, 48, SourceFilter.BUILTIN));
        this.addRenderableWidget(new SourceFilterButton(panelX + 106, panelY + 46, 48, SourceFilter.CUSTOM));
        this.addRenderableWidget(new TagFilterFunnelButton(panelX + panelWidth - 32, panelY + 46, 18, 18));
        rebuildPresetButtons();
    }

    private void reloadThumbnails() {
        thumbnailResolver.releaseTextures(this.minecraft);
        presetThumbnails.clear();
        if (this.minecraft == null) {
            return;
        }
        for (VicColorPreset preset : presets) {
            presetThumbnails.put(preset, thumbnailResolver.loadThumbnail(this.minecraft, preset));
        }
    }

    private void rebuildPresetButtons() {
        for (Button button : presetButtons) {
            this.removeWidget(button);
        }
        presetButtons.clear();

        int rows = Math.min(visibleRows, Math.max(0, filteredPresets.size() - scrollOffset));
        for (int i = 0; i < rows; i++) {
            VicColorPreset preset = filteredPresets.get(scrollOffset + i);
            FlatPresetButton button = new FlatPresetButton(
                    panelX + 14,
                    listTop + i * ROW_HEIGHT,
                    panelWidth - 36 - 2 * ACTION_WIDTH,
                    ROW_HEIGHT - 2,
                    preset,
                    b -> givePresetToPlayer(preset));
            presetButtons.add(button);
            this.addRenderableWidget(button);
            int playX = panelX + panelWidth - 14 - ACTION_WIDTH;
            var edit = new FlatActionButton(playX - ACTION_WIDTH - 4, listTop + i * ROW_HEIGHT,
                    ACTION_WIDTH, ROW_HEIGHT - 2, Component.translatable(MENU + "edit"),
                    b -> minecraft.setScreen(new VicColorPresetExportScreen(this, preset)));
            edit.setTooltip(Tooltip.create(Component.translatable(MENU + "edit_hint", preset.getName())));
            presetButtons.add(edit);
            this.addRenderableWidget(edit);
            var play = new FlatActionButton(playX, listTop + i * ROW_HEIGHT,
                    ACTION_WIDTH, ROW_HEIGHT - 2, Component.translatable(MENU + "play"), b -> playPreset(preset));
            play.setTooltip(Tooltip.create(Component.translatable(MENU + "play_hint", preset.getName())));
            presetButtons.add(play);
            this.addRenderableWidget(play);
        }
    }

    private void rebuildFilteredPresets() {
        filteredPresets.clear();
        for (VicColorPreset preset : presets) {
            if (!sourceFilter.matches(preset)) {
                continue;
            }
            if (!tagFilter.matches(preset)) {
                continue;
            }
            filteredPresets.add(preset);
        }
        filteredPresets.sort(
                Comparator.comparing((VicColorPreset p) -> !p.isBuiltin())
                        .thenComparing(VicColorPreset::getName, String.CASE_INSENSITIVE_ORDER));
        scrollOffset = Math.min(scrollOffset, maxScrollOffset());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (filteredPresets.size() <= visibleRows) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (scrollY > 0) {
            scrollOffset = Math.max(0, scrollOffset - 1);
        } else if (scrollY < 0) {
            scrollOffset = Math.min(maxScrollOffset(), scrollOffset + 1);
        }
        rebuildPresetButtons();
        return true;
    }

    private int maxScrollOffset() {
        return Math.max(0, filteredPresets.size() - visibleRows);
    }

    private void openCustomPresetFolder() {
        Path customDir = ParticlePresetManager.getCustomPresetDir();
        try {
            java.nio.file.Files.createDirectories(customDir);
            Util.getPlatform().openFile(customDir.toFile());
        } catch (Exception exception) {
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.sendSystemMessage(
                        Component.literal("Failed to open preset folder: " + customDir).withStyle(ChatFormatting.RED));
            }
        }
    }

    private void playPreset(VicColorPreset preset) {
        if (minecraft == null || minecraft.player == null || minecraft.getConnection() == null) return;
        // The server resolves the stored definition. Never paste its contents into the chat command.
        String command = "execute positioned ^ ^ ^5 run particlevic preset play " + preset.getName();
        if (command.length() > 256 || command.contains("\n") || command.contains("\r")) {
            minecraft.player.sendSystemMessage(Component.translatable(MENU + "invalid_name"));
            return;
        }
        minecraft.getConnection().sendCommand(command);
        this.onClose();
    }

    private void givePresetToPlayer(VicColorPreset preset) {
        if (minecraft == null || minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        if (!minecraft.player.canUseGameMasterBlocks()) {
            minecraft.player.sendSystemMessage(Component.translatable(MENU + "item_permission"));
            return;
        }
        FriendlyByteBuf payload = new FriendlyByteBuf(Unpooled.buffer());
        var packet = new VicParticleNetworkMessages.VicParticleGivePresetItemPacket(preset.getName());
        VicParticleNetworkMessages.VicParticleGivePresetItemPacket.encode(packet, payload);
        VicParticleClientNetworking.sendToServer(VicParticleNetworking.GIVE_PRESET_ITEM, payload);
        this.onClose();
    }

    private void openExportScreen() {
        if (minecraft != null) {
            minecraft.setScreen(new VicColorPresetExportScreen(this));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, BG_COLOR);
        graphics.text(this.font, this.getTitle(), panelX + 14, panelY + 10, TEXT_BLUE);
        graphics.text(
                this.font,
                this.font.plainSubstrByWidth(Component.translatable(MENU + "hint").getString(), panelWidth - 28),
                panelX + 14,
                panelY + panelHeight - 12,
                TEXT_GRAY);
        graphics.text(
                this.font,
                Component.translatable(MENU + "filter", Component.translatable(MENU + tagFilter.label)),
                panelX + 160,
                panelY + 50,
                TEXT_GRAY);

        if (filteredPresets.isEmpty()) {
            graphics.text(
                    this.font,
                    Component.translatable("screen.viccolor.particle_menu.empty"),
                    panelX + 14,
                    listTop + 6,
                    TEXT_GRAY);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        thumbnailResolver.releaseTextures(this.minecraft);
        presetThumbnails.clear();
        super.removed();
    }

    private final class FlatActionButton extends Button {
        private FlatActionButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int bg = isHoveredOrFocused() ? 0xFF435776 : 0xFF333B46;
            graphics.fill(getX(), getY(), getRight(), getBottom(), bg);
            int x = getX() + (width - font.width(getMessage())) / 2;
            graphics.text(font, getMessage(), x, getY() + (height - 9) / 2, isHoveredOrFocused() ? TEXT_WHITE : TEXT_BLUE);
        }
    }

    private final class FlatPresetButton extends Button {
        private final VicColorPreset preset;
        private final ItemStack icon;

        private FlatPresetButton(int x, int y, int width, int height, VicColorPreset preset, OnPress onPress) {
            super(x, y, width, height, Component.literal(preset.getName()), onPress, DEFAULT_NARRATION);
            this.preset = preset;
            Identifier item = Identifier.tryParse(preset.getIcon());
            icon = item == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(item));
            boolean canGive = minecraft.player != null && minecraft.player.canUseGameMasterBlocks();
            setTooltip(Tooltip.create(canGive ? Component.translatable(MENU + "item_hint", preset.getName())
                    : Component.translatable(MENU + "item_permission")));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, isHoveredOrFocused() ? BUTTON_HOVER_COLOR : BUTTON_COLOR);
            int color = resolveNameColor(preset);
            int thumbX = this.getX() + THUMB_LEFT_PADDING;
            int thumbY = this.getY() + (this.height - THUMB_SIZE) / 2;
            Identifier thumbnail = presetThumbnails.get(preset);
            if (thumbnail != null) {
                graphics.blit(thumbnail, thumbX, thumbY, thumbX + THUMB_SIZE, thumbY + THUMB_SIZE,
                        0f, 1f, 0f, 1f);
            } else if (!icon.isEmpty()) {
                graphics.fakeItem(icon, thumbX, thumbY);
            } else {
                drawPlaceholder(graphics, thumbX, thumbY, THUMB_SIZE);
            }
            int textX = thumbX + THUMB_SIZE + 6;
            Component sourceLabel = Component.translatable(MENU + (preset.isBuiltin() ? "builtin" : "custom"));
            int sourceColor = preset.isBuiltin() ? TEXT_BUILTIN : TEXT_CUSTOM;
            int labelWidth = font.width(sourceLabel);
            int labelX = this.getX() + this.width - labelWidth - 6;
            String name = font.plainSubstrByWidth(preset.getName(), Math.max(0, labelX - textX - 6));
            graphics.text(font, name, textX, this.getY() + 6, isHoveredOrFocused() ? TEXT_BLUE : color);
            graphics.text(font, sourceLabel, labelX, this.getY() + 6, sourceColor);
        }

        private int resolveNameColor(VicColorPreset preset) {
            if (preset.isAnimationTag()) {
                return TEXT_ANIMATION;
            }
            if (preset.isTextTag()) {
                return TEXT_TEXT;
            }
            if (preset.isPatternTag()) {
                return TEXT_PATTERN;
            }
            return TEXT_WHITE;
        }

        private void drawPlaceholder(GuiGraphicsExtractor graphics, int x, int y, int size) {
            int borderColor = 0xFF5A5A5A;
            int innerColor = 0x33242424;
            int accent = 0x55888888;
            graphics.fill(x, y, x + size, y + size, borderColor);
            graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, innerColor);
            graphics.fill(x + 3, y + 3, x + size - 3, y + size - 3, accent);
        }
    }

    private final class SourceFilterButton extends Button {
        private final SourceFilter filter;

        private SourceFilterButton(int x, int y, int width, SourceFilter filter) {
            super(x, y, width, 18, Component.translatable(MENU + filter.label), b -> {}, DEFAULT_NARRATION);
            this.filter = filter;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            sourceFilter = filter;
            scrollOffset = 0;
            rebuildFilteredPresets();
            rebuildPresetButtons();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean active = sourceFilter == filter;
            int bg = active ? 0x66404C6B : (isHoveredOrFocused() ? BUTTON_HOVER_COLOR : BUTTON_COLOR);
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            int color = active ? TEXT_BLUE : TEXT_WHITE;
            graphics.text(font, this.getMessage(), this.getX() + 6, this.getY() + 5, color);
        }
    }

    private final class TagFilterFunnelButton extends Button {
        private TagFilterFunnelButton(int x, int y, int width, int height) {
            super(x, y, width, height, Component.literal(""), b -> {}, DEFAULT_NARRATION);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            tagFilter = tagFilter.next();
            scrollOffset = 0;
            rebuildFilteredPresets();
            rebuildPresetButtons();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int bg = isHoveredOrFocused() ? BUTTON_HOVER_COLOR : BUTTON_COLOR;
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            int color = tagFilter == TagFilter.ALL ? TEXT_GRAY : TEXT_BLUE;
            drawFunnelIcon(graphics, this.getX() + 4, this.getY() + 3, color);
        }

        private void drawFunnelIcon(GuiGraphicsExtractor graphics, int x, int y, int color) {
            graphics.fill(x, y, x + 10, y + 2, color);
            graphics.fill(x + 1, y + 2, x + 9, y + 4, color);
            graphics.fill(x + 3, y + 4, x + 7, y + 7, color);
            graphics.fill(x + 4, y + 7, x + 6, y + 11, color);
        }
    }

    private enum SourceFilter {
        ALL("all"),
        BUILTIN("builtin"),
        CUSTOM("custom");

        private final String label;

        SourceFilter(String label) {
            this.label = label;
        }

        private boolean matches(VicColorPreset preset) {
            return switch (this) {
                case ALL -> true;
                case BUILTIN -> preset.isBuiltin();
                case CUSTOM -> !preset.isBuiltin();
            };
        }
    }

    private enum TagFilter {
        ALL("all"),
        PATTERN("pattern"),
        ANIMATION("animation"),
        TEXT("text");

        private final String label;

        TagFilter(String label) {
            this.label = label;
        }

        private TagFilter next() {
            return switch (this) {
                case ALL -> PATTERN;
                case PATTERN -> ANIMATION;
                case ANIMATION -> TEXT;
                case TEXT -> ALL;
            };
        }

        private boolean matches(VicColorPreset preset) {
            return switch (this) {
                case ALL -> true;
                case PATTERN -> preset.isPatternTag();
                case ANIMATION -> preset.isAnimationTag();
                case TEXT -> preset.isTextTag();
            };
        }
    }
}
