// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Dispatch on either loader, then wait until chat has closed before opening a screen. */
final class FxPreviewCommands {
    private static Screen pending;
    private FxPreviewCommands() {}

    static final class Feedback {
        void sendFeedback(Component text) { Minecraft.getInstance().gui.getChat().addMessage(text); }
        void sendError(Component text) { sendFeedback(text); }
    }

    static void cancel() { pending = null; }

    static void tick(Minecraft client) {
        Screen screen = pending;
        pending = null;
        if (screen != null && client.level != null && client.player != null) client.setScreen(screen);
    }

    static int open(String input) {
        if (input.isBlank()) { pending = new FxStudioScreen(null); return 1; }
        if (input.strip().equals("menu")) {
            pending = new com.viccolor.viccolor.preset.VicColorParticleMenuScreen();
            return 1;
        }
        Feedback source = new Feedback();
        String[] pieces = input.strip().split("\\s+", 2);
        String name = pieces[0];
        try {
            if (name.equals("show")) {
                String key = pieces.length == 1 ? FxShow.ORACLE.id() : pieces[1].strip();
                for (var show : FxShow.values()) {
                    if (!show.id().equals(key)) continue;
                    pending = new FxShowScreen(null, show);
                    return 1;
                }
                throw new FxError("show", "choices",
                        String.join(", ", java.util.Arrays.stream(FxShow.values()).map(FxShow::id).toList()));
            }
            if (name.equals("lighting")) {
                if (pieces.length > 1) {
                    FxRenderer.stageLighting = switch (pieces[1].strip()) {
                        case "stage" -> true;
                        case "world" -> false;
                        default -> throw new FxError("lighting", "choices", "world, stage");
                    };
                }
                source.sendFeedback(FxText.msg("lighting.now",
                        FxText.msg(FxRenderer.stageLighting ? "lighting.stage" : "lighting.world")));
                return 1;
            }
            if (name.equals("budget")) {
                if (pieces.length > 1) FxFieldBudget.limit = FxFieldBudget.parse(pieces[1].strip());
                source.sendFeedback(FxText.msg("budget.now", FxFieldBudget.limit == FxFieldBudget.FULL
                        ? FxText.msg("budget.full") : Integer.toString(FxFieldBudget.limit)));
                return 1;
            }
            if (name.equals("profile")) {
                String option = pieces.length == 1 ? "30" : pieces[1];
                if (option.equals("stop")) return FxFrameLog.stop(source);
                int seconds = Integer.parseInt(FxParam.integer("profile",30,3,120,"s").normalize(option));
                return FxFrameLog.start(source,seconds);
            }
            FxTemplate type = FxTemplate.named(name);
            if (type == null && !name.contains(":")) throw new FxError(name, "template", name);
            if (type != null) {
                FxSpec spec = FxSpec.of(type, pieces.length == 1 ? "" : pieces[1]);
                pending = new FxStudioScreen(null, new FxDocument(FxProject.single(spec)), null);
            } else {
                var entry = FxLibrary.local().open(name);
                var options = FxOptions.read(pieces.length > 1 ? pieces[1] : "");
                pending = new FxStudioScreen(null, FxRequest.named(entry.document(), options.values()), entry);
            }
            return 1;
        } catch (FxError error) {
            source.sendError(FxText.error(error));
            return 0;
        }
    }
}
