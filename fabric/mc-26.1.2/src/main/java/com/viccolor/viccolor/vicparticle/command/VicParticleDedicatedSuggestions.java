package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3ArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleFontArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleImageArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleModelArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticlePointcloudArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextArgumentType;
import com.viccolor.viccolor.vicparticle.VicParticleTextFacingEntityArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;

/** 专用参数 Tab 补全（优先 ArgumentType.listSuggestions，默认值置顶）。 */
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
            case STRING -> VicParticleDedicatedStringArgumentType.stringParam().listSuggestions(ctx, builder);
            case FACING_ENTITY ->
                    VicParticleTextFacingEntityArgumentType.facingEntity().listSuggestions(ctx, builder);
            case DOUBLE ->
                    param.required()
                            ? DoubleArgumentType.doubleArg(-1_000_000d, 1_000_000d).listSuggestions(ctx, builder)
                            : suggestExamples(param, builder);
            default -> suggestExamples(param, builder);
        };
    }

    private static CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestExamples(
            VicParticleDedicatedParamDef param, SuggestionsBuilder builder) {
        if (!param.required()) {
            String remaining = builder.getRemainingLowerCase();
            if ("-".startsWith(remaining)) {
                builder.suggest("-");
            }
        }
        String defaultFirst = param.defaultSuggestion();
        List<String> rest = new ArrayList<>(param.examples());
        rest.remove(defaultFirst);
        return VicParticleSuggestionUtil.withDefaultFirst(builder, defaultFirst, rest);
    }
}
