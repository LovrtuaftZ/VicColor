// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.vfx.FxCommands;
import com.viccolor.viccolor.vfx.FxTemplate;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/** 从注册用的样式定义生成帮助。预设仅在服务端按名称解析，使用原执行者的位置和权限。 */
public final class VicParticleAuthorCommands {
    private static final String KEY = "commands.viccolor.vicparticle.";
    private static final DynamicCommandExceptionType MISSING = new DynamicCommandExceptionType(
            name -> Component.translatable(KEY + "preset_missing", name));
    private static final DynamicCommandExceptionType INVALID = new DynamicCommandExceptionType(
            name -> Component.translatable(KEY + "preset_invalid", name));
    private static final Set<String> EXTRA_SPAWN_BRANCHES = Set.of("single", "shape", "text", "effect", "play");

    private VicParticleAuthorCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> buildPlay(
            CommandDispatcher<CommandSourceStack> dispatcher) {
        return Commands.literal("play").then(
                Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            String prefix = builder.getRemainingLowerCase();
                            for (VicColorPreset preset : ParticlePresetManager.getInstance().getAllPresets()) {
                                String name = preset.getName();
                                if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) builder.suggest(name);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name").strip();
                            String command = ParticlePresetManager.getInstance().findByName(name)
                                    .orElseThrow(() -> MISSING.create(name)).getCommand();
                            if (command.startsWith("/")) command = command.substring(1);
                            if (!isSpawnCommand(command)) throw INVALID.create(name);
                            return dispatcher.execute(command, ctx.getSource());
                        }));
    }

    static boolean isSpawnCommand(String command) {
        if (command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) return false;
        String[] parts = command.split(" ", 3);
        if (parts.length != 3 || !parts[0].equals("particlevic")) return false;
        return EXTRA_SPAWN_BRANCHES.contains(parts[1])
                || Arrays.stream(VicParticleAssetCategory.values()).anyMatch(c -> c.id().equals(parts[1]));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildHelp() {
        var names = Component.empty();
        for (var category : VicParticleAssetCategory.values()) {
            if (!names.getSiblings().isEmpty()) names.append("  ");
            names.append(suggestion(category.id(), "/particlevic help " + category.id()));
        }
        var root = Commands.literal("help").executes(ctx -> {
            ctx.getSource().sendSystemMessage(Component.translatable(KEY + "help", names));
            FxCommands.overview(ctx.getSource());
            return 1;
        });
        for (FxTemplate type : FxTemplate.values()) {
            if (type == FxTemplate.TRAIL) continue; // Also the name of an existing category.
            root.then(Commands.literal(type.id()).executes(ctx -> {
                FxCommands.templateHelp(ctx.getSource(), type);
                return 1;
            }));
        }
        for (var category : VicParticleAssetCategory.values()) {
            var branch = Commands.literal(category.id());
            var styles = VicParticleAssetDefinitions.substylesOf(category);
            branch.executes(ctx -> {
                if (category == VicParticleAssetCategory.LEGACY) {
                    ctx.getSource().sendSystemMessage(Component.translatable(KEY + "help_legacy"));
                } else {
                    ctx.getSource().sendSystemMessage(Component.translatable(KEY + "help_styles", category.id()));
                    for (var style : styles) ctx.getSource().sendSystemMessage(exampleLink(style));
                    if (category == VicParticleAssetCategory.TRAIL) FxCommands.templateHelp(ctx.getSource(), FxTemplate.TRAIL);
                }
                return 1;
            });
            for (var style : styles) {
                branch.then(Commands.literal(style.id()).executes(ctx -> {
                    ctx.getSource().sendSystemMessage(Component.translatable(KEY + "help_example", exampleLink(style)));
                    String params = Arrays.stream(style.dedicatedParams())
                            .map(p -> p.required() ? "<" + p.name() + ">"
                                    : "[" + p.name() + "=" + p.defaultSuggestion() + "]")
                            .collect(Collectors.joining(" "));
                    if (!params.isEmpty()) {
                        ctx.getSource().sendSystemMessage(Component.translatable(KEY + "help_parameters", params));
                    }
                    return 1;
                }));
            }
            root.then(branch);
        }
        return root;
    }

    public static String shortExample(VicParticleAssetSubStyleDef style) {
        StringBuilder text = new StringBuilder("particlevic ")
                .append(style.category().id()).append(' ').append(style.id());
        for (var p : style.dedicatedParams()) {
            if (!p.required()) break;
            text.append(' ').append(p.defaultSuggestion());
        }
        return text.toString();
    }

    private static Component exampleLink(VicParticleAssetSubStyleDef style) {
        String command = "/" + shortExample(style);
        return suggestion(command, command);
    }

    private static Component suggestion(String label, String command) {
        return Component.literal(label).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command)));
    }
}
