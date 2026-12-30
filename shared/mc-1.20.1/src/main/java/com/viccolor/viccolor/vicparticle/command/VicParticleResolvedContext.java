// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.ShapeColorBundleParseResult;
import com.viccolor.viccolor.vicparticle.VicParticleCommandArgs;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** 全局前缀解析结果：particle / origin / color / scale。 */
public record VicParticleResolvedContext(
        ResourceLocation particleId,
        Vec3 origin,
        String[] singleColor,
        ShapeColorBundleParseResult shapeColor,
        double scale) {

    public static VicParticleResolvedContext resolveShape(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation particleId = VicParticleCommandArgs.resolvedParticle(ctx);
        Vec3 origin = VicParticleCommandArgs.resolvedOrigin(ctx);
        ShapeColorBundleParseResult shapeColor = VicParticleCommandArgs.prefixShapeColor(ctx);
        double scale = VicParticleCommandArgs.prefixScale(ctx);
        return new VicParticleResolvedContext(
                particleId, origin, null, shapeColor, scale);
    }

    public static VicParticleResolvedContext resolveText(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation particleId = VicParticleCommandArgs.resolvedParticle(ctx);
        Vec3 origin = VicParticleCommandArgs.resolvedTextOrigin(ctx);
        ShapeColorBundleParseResult shapeColor = VicParticleCommandArgs.prefixShapeColor(ctx);
        double scale = VicParticleCommandArgs.prefixScale(ctx);
        return new VicParticleResolvedContext(
                particleId, origin, null, shapeColor, scale);
    }

    public static VicParticleResolvedContext resolveSingle(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation particleId = VicParticleCommandArgs.resolvedParticle(ctx);
        Vec3 origin = VicParticleCommandArgs.resolvedOrigin(ctx);
        String[] singleColor = VicParticleCommandArgs.prefixSingleColor(ctx);
        double scale = VicParticleCommandArgs.prefixScale(ctx);
        return new VicParticleResolvedContext(
                particleId, origin, singleColor, null, scale);
    }

    public static VicParticleResolvedContext resolveEffect(
            CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation particleId = VicParticleCommandArgs.resolvedParticle(ctx);
        Vec3 origin = VicParticleCommandArgs.resolvedOrigin(ctx);
        String[] singleColor = VicParticleCommandArgs.prefixSingleColor(ctx);
        return new VicParticleResolvedContext(particleId, origin, singleColor, null, 1.0);
    }
}
