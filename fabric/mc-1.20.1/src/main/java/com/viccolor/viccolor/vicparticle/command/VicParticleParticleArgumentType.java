package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** P8 前缀 {@code particle}：{@code -} 为默认 {@code minecraft:end_rod}；Tab 与原版一致并置顶 end_rod。 */
public final class VicParticleParticleArgumentType implements ArgumentType<ResourceLocation> {

    private static final VicParticleParticleArgumentType INSTANCE = new VicParticleParticleArgumentType();

    private VicParticleParticleArgumentType() {}

    public static VicParticleParticleArgumentType particle() {
        return INSTANCE;
    }

    public static ResourceLocation getParticle(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, ResourceLocation.class);
    }

    @Override
    public ResourceLocation parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleCommandDefaults.DEFAULT_PARTICLE_ID;
        }
        return net.minecraft.commands.arguments.ResourceLocationArgument.id().parse(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        String defaultId = VicParticleCommandDefaults.DEFAULT_PARTICLE_ID.toString();
        if (defaultId.toLowerCase(Locale.ROOT).startsWith(remaining)) {
            builder.suggest(defaultId);
        }
        BuiltInRegistries.PARTICLE_TYPE
                .keySet()
                .forEach(
                        id -> {
                            String text = id.toString();
                            if (text.toLowerCase(Locale.ROOT).startsWith(remaining)
                                    && !text.equalsIgnoreCase(defaultId)) {
                                builder.suggest(text);
                            }
                        });
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() {
        return List.of(
                VicParticleCommandDefaults.DEFAULT_PARTICLE_ID.toString(), "minecraft:flame");
    }
}
