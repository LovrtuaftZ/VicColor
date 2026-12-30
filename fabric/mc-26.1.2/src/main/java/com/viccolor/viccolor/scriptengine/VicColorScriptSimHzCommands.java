// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /viccolor simhz} 子命令（无需 OP；Python 特效仿真频率）。 */
public final class VicColorScriptSimHzCommands {

    private static final SuggestionProvider<CommandSourceStack> COMMON_HZ_SUGGESTIONS =
            (ctx, builder) -> {
                for (int hz : List.of(20, 60, 120, 240)) {
                    if (hz >= ScriptSimSettings.MIN_SIM_HZ && hz <= ScriptSimSettings.MAX_SIM_HZ) {
                        builder.suggest(hz);
                    }
                }
                return builder.buildFuture();
            };

    private VicColorScriptSimHzCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("simhz")
                .executes(VicColorScriptSimHzCommands::runShowStatus)
                .then(Commands.literal("reset").executes(VicColorScriptSimHzCommands::runReset))
                .then(Commands.literal("save").executes(VicColorScriptSimHzCommands::runSaveCurrent))
                .then(
                        Commands.argument(
                                        "hz",
                                        IntegerArgumentType.integer(
                                                ScriptSimSettings.MIN_SIM_HZ,
                                                ScriptSimSettings.MAX_SIM_HZ))
                                .suggests(COMMON_HZ_SUGGESTIONS)
                                .executes(VicColorScriptSimHzCommands::runSetHz));
    }

    private static int runShowStatus(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.viccolor.script.simhz_status",
                                ScriptSimSettings.simHz(),
                                ScriptSimSettings.configuredSimHz()),
                false);
        source.sendSuccess(
                () -> Component.translatable("commands.viccolor.script.simhz_status_hint"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int runSetHz(CommandContext<CommandSourceStack> ctx) {
        int hz = IntegerArgumentType.getInteger(ctx, "hz");
        ScriptSimSettings.setRuntimeSimHz(hz);
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.viccolor.script.simhz_set",
                                        ScriptSimSettings.simHz()),
                        true);
        return Command.SINGLE_SUCCESS;
    }

    private static int runReset(CommandContext<CommandSourceStack> ctx) {
        ScriptSimSettings.resetRuntimeSimHz();
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.viccolor.script.simhz_reset",
                                        ScriptSimSettings.configuredSimHz()),
                        true);
        return Command.SINGLE_SUCCESS;
    }

    private static int runSaveCurrent(CommandContext<CommandSourceStack> ctx) {
        int hz = ScriptSimSettings.simHz();
        if (!ScriptSimHzPersistence.persistSimHz(hz)) {
            ctx.getSource()
                    .sendFailure(Component.translatable("commands.viccolor.script.simhz_save_failed"));
            return 0;
        }
        ctx.getSource()
                .sendSuccess(
                        () -> Component.translatable("commands.viccolor.script.simhz_save_ok", hz),
                        true);
        return Command.SINGLE_SUCCESS;
    }
}
