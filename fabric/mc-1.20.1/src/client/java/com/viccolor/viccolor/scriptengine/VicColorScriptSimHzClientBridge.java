// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

final class VicColorScriptSimHzClientBridge {

    private static final SuggestionProvider<FabricClientCommandSource> COMMON_HZ_SUGGESTIONS =
            (ctx, builder) -> {
                for (int hz : List.of(20, 60, 120, 240)) {
                    if (hz >= ScriptSimSettings.MIN_SIM_HZ && hz <= ScriptSimSettings.MAX_SIM_HZ) {
                        builder.suggest(hz);
                    }
                }
                return builder.buildFuture();
            };

    private VicColorScriptSimHzClientBridge() {}

    static LiteralArgumentBuilder<FabricClientCommandSource> build() {
        return ClientCommandManager.literal("simhz")
                .executes(VicColorScriptSimHzClientBridge::runShowStatus)
                .then(
                        ClientCommandManager.literal("reset")
                                .executes(VicColorScriptSimHzClientBridge::runReset))
                .then(
                        ClientCommandManager.literal("save")
                                .executes(VicColorScriptSimHzClientBridge::runSaveCurrent))
                .then(
                        ClientCommandManager.argument(
                                        "hz",
                                        IntegerArgumentType.integer(
                                                ScriptSimSettings.MIN_SIM_HZ,
                                                ScriptSimSettings.MAX_SIM_HZ))
                                .suggests(COMMON_HZ_SUGGESTIONS)
                                .executes(VicColorScriptSimHzClientBridge::runSetHz));
    }

    private static int runShowStatus(CommandContext<FabricClientCommandSource> ctx) {
        FabricClientCommandSource source = ctx.getSource();
        source.sendFeedback(
                Component.translatable(
                        "commands.viccolor.script.simhz_status",
                        ScriptSimSettings.simHz(),
                        ScriptSimSettings.configuredSimHz()));
        source.sendFeedback(Component.translatable("commands.viccolor.script.simhz_status_hint"));
        return Command.SINGLE_SUCCESS;
    }

    private static int runSetHz(CommandContext<FabricClientCommandSource> ctx) {
        int hz = IntegerArgumentType.getInteger(ctx, "hz");
        ScriptSimSettings.setRuntimeSimHz(hz);
        ctx.getSource()
                .sendFeedback(
                        Component.translatable(
                                "commands.viccolor.script.simhz_set", ScriptSimSettings.simHz()));
        return Command.SINGLE_SUCCESS;
    }

    private static int runReset(CommandContext<FabricClientCommandSource> ctx) {
        ScriptSimSettings.resetRuntimeSimHz();
        ctx.getSource()
                .sendFeedback(
                        Component.translatable(
                                "commands.viccolor.script.simhz_reset",
                                ScriptSimSettings.configuredSimHz()));
        return Command.SINGLE_SUCCESS;
    }

    private static int runSaveCurrent(CommandContext<FabricClientCommandSource> ctx) {
        int hz = ScriptSimSettings.simHz();
        FabricClientCommandSource source = ctx.getSource();
        if (!VicColorScriptConfig.persistScriptSimHz(hz)) {
            source.sendError(Component.translatable("commands.viccolor.script.simhz_save_failed"));
            return 0;
        }
        source.sendFeedback(Component.translatable("commands.viccolor.script.simhz_save_ok", hz));
        return Command.SINGLE_SUCCESS;
    }
}
