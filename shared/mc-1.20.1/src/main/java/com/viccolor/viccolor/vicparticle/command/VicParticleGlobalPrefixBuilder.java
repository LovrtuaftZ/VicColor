// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.viccolor.viccolor.vicparticle.VicParticlePrefixShapeColorBundleArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePrefixSingleColorBundleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * 构建 P8 全局前缀链（<strong>顺序省略，不可跳段</strong>）：
 * {@code [particle]→[origin]→[textContent…]→[font]→[facing*]→[color]→[scale]→[drawDuration]→[fadeDuration]→[lifetime]}。
 */
public final class VicParticleGlobalPrefixBuilder {

    private static final VicParticleDedicatedParamDef[] NO_EARLY = new VicParticleDedicatedParamDef[0];

    private VicParticleGlobalPrefixBuilder() {}

    public static ArgumentBuilder<CommandSourceStack, ?> attach(
            ArgumentBuilder<CommandSourceStack, ?> anchor,
            VicParticleAssetKind kind,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> afterTiming) {
        return attach(anchor, kind, execute, afterTiming, NO_EARLY, NO_EARLY, NO_EARLY, true, true, true);
    }

    public static ArgumentBuilder<CommandSourceStack, ?> attach(
            ArgumentBuilder<CommandSourceStack, ?> anchor,
            VicParticleAssetKind kind,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> afterTiming,
            boolean bareExecute) {
        return attach(anchor, kind, execute, afterTiming, NO_EARLY, NO_EARLY, NO_EARLY, bareExecute, bareExecute, bareExecute);
    }

    public static ArgumentBuilder<CommandSourceStack, ?> attach(
            ArgumentBuilder<CommandSourceStack, ?> anchor,
            VicParticleAssetKind kind,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> afterTiming,
            VicParticleDedicatedParamDef[] earlyTextAfterOrigin,
            boolean bareExecute,
            boolean prefixExecutes) {
        return attach(
                anchor,
                kind,
                execute,
                afterTiming,
                earlyTextAfterOrigin,
                NO_EARLY,
                NO_EARLY,
                bareExecute,
                prefixExecutes,
                prefixExecutes);
    }

    public static ArgumentBuilder<CommandSourceStack, ?> attach(
            ArgumentBuilder<CommandSourceStack, ?> anchor,
            VicParticleAssetKind kind,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> afterTiming,
            VicParticleDedicatedParamDef[] earlyTextAfterOrigin,
            VicParticleDedicatedParamDef[] earlyFontBeforeScale,
            VicParticleDedicatedParamDef[] earlyFacingBeforeColor,
            boolean bareExecute,
            boolean headPrefixExecutes,
            boolean tailPrefixExecutes) {
        ArgumentBuilder<CommandSourceStack, ?> chain = afterTiming;
        chain =
                timingArg(
                        "lifetime",
                        VicParticleLifetimeArgumentType.lifetime(),
                        execute,
                        chain,
                        tailPrefixExecutes);
        chain =
                timingArg(
                        "fadeDuration",
                        VicParticleFadeDurationArgumentType.fadeDuration(),
                        execute,
                        chain,
                        tailPrefixExecutes);
        chain =
                timingArg(
                        "drawDuration",
                        VicParticleDrawDurationArgumentType.drawDuration(),
                        execute,
                        chain,
                        tailPrefixExecutes);
        chain = scaleArg(execute, chain, tailPrefixExecutes);
        if (usesShapeColor(kind)) {
            chain =
                    colorArg(
                            "color",
                            VicParticlePrefixShapeColorBundleArgumentType.prefixShapeBundle(),
                            execute,
                            chain,
                            tailPrefixExecutes);
        } else {
            chain =
                    colorArg(
                            "color",
                            VicParticlePrefixSingleColorBundleArgumentType.prefixSingleBundle(),
                            execute,
                            chain,
                            tailPrefixExecutes);
        }
        if (earlyFacingBeforeColor.length > 0) {
            chain =
                    VicParticleSubStyleCommandTrees.attachDedicatedChain(
                            earlyFacingBeforeColor, 0, earlyFacingBeforeColor.length, execute, chain);
        }
        if (earlyFontBeforeScale.length > 0) {
            chain =
                    VicParticleSubStyleCommandTrees.attachDedicatedChain(
                            earlyFontBeforeScale, 0, earlyFontBeforeScale.length, execute, chain);
        }
        if (earlyTextAfterOrigin.length > 0) {
            chain =
                    VicParticleSubStyleCommandTrees.attachDedicatedChain(
                            earlyTextAfterOrigin, 0, earlyTextAfterOrigin.length, execute, chain);
        }
        chain =
                optionalArg(
                        "origin",
                        VicParticleOriginArgumentType.origin(),
                        (ctx, builder) -> VicParticleOriginArgumentType.origin().listSuggestions(ctx, builder),
                        execute,
                        chain,
                        headPrefixExecutes);
        chain =
                optionalArg(
                        "particle",
                        VicParticleParticleArgumentType.particle(),
                        (ctx, builder) ->
                                VicParticleParticleArgumentType.particle().listSuggestions(ctx, builder),
                        execute,
                        chain,
                        headPrefixExecutes);
        if (bareExecute) {
            anchor.executes(execute);
        }
        return anchor.then(chain);
    }

