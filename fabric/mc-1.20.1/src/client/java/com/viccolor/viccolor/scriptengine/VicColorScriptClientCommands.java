// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.mojang.brigadier.CommandDispatcher;
import com.viccolor.viccolor.vicparticle.debug.VicParticlePerfHud;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/**
 * 客户端 {@code /viccolor} 命令（联机物理客户端与单人聊天框）。
 *
 * <p>单人集成服聊天框会先匹配客户端命令树；{@code reload_effects} 等子命令须在此注册，
 * 否则 Brigadier 会在 {@code viccolor} 后报「错误的命令参数」。
 */
public final class VicColorScriptClientCommands {

    private VicColorScriptClientCommands() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommandManager.literal("vcscript")
                .then(ClientCommandManager.literal("reset").executes(ctx -> ScriptConsentClient.reset())));
        dispatcher.register(
                ClientCommandManager.literal("viccolor")
                        .then(VicColorScriptSimHzClientBridge.build())
                        .then(
                                ClientCommandManager.literal("reload_effects")
                                        .executes(VicColorScriptClientCommands::runReloadEffects))
                        .then(
                                ClientCommandManager.literal("stats")
                                        .executes(
                                                ctx -> {
                                                    for (String line :
                                                            VicParticlePerfHud.currentLines()) {
                                                        ctx.getSource()
                                                                .sendFeedback(
                                                                        Component.literal(line));
                                                    }
                                                    return 1;
                                                }))
                        .then(
                                ClientCommandManager.literal("gpu_audit")
                                        .executes(
                                                ctx -> {
                                                    for (String line :
                                                            com.viccolor.viccolor.vicparticle.gpu
                                                                    .VicGpuSimReadbackAudit
                                                                    .formatLines()) {
                                                        ctx.getSource()
                                                                .sendFeedback(
                                                                        Component.literal(line));
                                                    }
                                                    return 1;
                                                })));
    }

    private static int runReloadEffects(
            com.mojang.brigadier.context.CommandContext<FabricClientCommandSource> ctx) {
        ScriptEffectPaths.ensureEffectsDirectory();
        int count = ScriptEffectPaths.scanEffectIds().size();
        ScriptManager.getInstance()
                .reloadAllEffectsAsync(
                        () -> {
                            ctx.getSource()
                                    .sendFeedback(
                                            Component.translatable(
                                                    "commands.viccolor.script.reload_effects_ok",
                                                    count));
                            ScriptEmitterManager.getInstance().flushPendingSpawnsIfReady();
                        });
        return 1;
    }
}
