// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vfx.FxError;
import com.viccolor.viccolor.vfx.FxStudioScreen;
import com.viccolor.viccolor.vfx.FxText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class VicColorPresetExportScreen extends Screen {

    private static final String MENU = "screen.viccolor.particle_menu.";
    private static final int BG_COLOR = 0xF41C2129;
    private static final int BUTTON_COLOR = 0xFF333B46;
    private static final int BUTTON_HOVER_COLOR = 0xFF435776;
    private static final int TEXT_WHITE = 0xFFFFFFFF;
    private static final int TEXT_BLUE = 0xFF8FB7FF;
    private static final int TEXT_GRAY = 0xFF9A9A9A;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Screen parent;
    private final VicColorPreset original;
    private String initialName = "", initialCommand = "";
    private final List<Identifier> minecraftItemIds = new ArrayList<>();

    private EditBox fileNameField;
    private PresetCommandMultiLineEditBox commandField;
    private EditBox iconSearchField;
    private int iconIndex = 0;
    private String blockType = "pulse";
    private boolean conditional = false;
    private boolean alwaysActive = false;
    private String tag = VicColorPreset.TAG_PATTERN;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int viewportTop;
    private int viewportHeight;
    private int contentHeight;
    private double scrollAmount;
    private boolean draggingScrollBar;
    private int scrollDragOffset;

    private FlatActionButton blockTypeButton;
    private FlatActionButton conditionalButton;
    private FlatActionButton modeButton;
    private FlatActionButton tagButton;
    private FlatActionButton visualButton;
    private PresetIconGridWidget iconGridWidget;

    private final Map<AbstractWidget, Integer> scrollableWidgetY = new LinkedHashMap<>();
    private final Map<Identifier, String> iconLocalizedNameMap = new HashMap<>();

    public VicColorPresetExportScreen(Screen parent) {
        this(parent, null);
    }

    /** Open a new editable copy. The user still chooses whether and where to save it. */
    public static VicColorPresetExportScreen forEffect(Screen parent, String name, String command) {
        var screen = new VicColorPresetExportScreen(parent);
        screen.initialName = name;
        screen.initialCommand = command;
        return screen;
    }

    public VicColorPresetExportScreen(Screen parent, VicColorPreset original) {
        super(Component.translatable(MENU + (original == null ? "new_preset" : "edit_copy")));
        this.parent = parent;
        this.original = original;
        if (original != null) {
            blockType = original.getBlockType();
            tag = original.getCategoryTag();
            conditional = original.isConditional();
            alwaysActive = original.isAlwaysActive();
        }
    }

    @Override
    protected void init() {
        super.init();
        // A resize or an overwrite prompt rebuilds the widgets. Keep the in-progress draft.
        String name = fileNameField != null ? fileNameField.getValue() : original == null ? initialName
                : Component.translatable(MENU + "copy_name", original.getName()).getString();
        String command = commandField != null ? commandField.getValue() : original == null ? initialCommand : original.getCommand();
        String query = iconSearchField == null ? "" : iconSearchField.getValue();
        Identifier icon = iconGridWidget != null ? getSelectedIconId() : original == null ? null
                : Identifier.tryParse(original.getIcon());
        panelWidth = Math.min(468, this.width - 24);
        panelHeight = Math.min(346, this.height - 24);
        panelX = (this.width - panelWidth) / 2;
        panelY = (this.height - panelHeight) / 2;
        viewportTop = panelY + 26;
        viewportHeight = panelHeight - 62;
        contentHeight = 346;
        scrollAmount = clampScroll(scrollAmount);
        scrollableWidgetY.clear();

        collectMinecraftItems();
        if (icon != null) {
            if (!minecraftItemIds.contains(icon)) minecraftItemIds.add(icon);
            iconIndex = minecraftItemIds.indexOf(icon);
        }
        int fieldX = panelX + Math.min(94, panelWidth / 4);
        int fieldWidth = panelX + panelWidth - 22 - fieldX;
        int third = (fieldWidth - 8) / 3;

        fileNameField = new EditBox(this.font, fieldX, viewportTop + 8, fieldWidth, 18, Component.translatable(MENU + "file_name"));
        fileNameField.setMaxLength(128);
        fileNameField.setValue(name);
        commandField = new PresetCommandMultiLineEditBox(
                this.minecraft,
                this.font,
                fieldX,
                viewportTop + 32,
                fieldWidth,
                78,
                Component.translatable(MENU + "command_hint"),
                Component.translatable(MENU + "command"));
        commandField.setCharacterLimit(VicParticleNetworkMessages.MAX_PRESET_COMMAND + 1);
        commandField.onRejectedPaste(() -> showError(Component.translatable("viccolor.preset.command_too_large")));
        commandField.setValue(command);
        addScrollableWidget(fileNameField, 8);
        addScrollableWidget(commandField, 32);

        blockTypeButton = new FlatActionButton(fieldX, viewportTop + 116, third, 18, blockLabel(), b -> {
            blockType = nextBlockType(blockType);
            b.setMessage(blockLabel());
        });
        addScrollableWidget(blockTypeButton, 116);

        conditionalButton = new FlatActionButton(fieldX + third + 4, viewportTop + 116, third, 18, conditionalLabel(), b -> {
            conditional = !conditional;
            b.setMessage(conditionalLabel());
        });
        addScrollableWidget(conditionalButton, 116);

        modeButton = new FlatActionButton(fieldX + 2 * (third + 4), viewportTop + 116, third, 18, modeLabel(), b -> {
            alwaysActive = !alwaysActive;
            b.setMessage(modeLabel());
        });
        addScrollableWidget(modeButton, 116);

        tagButton = new FlatActionButton(fieldX, viewportTop + 140, third, 18, tagLabel(), b -> {
            tag = VicColorPreset.cycleTag(tag);
            b.setMessage(tagLabel());
        });
        addScrollableWidget(tagButton, 140);

        iconGridWidget = new PresetIconGridWidget(
                fieldX,
                viewportTop + 188,
                fieldWidth,
                150,
                minecraftItemIds,
                iconIndex);
        iconSearchField = new EditBox(this.font, fieldX, viewportTop + 166, fieldWidth, 18, Component.translatable(MENU + "icon_search"));
        iconSearchField.setValue(query);
        iconSearchField.setResponder(value -> refreshIconFilter());
        addScrollableWidget(iconSearchField, 166);
        addScrollableWidget(iconGridWidget, 188);

        int footer = panelY + panelHeight - 28;
        visualButton = new FlatActionButton(panelX + panelWidth - 166, panelY + 5, 76, 17,
                FxText.msg("ui.visual"), b -> openVisualCopy());
        visualButton.setTooltip(Tooltip.create(FxText.msg("ui.visual_hint")));
        addRenderableWidget(visualButton);
        int actionWidth = Math.min(106, (panelWidth - 36) / 3);
        FlatActionButton save = new FlatActionButton(panelX + 12, footer, actionWidth, 20,
                Component.translatable(MENU + "save_local"), b -> exportPreset(true));
        save.setTooltip(Tooltip.create(Component.translatable(MENU + "save_hint")));
        addRenderableWidget(save);
        addRenderableWidget(new FlatActionButton(panelX + 18 + actionWidth, footer, actionWidth, 20,
                Component.translatable(MENU + "export_to"), b -> exportPreset(false)));
        addRenderableWidget(new FlatActionButton(panelX + panelWidth - 12 - actionWidth, footer, actionWidth, 20,
                Component.translatable("gui.back"), b -> onClose()));

        refreshIconFilter();
        applyScrollLayout();
    }

    private void openVisualCopy() {
        try {
            minecraft.setScreen(FxStudioScreen.forPreset(this, commandField.getValue(), next -> {
                if (next.length() > VicParticleNetworkMessages.MAX_PRESET_COMMAND)
                    throw new FxError("preset","length",Integer.toString(VicParticleNetworkMessages.MAX_PRESET_COMMAND));
                commandField.setValue(next);
            }));
        } catch (FxError invalid) { showError(FxText.error(invalid)); }
    }

    private void addScrollableWidget(AbstractWidget widget, int contentY) {
        this.addWidget(widget);
        scrollableWidgetY.put(widget, contentY);
    }

    private void applyScrollLayout() {
        int viewportBottom = viewportTop + viewportHeight;
        int offset = (int) Math.round(scrollAmount);
        for (Map.Entry<AbstractWidget, Integer> entry : scrollableWidgetY.entrySet()) {
            AbstractWidget widget = entry.getKey();
            int y = viewportTop + entry.getValue() - offset;
            widget.setY(y);
            boolean visible = y + widget.getHeight() >= viewportTop && y <= viewportBottom;
            widget.visible = visible;
            widget.active = visible;
        }
    }

    private double maxScroll() {
        return Math.max(0, contentHeight - viewportHeight);
    }

    private double clampScroll(double value) {
        return Math.max(0, Math.min(maxScroll(), value));
    }

    private void setScrollAmount(double value) {
        scrollAmount = clampScroll(value);
        applyScrollLayout();
    }

    private int scrollbarX() {
        return panelX + panelWidth - 12;
    }

    private int scrollbarWidth() {
        return 6;
    }

    private int scrollbarThumbHeight() {
        if (maxScroll() <= 0) {
            return viewportHeight;
        }
        int height = (int) Math.round((viewportHeight * viewportHeight) / (double) contentHeight);
        return Math.max(24, Math.min(viewportHeight, height));
    }

    private int scrollbarThumbY() {
        if (maxScroll() <= 0) {
            return viewportTop;
        }
        int travel = viewportHeight - scrollbarThumbHeight();
        return viewportTop + (int) Math.round((scrollAmount / maxScroll()) * travel);
    }

    private boolean isOverScrollbar(double mouseX, double mouseY) {
        int x = scrollbarX();
        return mouseX >= x && mouseX <= x + scrollbarWidth()
                && mouseY >= viewportTop && mouseY <= viewportTop + viewportHeight;
    }

    private boolean isOverThumb(double mouseX, double mouseY) {
        int x = scrollbarX();
        int thumbY = scrollbarThumbY();
        int thumbH = scrollbarThumbHeight();
        return mouseX >= x && mouseX <= x + scrollbarWidth()
                && mouseY >= thumbY && mouseY <= thumbY + thumbH;
    }

    @SuppressWarnings("deprecation")
    private void collectMinecraftItems() {
        minecraftItemIds.clear();
        iconLocalizedNameMap.clear();
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            if (!"minecraft".equals(id.getNamespace())) {
                continue;
            }
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) {
                continue;
            }
            minecraftItemIds.add(id);
            iconLocalizedNameMap.put(id, item.getName(ItemStack.EMPTY).getString().toLowerCase(Locale.ROOT));
        }
        minecraftItemIds.sort(Comparator.comparing(Identifier::toString));
        Identifier preferredId = Identifier.tryParse("minecraft:glass_pane");
        int preferred = preferredId == null ? -1 : minecraftItemIds.indexOf(preferredId);
        iconIndex = preferred >= 0 ? preferred : 0;
    }

    private void refreshIconFilter() {
        if (iconGridWidget == null) {
            return;
        }
        Identifier previous = iconGridWidget.getSelectedIconId();
        String query = iconSearchField == null ? "" : iconSearchField.getValue().trim().toLowerCase(Locale.ROOT);
        List<Identifier> filtered = new ArrayList<>();
        for (Identifier id : minecraftItemIds) {
            if (query.isEmpty()) {
                filtered.add(id);
                continue;
            }
            String idText = id.toString().toLowerCase(Locale.ROOT);
            String localized = iconLocalizedNameMap.getOrDefault(id, "");
            if (idText.contains(query) || localized.contains(query)) {
                filtered.add(id);
            }
        }
        if (filtered.isEmpty()) {
            filtered.addAll(minecraftItemIds);
        }
        iconGridWidget.setIconIds(filtered, previous);
    }

    private Component blockLabel() {
        return Component.translatable(MENU + "block_" + blockType);
    }

    private Component conditionalLabel() {
        return Component.translatable(MENU + (conditional ? "conditional" : "unconditional"));
    }

    private Component modeLabel() {
        return Component.translatable(MENU + (alwaysActive ? "always_active" : "redstone"));
    }

    private Component tagLabel() {
        return Component.translatable(MENU + tag);
    }

    private void exportPreset(boolean local) {
        String fileName = sanitizeFileName(fileNameField.getValue());
        String command = commandField.getValue() == null ? "" : commandField.getValue().trim();
        if (!VicColorPreset.fitsCommandBlock(commandField.getValue())) {
            showError(Component.translatable("viccolor.preset.command_too_large"));
            return;
        }
        if (fileName.isBlank()) {
            showError(Component.translatable(MENU + "missing_name"));
            return;
        }
        if (command.isBlank()) {
            showError(Component.translatable(MENU + "missing_command"));
            return;
        }

        Identifier iconId = getSelectedIconId();
        ExportPresetData data = new ExportPresetData();
        data.name = fileName;
        data.command = command;
        data.blockType = blockType;
        data.icon = iconId.toString();
        data.tag = tag;
        data.conditional = conditional;
        data.alwaysActive = alwaysActive;

        try {
            Path selectedDirectory = ParticlePresetManager.getCustomPresetDir();
            if (!local) {
                Path last = PresetExportHistory.loadLastDirectory();
                selectedDirectory = chooseDirectory(last == null ? selectedDirectory : last);
                if (selectedDirectory == null) return;
            }
            Path output = selectedDirectory.resolve(fileName + ".pvic");
            if (Files.exists(output)) {
                minecraft.setScreen(new ConfirmScreen(confirmed -> {
                    minecraft.setScreen(this);
                    if (confirmed) writePreset(output, data, local, true);
                }, Component.translatable(MENU + "confirm_overwrite"),
                        Component.translatable(MENU + "confirm_path", output.toString())));
            } else {
                writePreset(output, data, local, false);
            }
        } catch (InvalidPathException exception) {
            showError(Component.translatable(MENU + "save_error", exception.getMessage()));
        }
    }

    private void writePreset(Path output, ExportPresetData data, boolean local, boolean overwrite) {
        try {
            Files.createDirectories(output.getParent());
            Path temporary = Files.createTempFile(output.getParent(), ".viccolor-", ".tmp");
            try {
                Files.writeString(temporary, GSON.toJson(data), StandardCharsets.UTF_8);
                if (overwrite) {
                    Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.move(temporary, output);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            if (!local) PresetExportHistory.saveLastDirectory(output.getParent());
            if (minecraft.player != null) {
                minecraft.player.sendSystemMessage(Component.translatable(MENU + "saved", output.toString())
                        .withStyle(ChatFormatting.GREEN));
            }
            if (local) onClose();
        } catch (IOException exception) {
            showError(Component.translatable(MENU + "save_error", exception.getMessage()));
        }
    }

    private Path chooseDirectory(Path initialDir) {
        String defaultPath;
        if (initialDir != null && Files.isDirectory(initialDir)) {
            defaultPath = initialDir.toAbsolutePath().toString();
        } else {
            defaultPath = ParticlePresetManager.getCustomPresetDir().toAbsolutePath().toString();
        }
        String selected = TinyFileDialogs.tinyfd_selectFolderDialog(Component.translatable(MENU + "export_to").getString(), defaultPath);
        if (selected == null || selected.isBlank()) {
            return null;
        }
        return Path.of(selected);
    }

    private Identifier getSelectedIconId() {
        if (iconGridWidget != null) {
            return iconGridWidget.getSelectedIconId();
        }
        if (minecraftItemIds.isEmpty()) {
            Identifier fallback = Identifier.tryParse("minecraft:glass_pane");
            return fallback == null ? Identifier.tryParse("minecraft:stone") : fallback;
        }
        return minecraftItemIds.get(iconIndex);
    }

    private void showError(Component message) {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.sendSystemMessage(message.copy().withStyle(ChatFormatting.RED));
        }
    }

    private static String nextBlockType(String current) {
        return switch (current) {
            case "pulse" -> "repeat";
            case "repeat" -> "chain";
            default -> "pulse";
        };
    }

    private static String sanitizeFileName(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim();
        // Keep Chinese and other Unicode letters, only strip characters invalid for Windows file names.
        return trimmed.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0 && isOverThumb(mouseX, mouseY)) {
            draggingScrollBar = true;
            scrollDragOffset = (int) mouseY - scrollbarThumbY();
            return true;
        }
        if (button == 0 && isOverScrollbar(mouseX, mouseY) && maxScroll() > 0) {
            int target = (int) mouseY - scrollbarThumbHeight() / 2;
            int travel = viewportHeight - scrollbarThumbHeight();
            double ratio = travel <= 0 ? 0 : (target - viewportTop) / (double) travel;
            setScrollAmount(maxScroll() * ratio);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (draggingScrollBar && button == 0) {
            int travel = viewportHeight - scrollbarThumbHeight();
            if (travel <= 0) {
                setScrollAmount(0);
            } else {
                int top = (int) mouseY - scrollDragOffset;
                double ratio = (top - viewportTop) / (double) travel;
                setScrollAmount(maxScroll() * ratio);
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            draggingScrollBar = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        boolean handled = super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (handled) {
            return true;
        }
        if (mouseX >= panelX && mouseX <= panelX + panelWidth && mouseY >= viewportTop && mouseY <= viewportTop + viewportHeight) {
            setScrollAmount(scrollAmount - scrollY * 16.0D);
            return true;
        }
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, BG_COLOR);
        visualButton.visible = FxStudioScreen.acceptsPreset(commandField.getValue());
        graphics.text(font, getTitle(), panelX + 12, panelY + 10, TEXT_BLUE);
        String length = commandField.getValue().length() + " / " + VicParticleNetworkMessages.MAX_PRESET_COMMAND;
        graphics.text(font, length, panelX + panelWidth - 14 - font.width(length), panelY + 10, TEXT_GRAY);

        int barX = scrollbarX();
        graphics.enableScissor(panelX + 8, viewportTop, panelX + panelWidth - 14, viewportTop + viewportHeight);
        int y = viewportTop - (int) Math.round(scrollAmount);
        int x = panelX + 12;
        graphics.text(font, Component.translatable(MENU + "file_name"), x, y + 13, TEXT_WHITE);
        graphics.text(font, Component.translatable(MENU + "command"), x, y + 37, TEXT_WHITE);
        graphics.text(font, Component.translatable(MENU + "settings"), x, y + 121, TEXT_WHITE);
        graphics.text(font, Component.translatable(MENU + "category"), x, y + 145, TEXT_WHITE);
        graphics.text(font, Component.translatable(MENU + "icon_search"), x, y + 170, TEXT_WHITE);
        graphics.text(font, Component.translatable(MENU + "icon"), x, y + 192, TEXT_WHITE);
        for (AbstractWidget widget : scrollableWidgetY.keySet()) {
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        graphics.disableScissor();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.fill(barX, viewportTop, barX + scrollbarWidth(), viewportTop + viewportHeight, 0x332A2A2A);
        int thumbY = scrollbarThumbY();
        int thumbH = scrollbarThumbHeight();
        int thumbColor = draggingScrollBar || isOverThumb(mouseX, mouseY) ? 0xFF7B8FB5 : 0xFF5C667A;
        graphics.fill(barX, thumbY, barX + scrollbarWidth(), thumbY + thumbH, thumbColor);
    }

    @Override
    public void tick() {
        super.tick();
        if (commandField != null) {
            commandField.tick();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    private final class FlatActionButton extends Button {
        private FlatActionButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int bg = isHoveredOrFocused() ? BUTTON_HOVER_COLOR : BUTTON_COLOR;
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            String label = font.plainSubstrByWidth(getMessage().getString(), width - 4);
            graphics.text(font, label, getX() + (width - font.width(label)) / 2,
                    getY() + (height - font.lineHeight) / 2, isHoveredOrFocused() ? TEXT_BLUE : TEXT_WHITE);
        }
    }

    @SuppressWarnings("unused")
    private static final class ExportPresetData {
        String name;
        String command;
        String blockType;
        String icon;
        String tag;
        boolean conditional;
        boolean alwaysActive;
    }
}