    private static boolean usesShapeColor(VicParticleAssetKind kind) {
        return kind == VicParticleAssetKind.SHAPE
                || kind == VicParticleAssetKind.TEXT
                || kind == VicParticleAssetKind.POINT_DISPLAY
                || kind == VicParticleAssetKind.IMAGE;
    }

    /** effect：particle / origin / color / lifetime（顺序省略，不可跳段）。 */
    public static ArgumentBuilder<CommandSourceStack, ?> attachEffect(
            ArgumentBuilder<CommandSourceStack, ?> anchor,
            Command<CommandSourceStack> execute) {
        ArgumentBuilder<CommandSourceStack, ?> chain =
                timingArg("lifetime", VicParticleLifetimeArgumentType.lifetime(), execute, null, true);
        chain =
                colorArg(
                        "color",
                        VicParticlePrefixSingleColorBundleArgumentType.prefixSingleBundle(),
                        execute,
                        chain,
                        true);
        chain =
                optionalArg(
                        "origin",
                        VicParticleOriginArgumentType.origin(),
                        (ctx, builder) -> VicParticleOriginArgumentType.origin().listSuggestions(ctx, builder),
                        execute,
                        chain,
                        true);
        chain =
                optionalArg(
                        "particle",
                        VicParticleParticleArgumentType.particle(),
                        (ctx, builder) ->
                                VicParticleParticleArgumentType.particle().listSuggestions(ctx, builder),
                        execute,
                        chain,
                        true);
        return anchor.executes(execute).then(chain);
    }

    private static ArgumentBuilder<CommandSourceStack, ?> scaleArg(
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> then,
            boolean prefixExecutes) {
        RequiredArgumentBuilder<CommandSourceStack, Double> node =
                Commands.argument(
                        "scale", VicParticleOptionalDoubleArgumentType.doubleArg());
        node.suggests(VicParticlePrefixSuggestions.SCALE);
        if (prefixExecutes) {
            node.executes(execute);
        }
        node.then(then);
        return node;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> timingArg(
            String name,
            com.mojang.brigadier.arguments.ArgumentType<Integer> type,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> then,
            boolean prefixExecutes) {
        RequiredArgumentBuilder<CommandSourceStack, Integer> node = Commands.argument(name, type);
        node.suggests((ctx, builder) -> type.listSuggestions(ctx, builder));
        if (prefixExecutes) {
            node.executes(execute);
        }
        if (then != null) {
            node.then(then);
        }
        return node;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> colorArg(
            String name,
            com.mojang.brigadier.arguments.ArgumentType<?> type,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> then,
            boolean prefixExecutes) {
        RequiredArgumentBuilder<CommandSourceStack, ?> node = Commands.argument(name, type);
        node.suggests((ctx, builder) -> suggestColor(type, ctx, builder));
        if (prefixExecutes) {
            node.executes(execute);
        }
        node.then(then);
        return node;
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
            suggestColor(
                    com.mojang.brigadier.arguments.ArgumentType<?> type,
                    com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx,
                    com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        if (type instanceof VicParticlePrefixShapeColorBundleArgumentType shapeColor) {
            return shapeColor.listSuggestions(ctx, builder);
        }
        if (type instanceof VicParticlePrefixSingleColorBundleArgumentType singleColor) {
            return singleColor.listSuggestions(ctx, builder);
        }
        return VicParticleSuggestionUtil.withDefaultFirst(builder, "-", "default");
    }

    private static ArgumentBuilder<CommandSourceStack, ?> optionalArg(
            String name,
            com.mojang.brigadier.arguments.ArgumentType<?> type,
            com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> suggests,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> then,
            boolean prefixExecutes) {
        RequiredArgumentBuilder<CommandSourceStack, ?> node = Commands.argument(name, type);
        node.suggests(suggests);
        if (prefixExecutes) {
            node.executes(execute);
        }
        if (then != null) {
            node.then(then);
        }
        return node;
    }
}
