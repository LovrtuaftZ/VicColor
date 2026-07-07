package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleConfigFileSuggestions;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** 网格模型文件名（{@code config/viccolor/models/}，可带或不带 .obj 扩展名）。 */
public final class VicParticleModelArgumentType implements ArgumentType<String> {

    private static final VicParticleModelArgumentType INSTANCE = new VicParticleModelArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.model_file_expected"));

    private VicParticleModelArgumentType() {}

    public static VicParticleModelArgumentType modelFile() {
        return INSTANCE;
    }

    public static String getModelFile(CommandContext<CommandSourceStack> ctx, String name) {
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
        return VicParticleConfigFileSuggestions.suggestIds(
                builder,
                "dragon",
                VicParticleConfigFileSuggestions.scanFileNames(
                        VicParticleModelPaths.modelsDirectory(), ".obj", ".fbx"));
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("dragon", "my_model.obj");
    }
}
