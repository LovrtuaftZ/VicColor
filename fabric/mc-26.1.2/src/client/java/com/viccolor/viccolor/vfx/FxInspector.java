// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.msg;
import static com.viccolor.viccolor.vfx.FxWidgets.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Definition-driven controls. Dragging, typing and picking a swatch use the identical validation path. */
final class FxInspector {
    private record Row(FxParam param, int y, EditBox field, Action action) {}
    private final FxStudioScreen ui;
    private final FxDraft draft;
    private final List<Row> rows = new ArrayList<>();
    private int page, pages, left, right, valueX, width, height;
    private Row slider;
    private boolean look, linking, hasArray, array;
    private FxParam reach;
    private String reveal;

    FxInspector(FxStudioScreen ui, FxDraft draft) {
        this.ui = ui;
        this.draft = draft;
    }

    void first() { page = 0; array = false; }
    void reveal(String key) { reveal = key; }
    void next(int delta) {
        page = Math.clamp(page + delta, 0, pages - 1);
        draft.endGesture();
        ui.refresh();
    }

    void build() {
        rows.clear();
        slider = null;
        left = ui.split + 9;
        right = ui.width - 9;
        width = Math.min(106, (right - left) * 56 / 100);
        valueX = right - width;
        int top = FxStudioScreen.TOP + 28;
        look = ui.mode() == FxStudioScreen.Mode.LOOK;
        List<FxParam> params;
        if (look) {
            int columns = ui.footer-top < 165 ? 3 : 2;
            int w = (right-left+3)/columns;
            int i = 0;
            for (FxLook style : FxLook.values()) {
                var button = ui.action(left+i%columns*w, top+i/columns*18, w-3, 16, msg("look." + style.id), () -> {
                    style.apply(draft); ui.mutated(); ui.refresh();
                }).hint(msg("look.hint", msg("look." + style.id)));
                if (w >= 62) button.dot(style.dot);
                button.active = !draft.locked() && draft.error() == null;
                i++;
            }
            top += 6/columns * 18 + 4;
            var keys = List.of("material", "texture", "blend", "glow", "color", "accent", "spread", "aura",
                    "pulse", "size", "width", "veil", "streak", "tail", "fade", "opacity", "taper");
            var fields = draft.template().fields();
            params = keys.stream().filter(fields::containsKey).map(fields::get).toList();
        } else if (draft.template() == FxTemplate.BURST) {
            params = new ArrayList<>();
            reach = FxBurstReach.field(draft.layer().spec().get("radius"));
            for (FxParam p : draft.template().fields().values()) {
                params.add(p);
                if ("speed".equals(p.key())) params.add(reach);
            }
        } else params = List.copyOf(draft.template().fields().values());
        hasArray = !look && draft.template().fields().containsKey("copies");
        if (!hasArray) array = false;
        else {
            if (reveal != null) array = FxFormation.OPTIONS.contains(reveal);
            params = params.stream().filter(p -> FxFormation.OPTIONS.contains(p.key()) == array).toList();
            ui.action(left + 25, ui.footer - 22, 44, 16, msg(array ? "array.back" : "array.jump"), () -> {
                draft.endGesture();
                array = !array;
                page = 0;
                ui.refresh();
            }).hint(msg("array.hint")).selected(() -> array || draft.layer().spec().copies() > 1);
        }
        int available = ui.footer - top - 24;
        int visible = Math.max(1, available / (array ? 21 : 25));
        height = Math.min(30, available / visible);
        pages = (params.size() + visible - 1) / visible;
        if (reveal != null) {
            for (int i = 0; i < params.size(); i++) if (params.get(i).key().equals(reveal)) page = i / visible;
            reveal = null;
        }
        page = Math.clamp(page, 0, pages - 1);
        for (int i = page * visible; i < Math.min(params.size(), (page + 1) * visible); i++) {
            FxParam field = params.get(i);
            String key = field.key();
            int y = top + height * (i - page * visible);
            Component tooltip = msg("param." + key).append("  " + key + "=" + field.initial() + "\n" + field.hint());
            EditBox box = null;
            Action action = null;
            if (field.kind() == FxParam.Kind.ENUM) {
                action = ui.action(valueX, y, width, 16, option(draft.input(key)), () -> cycle(field, 1));
                action.hint(tooltip);
            } else {
                boolean seed = key.equals("seed");
                boolean color = field.kind() == FxParam.Kind.COLOR;
                int w = width - (color || seed ? 18 : 0);
                box = ui.box(valueX, y, w, draft.input(key), msg("param." + key));
                box.setTooltip(Tooltip.create(tooltip));
                box.setResponder(value -> edit(key, value));
                if (FxBurstReach.KEY.equals(key)) box.setTooltip(Tooltip.create(msg("ui.reach_hint")));
                if (seed) {
                    EditBox seedBox = box;
                    action = ui.action(right - 16, y, 16, 16, "↻", () -> {
                        draft.endGesture();
                        seedBox.setValue(Integer.toString(ThreadLocalRandom.current().nextInt(1, 1000000)));
                    }).hint(msg("ui.reroll"));
                }
            }
            rows.add(new Row(field, y, box, action));
        }
        ui.action(left, ui.footer - 22, 21, 16, "<", () -> next(-1)).active = page > 0;
        ui.action(right - 21, ui.footer - 22, 21, 16, ">", () -> next(1)).active = page + 1 < pages;
    }

