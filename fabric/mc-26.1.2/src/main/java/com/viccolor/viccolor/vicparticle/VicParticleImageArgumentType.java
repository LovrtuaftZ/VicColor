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

/** 图像文件名（{@code config/viccolor/images/}，可带或不带扩展名）。 */
public final class VicParticleImageArgumentType implements ArgumentType<String> {

    private static final VicParticleImageArgumentType INSTANCE = new VicParticleImageArgumentType();
    private static final SimpleCommandExceptionType EMPTY =
            new SimpleCommandExceptionType(
                    Component.translatable("commands.viccolor.vicparticle.image_file_expected"));

    private VicParticleImageArgumentType() {}

    public static VicParticleImageArgumentType imageFile() {
        return INSTANCE;
    }

    public static String getImageFile(CommandContext<CommandSourceStack> ctx, String name) {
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
                "sprite.png",
                VicParticleConfigFileSuggestions.scanFileNames(
                        VicParticleImagePaths.imagesDirectory(),
                        ".png",
                        ".jpg",
                        ".jpeg",
                        ".gif",
                        ".bmp",
                        ".webp"));
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("logo", "banner.png");
    }
}
