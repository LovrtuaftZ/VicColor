// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * 为每个二级样式构建<strong>独立</strong>命令子树。
 *
 * <p>文本显示类（{@link VicParticleAssetKind#TEXT}）：{@code textContent} 在 {@code origin} 后，
 * {@code font} 在 {@code textContent} 与 {@code scale} 之间，{@code facing*} 紧跟 {@code font}，其余专用参数在 timing 链之后。
 */
public final class VicParticleSubStyleCommandTrees {

    private VicParticleSubStyleCommandTrees() {}

    public static ArgumentBuilder<CommandSourceStack, ?> build(
            VicParticleAssetSubStyleDef def, Command<CommandSourceStack> execute) {
        LiteralArgumentBuilder<CommandSourceStack> literal = Commands.literal(def.id());
        VicParticleDedicatedParamDef[] params = def.dedicatedParams();
        VicParticleDedicatedParamSplit.Result split = VicParticleDedicatedParamSplit.split(params);
        int leadingRequired = VicParticleDedicatedParamSplit.countLeadingRequired(params);

        if (leadingRequired == 0) {
            attachPrefixOnly(literal, def, execute, split);
            return literal;
        }

        // Brigadier 同时读完两个分支时优先选择先注册的分支，即使该分支不能执行。
        // 文件、数字、裸文本都可能也是合法的粒子 ID。短分支先挂载，HUD 另检查完整前缀。
        if (supportsDedicatedShortcut(params[0])) {
            var first = params[0];
            var type = first.kind() == VicParticleDedicatedParamKind.TEXT
                    ? VicParticleTextArgumentType.Shortcut.INSTANCE
                    : first.argumentType();
            var shortcut = Commands.argument(first.name(), type)
                    .suggests(VicParticleDedicatedSuggestions.forParam(first));
            if (leadingRequired == 1) {
                shortcut.executes(execute);
            }
            if (params.length > 1) {
                shortcut.then(attachDedicatedChain(params, 1, params.length, execute, null));
            }
            literal.then(shortcut);
        }

        ArgumentBuilder<CommandSourceStack, ?> lateDedicated =
                attachDedicatedChain(split.late(), 0, split.late().length, execute, null);

        VicParticleGlobalPrefixBuilder.attach(
                literal,
                def.kind(),
                execute,
                lateDedicated,
                split.earlyText(),
                split.earlyFont(),
                split.earlyFacing(),
                false,
                false,
                VicParticleDedicatedParamSplit.allRequiredInEarlyPrefix(params));

        return literal;
    }

    private static void attachPrefixOnly(
            LiteralArgumentBuilder<CommandSourceStack> literal,
            VicParticleAssetSubStyleDef def,
            Command<CommandSourceStack> execute,
            VicParticleDedicatedParamSplit.Result split) {
        ArgumentBuilder<CommandSourceStack, ?> lateDedicated =
                split.late().length == 0
                        ? null
                        : attachDedicatedChain(split.late(), 0, split.late().length, execute, null);
        VicParticleGlobalPrefixBuilder.attach(
                literal,
                def.kind(),
                execute,
                lateDedicated,
                split.earlyText(),
                split.earlyFont(),
                split.earlyFacing(),
                true,
                true,
                true);
    }

    /** 首个必填专用参数是否支持快捷写法。 */
    static boolean supportsDedicatedShortcut(VicParticleDedicatedParamDef firstRequired) {
        return switch (firstRequired.kind()) {
            case TEXT, MODEL_FILE, POINTCLOUD_FILE, IMAGE_FILE, SEQUENCE_ID -> true;
            case STRING, DOUBLE, INTEGER -> firstRequired.required();
            default -> false;
        };
    }

    static ArgumentBuilder<CommandSourceStack, ?> attachDedicatedChain(
            VicParticleDedicatedParamDef[] params,
            int from,
            int to,
            Command<CommandSourceStack> execute,
            ArgumentBuilder<CommandSourceStack, ?> inner) {
        if (from >= to) {
            return inner;
        }
        ArgumentBuilder<CommandSourceStack, ?> chain = inner;
        for (int i = to - 1; i >= from; i--) {
            VicParticleDedicatedParamDef param = params[i];
            RequiredArgumentBuilder<CommandSourceStack, ?> node =
                    Commands.argument(param.name(), param.argumentType());
            node.suggests(VicParticleDedicatedSuggestions.forParam(param));
            node.executes(execute);
            if (chain != null) {
                node.then(chain);
            }
            chain = node;
        }
        return chain;
    }
}