    private void edit(String key, String value) {
        if (linking) return;
        ui.edit(key, value);
        if (look || draft.template() != FxTemplate.BURST) return;
        if (!"radius".equals(key) && !"speed".equals(key) && !FxBurstReach.KEY.equals(key)) return;
        linking = true;
        try {
            reach = FxBurstReach.field(draft.layer().spec().get("radius"));
            for (Row row : rows) {
                String other = row.param.key();
                if (!key.equals(other) && ("speed".equals(other) || FxBurstReach.KEY.equals(other))) {
                    String current = draft.input(other);
                    if (!current.equals(row.field.getValue())) row.field.setValue(current);
                }
            }
        } finally { linking = false; }
    }

    private FxParam param(Row row) { return FxBurstReach.KEY.equals(row.param.key()) ? reach : row.param; }

    private static String option(String id) { return msg("value." + id).getString(); }

    private void cycle(FxParam p, int delta) {
        List<String> choices = p.choices();
        String key = p.key();
        String value = choices.get(Math.floorMod(choices.indexOf(draft.input(key)) + delta, choices.size()));
        draft.endGesture();
        ui.edit(key, value);
        ui.refresh();
    }

    void draw(GuiGraphicsExtractor g, int mx, int my) {
        var font = ui.typeface();
        g.fill(ui.split, FxStudioScreen.TOP, ui.width, ui.footer, PANEL);
        g.fill(ui.split, FxStudioScreen.TOP, ui.split + 1, ui.footer, EDGE);
        for (Row row : rows) {
            FxParam p = param(row);
            String key = p.key();
            String condition = draft.condition(key);
            boolean active = condition.isEmpty() && !draft.locked();
            boolean invalid = draft.error() != null && draft.error().key().equals(key);
            boolean hover = inside(mx, my, left - 3, row.y, right - left + 6, height);
            if (row.field != null) {
                row.field.active = active;
                row.field.setEditable(active);
                fieldBackground(g, row.field, invalid);
            }
            if (row.action != null) row.action.active = active;
            String label = msg("param." + key).getString();
            g.text(font, fit(font, label, valueX - left - 3), left, row.y + 4, invalid ? ERROR : active ? TEXT : DIM, false);
            if (p.kind() == FxParam.Kind.COLOR) {
                int rgb = FxParam.argb(draft.layer().spec().get(key));
                g.fill(right - 16, row.y, right, row.y + 16, hover ? TEXT : EDGE);
                g.fill(right - 15, row.y + 1, right - 1, row.y + 15, 0xff000000 | rgb);
            } else if (p.numeric() && !key.equals("seed")) {
                int y = row.y + 19;
                FxSpec spec = draft.layer().spec();
                double value = FxBurstReach.KEY.equals(key) ? spec.number("radius") + spec.number("speed")
                        : p.kind() == FxParam.Kind.TIME ? spec.ticks(key) : spec.number(key);
                track(g, left + 1, y, right - left - 2, sliderRatio(p, value), active ? 0xff3ba599 : EDGE,
                        slider == row || (hover && my >= y - 2));
            }
            if (hover && (!active || mx < valueX || p.kind() == FxParam.Kind.COLOR && mx >= right - 16)) {
                Component tip = draft.locked() ? msg("error.locked") : !active ? msg("error.condition", condition)
                        : p.kind() == FxParam.Kind.COLOR && mx >= right - 16 ? msg("ui.palette")
                        : FxBurstReach.KEY.equals(key) ? msg("ui.reach_hint").append("\n" + p.hint()).append("\n").append(msg("ui.reset_value"))
                        : Component.literal(key + "=" + p.initial() + "   " + p.hint()).append("\n").append(msg("ui.reset_value"));
                g.setTooltipForNextFrame(tip, mx, my);
            }
        }
        if (hasArray) center(g, font, (page + 1) + " / " + pages, (left + right + 48) / 2, ui.footer - 18, MUTED);
        else center(g, font, msg(look ? "look.page" : "ui.page", page + 1, pages).getString(),
                (left + right) / 2, ui.footer - 18, MUTED);
    }

