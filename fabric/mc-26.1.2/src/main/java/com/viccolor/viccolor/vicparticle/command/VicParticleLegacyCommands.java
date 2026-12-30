// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleCommandTree;
import com.viccolor.viccolor.vicparticle.VicParticleCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;

/** legacy single / shape 原语法分支。 */
public final class VicParticleLegacyCommands {

    private VicParticleLegacyCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> buildLegacyBranch() {
        return Commands.literal("legacy").then(buildSingleBranch(VicParticleCommands::runSingleLegacy))
                .then(buildShapeBranch(VicParticleCommands::runShapeLegacy));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildRootDeprecatedSingleBranch() {
        return buildSingleBranch(
                ctx -> {
                    int result = VicParticleCommands.runSingleLegacy(ctx);
                    VicParticleAssetCommands.sendDeprecatedHint(ctx);
                    return result;
                });
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildRootDeprecatedShapeBranch() {
        return buildShapeBranch(
                ctx -> {
                    int result = VicParticleCommands.runShapeLegacy(ctx);
                    VicParticleAssetCommands.sendDeprecatedHint(ctx);
                    return result;
                });
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildSingleBranch(
            Command<CommandSourceStack> execute) {
        return Commands.literal("single")
                .then(
                        Commands.argument("particle", VicParticleParticleArgumentType.particle())
                                .then(
                                        Commands.argument("origin", Vec3Argument.vec3())
                                                .then(
                                                        Commands.argument("start", Vec3Argument.vec3())
                                                                .executes(execute)
                                                                .then(
                                                                        VicParticleCommandTree
                                                                                .buildSingleOptionalTail(
                                                                                        execute)))));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildShapeBranch(
            Command<CommandSourceStack> execute) {
        return Commands.literal("shape")
                .then(
                        Commands.argument("particle", VicParticleParticleArgumentType.particle())
                                .then(
                                        Commands.argument("origin", Vec3Argument.vec3())
                                                .executes(execute)
                                                .then(
                                                        VicParticleCommandTree.buildShapeOptionalTail(
                                                                execute))));
    }
}
