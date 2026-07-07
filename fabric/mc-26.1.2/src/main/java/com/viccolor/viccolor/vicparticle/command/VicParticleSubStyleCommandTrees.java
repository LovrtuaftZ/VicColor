package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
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

        if (supportsDedicatedShortcut(params[0])) {
            VicParticleDedicatedParamDef[] shortcutRequired = leadingRequiredParams(params);
            ArgumentBuilder<CommandSourceStack, ?> optionalLate =
                    shortcutRequired.length < params.length
                            ? attachDedicatedChain(
                                    params,
                                    shortcutRequired.length,
                                    params.length,
                                    execute,
                                    null)
                            : null;
            ArgumentBuilder<CommandSourceStack, ?> shortcut =
                    attachDedicatedParamsRange(
                            params, 0, shortcutRequired.length, execute, optionalLate);
            literal.then(shortcut);
        }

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

    private static VicParticleDedicatedParamDef[] leadingRequiredParams(
            VicParticleDedicatedParamDef[] params) {
        int count = VicParticleDedicatedParamSplit.countLeadingRequired(params);
        if (count <= 0) {
            return new VicParticleDedicatedParamDef[0];
        }
        VicParticleDedicatedParamDef[] leading = new VicParticleDedicatedParamDef[count];
        System.arraycopy(params, 0, leading, 0, count);
        return leading;
    }

    /** 首个必填专用参数能否与 {@code particle} 在词法上区分（决定是否注册快捷分支）。 */
    static boolean supportsDedicatedShortcut(VicParticleDedicatedParamDef firstRequired) {
        return switch (firstRequired.kind()) {
            case TEXT, MODEL_FILE, POINTCLOUD_FILE, IMAGE_FILE -> true;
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
        return attachDedicatedParamsRange(params, from, to, execute, inner);
    }

    private static ArgumentBuilder<CommandSourceStack, ?> attachDedicatedParamsRange(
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
