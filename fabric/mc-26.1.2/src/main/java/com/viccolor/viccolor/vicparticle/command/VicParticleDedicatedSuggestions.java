// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleSequenceArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacingEntityArgumentType;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;

/** 专用参数使用对应类型的补全，数值示例来自当前样式的参数定义。 */
public final class VicParticleDedicatedSuggestions {

    public static SuggestionProvider<CommandSourceStack> forParam(VicParticleDedicatedParamDef param) {
        return (ctx, builder) -> suggestParam(ctx, param, builder);
    }

    private VicParticleDedicatedSuggestions() {}

    private static CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestParam(
            CommandContext<CommandSourceStack> ctx,
            VicParticleDedicatedParamDef param,
            SuggestionsBuilder builder) {
        if (!param.required()) {
            String remaining = builder.getRemainingLowerCase();
            if ("-".startsWith(remaining)) {
                builder.suggest("-");
            }
        }
        return switch (param.kind()) {
            case PLANE -> VicParticlePlaneArgumentType.plane().listSuggestions(ctx, builder);
            case AXIS -> VicParticleAxisArgumentType.axis().listSuggestions(ctx, builder);
            case SPIN_DIRECTION ->
                    VicParticleSpinDirectionArgumentType.spinDirection().listSuggestions(ctx, builder);
            case LOCAL_VEC3 -> ModelLocalVec3ArgumentType.modelLocalVec3().listSuggestions(ctx, builder);
            case TEXT -> VicParticleTextArgumentType.text().listSuggestions(ctx, builder);
            case FONT -> VicParticleFontArgumentType.font().listSuggestions(ctx, builder);
            case MODEL_FILE -> VicParticleModelArgumentType.modelFile().listSuggestions(ctx, builder);
            case POINTCLOUD_FILE ->
                    VicParticlePointcloudArgumentType.pointcloudFile().listSuggestions(ctx, builder);
            case IMAGE_FILE -> VicParticleImageArgumentType.imageFile().listSuggestions(ctx, builder);
            case SEQUENCE_ID ->
                    VicParticleSequenceArgumentType.sequenceId().listSuggestions(ctx, builder);
            case STRING -> VicParticleDedicatedStringArgumentType.stringParam().listSuggestions(ctx, builder);
            case FACING_ENTITY ->
                    VicParticleTextFacingEntityArgumentType.facingEntity().listSuggestions(ctx, builder);
            case DOUBLE, INTEGER -> VicParticleSuggestionUtil.withDefaultFirst(
                    builder, param.defaultSuggestion(), param.examples());
        };
    }
}
