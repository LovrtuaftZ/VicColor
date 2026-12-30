// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** 只允许无需额外参数的粒子。{@code -} 使用默认的 {@code minecraft:end_rod}。 */
public final class VicParticleParticleArgumentType implements ArgumentType<ResourceLocation> {

    private static final VicParticleParticleArgumentType INSTANCE = new VicParticleParticleArgumentType();
    private static final SimpleCommandExceptionType NOT_SIMPLE =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.not_simple"));

    private VicParticleParticleArgumentType() {}

    public static VicParticleParticleArgumentType particle() {
        return INSTANCE;
    }

    public static ResourceLocation getParticle(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, ResourceLocation.class);
    }

    /** 在解析、执行和补全时都以本地粒子注册表为准。 */
    public static ResourceLocation requireSimple(ResourceLocation id) throws CommandSyntaxException {
        var type = BuiltInRegistries.PARTICLE_TYPE.get(id);
        if (type == null) {
            throw ParticleArgument.ERROR_UNKNOWN_PARTICLE.create(id);
        }
        if (!(type instanceof SimpleParticleType)) {
            throw NOT_SIMPLE.create();
        }
        return id;
    }

    @Override
    public ResourceLocation parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return VicParticleCommandDefaults.DEFAULT_PARTICLE_ID;
        }
        int start = reader.getCursor();
        ResourceLocation id = ResourceLocation.read(reader);
        try {
            return requireSimple(id);
        } catch (CommandSyntaxException invalid) {
            reader.setCursor(start);
            throw new CommandSyntaxException(
                    invalid.getType(), invalid.getRawMessage(), reader.getString(), start);
        }
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        if ("-".startsWith(remaining)) {
            builder.suggest("-");
        }
        return SharedSuggestionProvider.suggestResource(
                BuiltInRegistries.PARTICLE_TYPE.keySet().stream()
                        .filter(id -> BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof SimpleParticleType),
                builder);
    }

    @Override
    public Collection<String> getExamples() {
        return List.of(
                VicParticleCommandDefaults.DEFAULT_PARTICLE_ID.toString(), "minecraft:flame");
    }
}
