package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleConfigFileSuggestions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** 点云文件名（{@code config/viccolor/pointclouds/}，可带或不带 .ply/.xyz/.csv）。 */
public final class VicParticlePointcloudArgumentType implements ArgumentType<String> {

    private static final VicParticlePointcloudArgumentType INSTANCE = new VicParticlePointcloudArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.pointcloud_file_expected"));

    private VicParticlePointcloudArgumentType() {}

    public static VicParticlePointcloudArgumentType pointcloudFile() {
        return INSTANCE;
    }

    public static String getPointcloudFile(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        if (!reader.canRead()) {
            throw EMPTY.createWithContext(reader);
        }
        int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw EMPTY.createWithContext(reader);
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            CommandContext<S> context, SuggestionsBuilder builder) {
        List<String> files = new ArrayList<>();
        files.addAll(
                VicParticleConfigFileSuggestions.scanFileNames(
                        VicParticlePointcloudPaths.pointcloudsDirectory(), ".ply", ".xyz", ".csv"));
        files.addAll(
                VicParticleConfigFileSuggestions.scanFileNames(
                        VicParticlePointcloudPaths.legacyModelsDirectory(), ".ply", ".xyz", ".csv"));
        return VicParticleConfigFileSuggestions.suggestIds(builder, "cloud", files);
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("dragon", "my_cloud.ply");
    }
}
