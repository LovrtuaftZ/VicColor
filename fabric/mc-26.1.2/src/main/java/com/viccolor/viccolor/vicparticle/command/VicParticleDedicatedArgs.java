// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;



import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import com.viccolor.viccolor.vicparticle.ModelLocalVec3;

import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;

import com.viccolor.viccolor.vicparticle.VicParticleCommandArgs;

import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;

import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;

import com.viccolor.viccolor.vicparticle.VicParticleSequenceArgumentType;

import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;

import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;

import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;

import net.minecraft.commands.CommandSourceStack;



/** 读取专用参数（含默认值与 {@code -} 占位）。 */

public final class VicParticleDedicatedArgs {



    private VicParticleDedicatedArgs() {}



    public static double dbl(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def) {

        if (VicParticleCommandArgs.has(ctx, def.name())) {

            double value = VicParticleOptionalDoubleArgumentType.getDouble(ctx, def.name());

            if (VicParticleDashUtil.isDoubleDash(value)) {

                return def.defaultDouble();

            }

            return value;

        }

        return def.defaultDouble();

    }



    public static int integer(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def) {

        if (VicParticleCommandArgs.has(ctx, def.name())) {

            int value = VicParticleOptionalIntegerArgumentType.getInteger(ctx, def.name());

            if (VicParticleDashUtil.isIntegerDash(value)) {

                return def.defaultInt();

            }

            return value;

        }

        return def.defaultInt();

    }



    public static String stringEnum(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def) {

        if (VicParticleCommandArgs.has(ctx, def.name())) {

            String value = ctx.getArgument(def.name(), String.class);

            if (VicParticleDashUtil.isStringDash(value)) {

                return def.defaultString();

            }

            return value;

        }

        return def.defaultString();

    }



    public static String string(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def)

            throws CommandSyntaxException {

        if (VicParticleCommandArgs.has(ctx, def.name())) {

            return readStringArg(ctx, def);

        }

        return def.defaultString();

    }



    public static String requiredString(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def)

            throws CommandSyntaxException {

        if (!VicParticleCommandArgs.has(ctx, def.name())) {

            throw new IllegalStateException("Missing required dedicated param: " + def.name());

        }

        return readStringArg(ctx, def);

    }

    public static double requiredDbl(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def) {

        if (!VicParticleCommandArgs.has(ctx, def.name())) {

            throw new IllegalStateException("Missing required dedicated param: " + def.name());

        }

        return DoubleArgumentType.getDouble(ctx, def.name());

    }



    public static ModelLocalVec3 localVec3(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def)

            throws CommandSyntaxException {

        if (VicParticleCommandArgs.has(ctx, def.name())) {

            return ModelLocalVec3ArgumentType.getModelLocalVec3(ctx, def.name());

        }

        return ModelLocalVec3.allDefault();

    }



    public static double spinSign(CommandContext<CommandSourceStack> ctx, String name, double defaultCw)

            throws CommandSyntaxException {

        String dir =

                VicParticleCommandArgs.has(ctx, name) ? ctx.getArgument(name, String.class) : "cw";

        if (VicParticleDashUtil.isStringDash(dir)) {

            return defaultCw;

        }

        return "ccw".equals(dir) ? -defaultCw : defaultCw;

    }



    private static String readStringArg(

            CommandContext<CommandSourceStack> ctx, VicParticleDedicatedParamDef def)

            throws CommandSyntaxException {

        String value =

                switch (def.kind()) {

                    case TEXT -> VicParticleTextArgumentType.getText(ctx, def.name());

                    case FONT -> VicParticleFontArgumentType.getFont(ctx, def.name());

                    case MODEL_FILE -> VicParticleModelArgumentType.getModelFile(ctx, def.name());

                    case POINTCLOUD_FILE ->

                            VicParticlePointcloudArgumentType.getPointcloudFile(ctx, def.name());

                    case IMAGE_FILE -> VicParticleImageArgumentType.getImageFile(ctx, def.name());

                    case SEQUENCE_ID ->
                            VicParticleSequenceArgumentType.getSequenceId(ctx, def.name());

                    case STRING -> VicParticleDedicatedStringArgumentType.getString(ctx, def.name());

                    default -> ctx.getArgument(def.name(), String.class);

                };

        if (VicParticleDashUtil.isStringDash(value) && def.defaultString() != null) {

            return def.defaultString();

        }

        return value;

    }

}


