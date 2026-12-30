// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** 根据 AssetDefinitions 挂载前缀 + 专用参数（无通用变换尾）。 */
public final class VicParticleAssetCommandFactory {

    private VicParticleAssetCommandFactory() {}

    public static LiteralArgumentBuilder<CommandSourceStack> buildCategoryBranch(
            VicParticleAssetCategory category, CommandFactory factory) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(category.id());
        for (VicParticleAssetSubStyleDef def : VicParticleAssetDefinitions.substylesOf(category)) {
            root.then(VicParticleSubStyleCommandTrees.build(def, factory.create(def)));
        }
        return root;
    }

    @FunctionalInterface
    public interface CommandFactory {
        Command<CommandSourceStack> create(VicParticleAssetSubStyleDef def);
    }
}
