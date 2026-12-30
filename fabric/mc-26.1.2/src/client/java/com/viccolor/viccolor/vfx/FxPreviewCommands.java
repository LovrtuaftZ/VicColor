// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.Screen;

/** A client-only entry point, including for players without command privileges. */
final class FxPreviewCommands {
    private static Screen pending;
    private FxPreviewCommands() {}

    static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(ClientCommands.literal("vicpreview")
                        .executes(ctx -> { pending = new FxStudioScreen(null); return 1; })
                        .then(ClientCommands.argument("template", StringArgumentType.greedyString())
                                .suggests(FxSuggestions::preview)
                                .executes(ctx -> open(ctx.getSource(), StringArgumentType.getString(ctx, "template"))))));
        // A chat submission closes the chat screen after the local command returns.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Screen screen = pending;
            pending = null;
            if (screen != null && client.level != null && client.player != null) client.setScreen(screen);
        });
    }

    private static int open(FabricClientCommandSource source, String input) {
        if (input.strip().equals("menu")) {
            pending = new com.viccolor.viccolor.preset.VicColorParticleMenuScreen();
            return 1;
        }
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
