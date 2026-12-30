// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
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
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** P8 前缀 {@code origin}：{@code -} 为默认（执行者上方 1 格）。 */
public final class VicParticleOriginArgumentType implements ArgumentType<Coordinates> {

    private static final VicParticleOriginArgumentType INSTANCE = new VicParticleOriginArgumentType();
    private static final DashCoordinates DASH = new DashCoordinates();

    private VicParticleOriginArgumentType() {}

    public static VicParticleOriginArgumentType origin() {
        return INSTANCE;
    }

    public static Vec3 getOrigin(CommandContext<CommandSourceStack> ctx, String name) {
        return getCoordinates(ctx, name).getPosition(ctx.getSource());
    }

    /** 文本类：{@code -} 与省略 origin 均等价于 {@code ~ ~ ~}（执行者位置，非 {@code ~ ~1 ~}）。 */
    public static Vec3 getTextOrigin(CommandContext<CommandSourceStack> ctx, String name) {
        Coordinates coords = getCoordinates(ctx, name);
        if (coords == DASH) {
            return ctx.getSource().getPosition();
        }
        return coords.getPosition(ctx.getSource());
    }

    public static Coordinates getCoordinates(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, Coordinates.class);
    }

    @Override
    public Coordinates parse(StringReader reader) throws CommandSyntaxException {
        if (VicParticleDashUtil.tryConsumeDash(reader)) {
            return DASH;
        }
        return Vec3Argument.vec3().parse(reader);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        return VicParticleSuggestionUtil.withDefaultFirst(
                builder, "-", "~ ~1 ~", "~ ~ ~", "^ ^ ^", "0 0 0");
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("-", "~ ~1 ~", "~ ~ ~");
    }

    private static final class DashCoordinates implements Coordinates {
        @Override
        public Vec3 getPosition(CommandSourceStack source) {
            Vec3 pos = source.getPosition();
            return pos.add(0d, VicParticleCommandDefaults.DEFAULT_ORIGIN_OFFSET_Y, 0d);
        }

        @Override
        public Vec2 getRotation(CommandSourceStack source) {
            return source.getRotation();
        }

        @Override
        public boolean isXRelative() {
            return true;
        }

        @Override
        public boolean isYRelative() {
            return true;
        }

        @Override
        public boolean isZRelative() {
            return true;
        }
    }
}
