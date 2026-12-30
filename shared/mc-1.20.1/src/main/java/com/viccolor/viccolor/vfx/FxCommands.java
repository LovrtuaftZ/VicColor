// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static com.viccolor.viccolor.vfx.FxText.link;
import static com.viccolor.viccolor.vfx.FxText.msg;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** The parent /particlevic provides LEVEL_GAMEMASTERS for every branch here. */
public final class FxCommands {
    private FxCommands() {}

    public static void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("play").then(Commands.argument("fx", ResourceLocationArgument.id())
                .suggests(FxSuggestions::names).executes(FxCommands::execute).then(options(null))
                .then(Commands.literal("at").then(Commands.argument("pos", Vec3Argument.vec3())
                        .executes(FxCommands::execute).then(options(null))))));
        var shows = Commands.literal("show").executes(ctx -> {
            showHelp(ctx.getSource());
            return FxShow.values().length;
        });
        for (FxShow show : FxShow.values()) {
            shows.then(Commands.literal(show.id()).executes(ctx -> playShow(ctx, show)).then(showOptions(show))
                    .then(Commands.literal("at").then(Commands.argument("pos", Vec3Argument.vec3())
                            .executes(ctx -> playShow(ctx, show)).then(showOptions(show)))));
        }
        root.then(shows);
        for (FxRequest.Action action : FxRequest.Action.values()) {
            root.then(Commands.literal(action.name().toLowerCase(Locale.ROOT)).then(options(action)));
        }
        root.then(Commands.literal("list").executes(ctx -> {
            var src = ctx.getSource();
            var entries = FxServer.get(src.getServer()).list(src);
            src.sendSystemMessage(msg("list", entries.size()));
            for (var e : entries) {
                String control = e.paused() ? "resume" : "pause";
                src.sendSystemMessage(Component.literal("#" + e.id() + "  " + e.name() + "  " + e.tag()
                        + "  " + e.age() + "/" + e.duration() + "t   ")
                        .append(link(control, "/particlevic " + control + " id=" + e.id()))
                        .append("   ").append(link("stop", "/particlevic stop id=" + e.id())));
            }
            return entries.size();
        }));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> showOptions(FxShow show) {
        return Commands.argument("parameters", StringArgumentType.greedyString())
                .suggests((ctx, builder) -> {
                    String value = "tag=" + show.defaultTag();
                    if (value.startsWith(builder.getRemaining())) builder.suggest(value, msg("param.tag"));
                    return builder.buildFuture();
                }).executes(ctx -> playShow(ctx,show));
    }

    private static int playShow(CommandContext<CommandSourceStack> ctx, FxShow show) throws CommandSyntaxException {
        var src = ctx.getSource();
        var values = tokens(ctx);
        try {
            String tag = FxRequest.showTag(show, values);
            boolean positioned = has(ctx, "pos");
            float yaw = positioned ? 0 : net.minecraft.util.Mth.wrapDegrees(src.getRotation().y);
            Vec3 origin = positioned ? Vec3Argument.getVec3(ctx, "pos") : show.front(src.getPosition(), yaw);
            var stage = show.arrange(FxLibrary.local(), origin, yaw, tag);
            var entry = FxServer.get(src.getServer()).start(src, stage, true);
            String target = " tag=" + FxOptions.quote(tag);
            src.sendSuccess(() -> msg("show.started", msg("show." + show.id()), stage.size(), tag, entry.viewers())
                    .append("  ").append(link("pause", "/particlevic pause" + target))
                    .append("  ").append(link("stop", "/particlevic stop" + target)), false);
            if (entry.skipped() > 0) src.sendSystemMessage(msg("skipped", entry.skipped()));
            return stage.size();
        } catch (FxError error) { throw syntax(ctx, values.locate(error)); }
    }

    private static void showHelp(CommandSourceStack source) {
        source.sendSystemMessage(msg("show.help"));
        for (FxShow show : FxShow.values()) {
            String command = "/particlevic show " + show.id();
            source.sendSystemMessage(msg("show." + show.id()).withStyle(ChatFormatting.GOLD)
                    .append("  ").append(link(command, command)));
        }
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> options(FxRequest.Action action) {
        return Commands.argument("parameters", StringArgumentType.greedyString())
                .suggests((ctx, builder) -> FxSuggestions.options(ctx, builder, action))
                .executes(ctx -> action == null ? execute(ctx) : control(ctx, action));
    }

    static boolean has(CommandContext<CommandSourceStack> ctx, String name) { return range(ctx, name) != null; }

    private static StringRange range(CommandContext<CommandSourceStack> ctx, String name) {
        for (var node : ctx.getNodes()) if (node.getNode().getName().equals(name)) return node.getRange();
        return null;
    }

    static String name(CommandContext<CommandSourceStack> ctx) {
        StringRange range = range(ctx, "fx");
        if (range == null) throw new FxError("play", "value");
        return range.get(ctx.getInput());
    }

    static FxRequest read(CommandContext<CommandSourceStack> ctx, Supplier<FxLibrary> library)
            throws CommandSyntaxException {
        FxOptions tokens = tokens(ctx);
        try {
            String name = name(ctx);
            if (FxTemplate.named(name) == null && name.indexOf(':') < 0) throw new FxError(name, "template", name);
            return FxRequest.play(name, tokens, library);
        } catch (FxError error) { throw syntax(ctx, tokens.locate(error)); }
    }

    private static int execute(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        FxRequest request = read(ctx, FxLibrary::local);
        CommandSourceStack src = ctx.getSource();
        boolean positioned = has(ctx, "pos");
        Vec3 anchor = positioned ? Vec3Argument.getVec3(ctx, "pos") : src.getPosition().add(0, 1, 0);
        try {
            // A local-coordinate shot of an authored stage faces the creator. An explicit
            // world anchor, including ~ offsets, keeps the project's original world axes.
            var server = FxServer.get(src.getServer());
            boolean relativeStage = positioned && range(ctx, "pos").get(ctx.getInput()).startsWith("^")
                    && FxLibrary.front(request.project()) != null;
            FxServer.Started entry = relativeStage
                    ? server.start(src, java.util.List.of(new FxShow.Placement(request,anchor,
                            net.minecraft.util.Mth.wrapDegrees(src.getRotation().y))), true)
                    : server.start(src, request, anchor, positioned);
            src.sendSuccess(() -> msg("started", entry.id(), name(ctx), request.project().duration(), entry.viewers())
                    .append("  ").append(link("stop", "/particlevic stop id=" + entry.id())), false);
            if (entry.skipped() > 0) src.sendSystemMessage(msg("skipped", entry.skipped()));
            return entry.id();
        } catch (FxError error) { throw syntax(ctx, tokens(ctx).locate(error)); }
    }

    private static int control(CommandContext<CommandSourceStack> ctx, FxRequest.Action action)
            throws CommandSyntaxException {
        FxOptions tokens = tokens(ctx);
        try {
            var request = FxRequest.control(action, tokens);
            var src = ctx.getSource();
            int count = FxServer.get(src.getServer()).control(src, request);
            src.sendSuccess(() -> msg("controlled", msg("action." + action.name().toLowerCase(Locale.ROOT)), count), false);
            return count;
        } catch (FxError error) { throw syntax(ctx, tokens.locate(error)); }
    }

    private static FxOptions tokens(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        try {
            return FxOptions.read(has(ctx, "parameters") ? StringArgumentType.getString(ctx, "parameters") : "");
        } catch (FxError error) { throw syntax(ctx, error); }
    }

    private static CommandSyntaxException syntax(CommandContext<CommandSourceStack> ctx, FxError error) {
        String input = ctx.getInput();
        StringRange options = range(ctx, "parameters");
        StringRange fallback = range(ctx, "fx");
        int from = fallback != null ? fallback.getStart() : ctx.getRange().getStart();
        int to = fallback != null ? fallback.getEnd() : ctx.getRange().getEnd();
        if (options != null && error.start() >= 0) {
            from = Math.min(input.length(), options.getStart() + error.start());
            to = Math.min(input.length(), options.getStart() + error.end());
        }
        String corrected = error.code().equals("typo") && error.start() >= 0
                ? input.substring(0, from) + error.details().get(0) + input.substring(to) : input;
        String command = corrected.startsWith("/") ? corrected : "/" + corrected;
        // Runtime syntax exceptions reach the client as raw messages, without Brigadier's parse cursor.
        var message = FxText.error(error).append("  ")
                .append(Component.literal(input.substring(from, Math.min(from + 128, to)))
                        .withStyle(ChatFormatting.RED, ChatFormatting.UNDERLINE))
                .withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command)));
        StringReader reader = new StringReader(input);
        reader.setCursor(from);
        return new SimpleCommandExceptionType(message).createWithContext(reader);
    }

    public static void overview(CommandSourceStack source) {
        var types = Component.empty();
        for (FxTemplate t : FxTemplate.values()) types.append(link(t.id(), "/particlevic help " + t.id())).append("  ");
        source.sendSystemMessage(msg("help", types));
        source.sendSystemMessage(msg("show.intro", link("/particlevic show", "/particlevic show")));
        source.sendSystemMessage(msg("controls", link("/particlevic list", "/particlevic list")));
        source.sendSystemMessage(msg("examples", link("studio:morpho", "/particlevic play studio:morpho at ^ ^4 ^10 tag=opening"))
                .append("  ").append(link("/vicpreview", "/vicpreview")));
    }

    public static void templateHelp(CommandSourceStack source, FxTemplate type) {
        String shortest = "/particlevic play " + type.id();
        source.sendSystemMessage(msg("type." + type.id()).withStyle(ChatFormatting.GOLD)
                .append("  ").append(link(shortest, shortest)));
        source.sendSystemMessage(link(type.example(), type.example()));
        source.sendSystemMessage(msg("preview", link("/vicpreview " + type.id(), "/vicpreview " + type.id())));
        var params = Component.empty();
        for (FxParam p : type.fields().values()) {
            String sample = shortest + (type == FxTemplate.RIFT ? " at ^ ^1.6 ^6" : "");
            if (p.key().equals("direction")) sample += " reveal=1s";
            if (p.key().equals("tail")) sample += " streak=6t";
            if (FxFormation.OPTIONS.contains(p.key()) && type != FxTemplate.TRAIL) {
                if (type == FxTemplate.RIFT) sample += " veil=0";
                if (!p.key().equals("copies")) sample += " copies=3";
            }
            params.append(link(p.key() + "=" + p.initial(), sample + " " + p.key() + "=" + p.initial())).append("  ");
        }
        source.sendSystemMessage(params);
        source.sendSystemMessage(link("at", shortest + " at ^ ^1.6 ^6").append("  ").append(msg("at")));
        source.sendSystemMessage(msg("units"));
    }
}
