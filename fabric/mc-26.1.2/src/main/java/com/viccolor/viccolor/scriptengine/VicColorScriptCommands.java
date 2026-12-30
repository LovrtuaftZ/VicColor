// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages;
import com.viccolor.viccolor.vicparticle.VicParticleNetworking;
import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /viccolor} 命令：Python 特效脚本管理。 */
public final class VicColorScriptCommands {

    private VicColorScriptCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("viccolor");
        root.then(VicColorScriptSimHzCommands.build());
        root.then(
                Commands.literal("reload_effects")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(VicColorScriptCommands::runReloadEffects));
        root.then(Commands.literal("stats").executes(VicColorScriptCommands::runStats));
        root.then(Commands.literal("gpu_audit").executes(VicColorScriptCommands::runGpuAudit));
        dispatcher.register(root);
    }

    private static int runStats(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource()
                    .sendFailure(Component.translatable("commands.viccolor.stats.player_only"));
            return 0;
        }
        VicParticleNetworking.sendToPlayer(
                player, VicParticleNetworking.STATS_REQUEST, VicParticleNetworking.createPayloadBuffer());
        return Command.SINGLE_SUCCESS;
    }

    private static int runGpuAudit(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource()
                    .sendFailure(Component.translatable("commands.viccolor.stats.player_only"));
            return 0;
        }
        VicParticleNetworking.sendToPlayer(
                player, VicParticleNetworking.GPU_AUDIT_REQUEST, VicParticleNetworking.createPayloadBuffer());
        return Command.SINGLE_SUCCESS;
    }

    private static int runReloadEffects(CommandContext<CommandSourceStack> ctx) {
        ScriptEffectPaths.ensureEffectsDirectory();
        int count = ScriptEffectPaths.scanEffectIds().size();
        broadcast(
                ctx,
                VicParticleNetworking.EFFECTS_RELOAD,
                buf ->
                        VicParticleNetworkMessages.VicParticleEffectsReloadPacket.encode(
                                new VicParticleNetworkMessages.VicParticleEffectsReloadPacket(), buf));
        ctx.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.viccolor.script.reload_effects_ok", count),
                        true);
        return 1;
    }

    private static void broadcast(
            CommandContext<CommandSourceStack> ctx, int type, Consumer<FriendlyByteBuf> encoder) {
        FriendlyByteBuf payload = new FriendlyByteBuf(Unpooled.buffer());
        encoder.accept(payload);
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player != null) {
            VicParticleNetworking.sendToAllPlayers(player, type, payload);
        } else {
            VicParticleNetworking.sendToAllPlayers(ctx.getSource().getServer(), type, payload);
        }
    }
}