    boolean click(double mx, double my, int button) {
        for (Row row : rows) {
            if (!inside(mx, my, left - 2, row.y, right - left + 4, height)) continue;
            String key = row.param.key();
            if (draft.locked() || !draft.condition(key).isEmpty()) return true;
            draft.endGesture();
            if (button == 1 && mx < valueX) {
                ui.edit(key, param(row).initial());
                ui.refresh();
                return true;
            }
            if (button == 1 && row.param.kind() == FxParam.Kind.ENUM) {
                cycle(row.param, -1);
                return true;
            }
            if (button != 0) return false;
            if (row.param.kind() == FxParam.Kind.COLOR && mx >= right - 16) {
                ui.colors.open(key);
                return true;
            }
            if (row.param.numeric() && !key.equals("seed") && my >= row.y + 16) {
                ui.unfocus();
                slider = row;
                return drag(mx);
            }
            // The unbordered EditBox itself only covers the text inside the input well.
            if (row.field != null && mx >= valueX && mx < row.field.getX() + row.field.getWidth() + 4
                    && !row.field.isMouseOver(mx, my)) {
                ui.focusBox(row.field);
                return true;
            }
        }
        return false;
    }

    boolean drag(double mouseX) {
        if (slider == null) return false;
        double fraction = Math.clamp((mouseX - left - 1) / (right - left - 3.0), 0, 1);
        FxParam param = param(slider);
        double v = sliderValue(param, fraction);
        String value = switch (param.kind()) {
            case TIME -> FxParam.time((int) Math.round(v));
            case INT -> Long.toString(Math.round(v));
            default -> FxParam.number(Math.clamp(Math.round(v * 1000) / 1000.0, param.min(), param.max()));
        };
        if (!value.equals(slider.field.getValue())) slider.field.setValue(value);
        return true;
    }

    boolean release() {
        if (slider == null) return false;
        slider = null;
        draft.endGesture();
        return true;
    }

    // Quadratic travel gives sub-block precision without cutting off the upper end of the schema.
    static double sliderRatio(FxParam p, double value) {
        double f = (value - p.min()) / (p.max() - p.min());
        return p.min() >= 0 && p.max() >= 16 ? Math.sqrt(f) : f;
    }

    static double sliderValue(FxParam p, double ratio) {
        return p.min() + (p.max() - p.min()) * (p.min() >= 0 && p.max() >= 16 ? ratio * ratio : ratio);
    }
}
