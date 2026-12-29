package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetCommandFactory;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetCommands;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetCategory;
import com.viccolor.viccolor.vicparticle.command.VicParticleGlobalPrefixBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleLegacyCommands;
import com.viccolor.viccolor.vicparticle.command.VicParticleSuggestions;
import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class VicParticleCommands {

  private static final DynamicCommandExceptionType UNKNOWN_PARTICLE =
      new DynamicCommandExceptionType(id -> Component.literal("Unknown particle type: " + id));
  private static final SimpleCommandExceptionType NOT_SIMPLE =
      new SimpleCommandExceptionType(Component.translatable("commands.viccolor.vicparticle.not_simple"));

  private VicParticleCommands() {}

  public static void register(CommandDispatcher<CommandSourceStack> d) {
    LiteralArgumentBuilder<CommandSourceStack> root =
        Commands.literal("particlevic").requires(s -> s.hasPermission(2));
    com.viccolor.viccolor.vfx.FxCommands.attach(root);
    root.then(Commands.literal("clear").executes(VicParticleCommands::runClear));
    root.then(
        Commands.literal("preset")
            .then(Commands.literal("reload").executes(VicParticleCommands::runPresetReload)));
    root.then(VicParticleLegacyCommands.buildRootDeprecatedSingleBranch());
    root.then(VicParticleLegacyCommands.buildRootDeprecatedShapeBranch());
    root.then(VicParticleLegacyCommands.buildLegacyBranch());
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.EXPLOSION,
            def -> ctx -> VicParticleAssetCommands.runShapeAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.TRAIL,
            def -> ctx -> VicParticleAssetCommands.runShapeAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.ORBIT,
            def -> ctx -> VicParticleAssetCommands.runShapeAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.PLANE,
            def -> ctx -> VicParticleAssetCommands.runShapeAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.CURVE,
            def -> ctx -> VicParticleAssetCommands.runShapeAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.EMITTER,
            def -> ctx -> VicParticleAssetCommands.runEmitter(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.MODEL,
            def -> ctx -> VicParticleAssetCommands.runPointDisplayAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.POINTCLOUD,
            def -> ctx -> VicParticleAssetCommands.runPointDisplayAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.IMAGE,
            def -> ctx -> VicParticleAssetCommands.runImageAsset(ctx, def)));
    root.then(
        VicParticleAssetCommandFactory.buildCategoryBranch(
            VicParticleAssetCategory.HUD,
            def -> ctx -> VicParticleAssetCommands.runHudAsset(ctx, def)));
    root.then(buildTextBranch());
    root.then(buildPointcloudBranch());
    root.then(buildModelBranch());
    root.then(buildImageBranch());
    root.then(buildEffectBranch());
    d.register(root);
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildEffectBranch() {
    return Commands.literal("effect")
        .then(
            VicParticleGlobalPrefixBuilder.attachEffect(
                Commands.argument("effect", VicParticleEffectArgumentType.effect()),
                VicParticleAssetCommands::runEffect));
  }

  public static int runSingleLegacy(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    return runSingle(ctx);
  }

  public static int runShapeLegacy(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    return runShape(ctx);
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildTextBranch() {
    return Commands.literal("text")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument("textContent", VicParticleTextArgumentType.text())
                                .then(
                                    Commands.argument("font", VicParticleFontArgumentType.font())
                                        .suggests(
                                                (ctx, builder) ->
                                                        VicParticleFontArgumentType.font()
                                                                .listSuggestions(ctx, builder))
                                        .executes(
                                            ctx -> {
                                              VicParticleAssetCommands.sendDeprecatedHint(
                                                  ctx, "hud text");
                                              return runText(ctx);
                                            })
                                        .then(
                                            VicParticleCommandTree.buildTextOptionalTail(
                                                ctx -> {
                                                  VicParticleAssetCommands.sendDeprecatedHint(
                                                      ctx, "hud text");
                                                  return runText(ctx);
                                                }))))));
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildPointcloudBranch() {
    return Commands.literal("pointcloud")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument(
                                    "pointcloudFile", VicParticlePointcloudArgumentType.pointcloudFile())
                                .suggests(
                                        (ctx, builder) ->
                                                VicParticlePointcloudArgumentType.pointcloudFile()
                                                        .listSuggestions(ctx, builder))
                                .then(
                                    Commands.argument(
                                            "maxAge",
                                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 600000))
                                        .executes(
                                            ctx -> {
                                              VicParticleAssetCommands.sendDeprecatedHint(
                                                  ctx, "pointcloud file");
                                              return runPointcloud(ctx);
                                            })
                                        .then(
                                            VicParticleCommandTree.buildPointDisplayOptionalTail(
                                                ctx -> {
                                                  VicParticleAssetCommands.sendDeprecatedHint(
                                                      ctx, "pointcloud file");
                                                  return runPointcloud(ctx);
                                                }))))));
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildModelBranch() {
    return Commands.literal("model")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument("modelFile", VicParticleModelArgumentType.modelFile())
                                .suggests(
                                        (ctx, builder) ->
                                                VicParticleModelArgumentType.modelFile()
                                                        .listSuggestions(ctx, builder))
                                .then(
                                    Commands.argument(
                                            "maxAge",
                                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 600000))
                                        .executes(
                                            ctx -> {
                                              VicParticleAssetCommands.sendDeprecatedHint(
                                                  ctx, "model static");
                                              return runModel(ctx);
                                            })
                                        .then(
                                            VicParticleCommandTree.buildPointDisplayOptionalTail(
                                                ctx -> {
                                                  VicParticleAssetCommands.sendDeprecatedHint(
                                                      ctx, "model static");
                                                  return runModel(ctx);
                                                }))))));
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildImageBranch() {
    return Commands.literal("image")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument("imageFile", VicParticleImageArgumentType.imageFile())
                                .suggests(
                                        (ctx, builder) ->
                                                VicParticleImageArgumentType.imageFile()
                                                        .listSuggestions(ctx, builder))
                                .then(
                                    Commands.argument(
                                            "maxAge",
                                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 600000))
                                        .executes(
                                            ctx -> {
                                              VicParticleAssetCommands.sendDeprecatedHint(
                                                  ctx, "image sprite");
                                              return runImage(ctx);
                                            })
                                        .then(
                                            VicParticleCommandTree.buildImageOptionalTail(
                                                ctx -> {
                                                  VicParticleAssetCommands.sendDeprecatedHint(
                                                      ctx, "image sprite");
                                                  return runImage(ctx);
                                                }))))));
  }

  private static int runClear(CommandContext<CommandSourceStack> ctx) {
    com.viccolor.viccolor.vfx.FxServer.get(ctx.getSource().getServer()).clear();
    broadcast(
        ctx,
        VicParticleNetworking.CLEAR,
        buf ->
            VicParticleNetworkMessages.VicParticleClearPacket.encode(
                new VicParticleNetworkMessages.VicParticleClearPacket(), buf));
    ctx.getSource().sendSuccess(() -> Component.translatable("commands.viccolor.vicparticle.clear_ok"), true);
    return 1;
  }

  private static int runPresetReload(CommandContext<CommandSourceStack> ctx) {
    ParticlePresetManager manager = ParticlePresetManager.getInstance();
    manager.reloadAllPresets();
    int builtin = manager.getBuiltinCount();
    int custom = manager.getCustomCount();
    int total = builtin + custom;
    broadcast(
        ctx,
        VicParticleNetworking.PRESET_RELOAD,
        buf ->
            VicParticleNetworkMessages.VicParticlePresetReloadPacket.encode(
                new VicParticleNetworkMessages.VicParticlePresetReloadPacket(manager.getAllPresets()),
                buf));
    ctx.getSource()
        .sendSystemMessage(
            Component.translatable(
                "commands.viccolor.vicparticle.preset_reload_ok", total, builtin, custom));
    return 1;
  }

  private static SimpleParticleType requireSimpleParticle(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    if (!BuiltInRegistries.PARTICLE_TYPE.containsKey(id)) {
      throw UNKNOWN_PARTICLE.create(id);
    }
    if (!(BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof SimpleParticleType simple)) {
      throw NOT_SIMPLE.create();
    }
    return simple;
  }

  private static int runSingle(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    Vec3 start = Vec3Argument.getVec3(ctx, "start");

    String[] color = VicParticleCommandArgs.singleColorBundle(ctx);

    VicParticleNetworkMessages.VicParticleSingleSpawnPacket packet =
        new VicParticleNetworkMessages.VicParticleSingleSpawnPacket(
            id,
            origin.x,
            origin.y,
            origin.z,
            start.x,
            start.y,
            start.z,
            VicParticleCommandArgs.maxAge(ctx),
            VicParticleCommandArgs.speedScale(ctx),
            VicParticleCommandArgs.formula(
                ctx, "exprCurrentX", VicParticleCommandDefaults.EXPR_CURRENT_X),
            VicParticleCommandArgs.formula(
                ctx, "exprCurrentY", VicParticleCommandDefaults.EXPR_CURRENT_Y),
            VicParticleCommandArgs.formula(
                ctx, "exprCurrentZ", VicParticleCommandDefaults.EXPR_CURRENT_Z),
            color[0],
            color[1],
            color[2],
            color[3],
            VicParticleCommandArgs.formula(
                ctx, "exprParticleScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.readSingleOrbitSpec(ctx));
    broadcast(
        ctx,
        VicParticleNetworking.SINGLE_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleSingleSpawnPacket.encode(packet, buf));

    ctx.getSource()
        .sendSuccess(
            () -> Component.translatable("commands.viccolor.vicparticle.single_ok", id), true);
    return 1;
  }

  private static int runShape(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    ShapeColorBundleParseResult colorBundle = VicParticleCommandArgs.shapeColorBundle(ctx);
    String[] color = colorBundle.channels();

    VicParticleNetworkMessages.VicParticleShapeSpawnPacket packet =
        new VicParticleNetworkMessages.VicParticleShapeSpawnPacket(
            id,
            origin.x,
            origin.y,
            origin.z,
            VicParticleCommandArgs.maxAge(ctx),
            VicParticleCommandArgs.speedScale(ctx),
            VicParticleCommandArgs.sampleStart(ctx),
            VicParticleCommandArgs.sampleEnd(ctx),
            VicParticleCommandArgs.sampleRate(ctx),
            VicParticleCommandArgs.formula(ctx, "exprShapeX", VicParticleCommandDefaults.EXPR_SHAPE_X),
            VicParticleCommandArgs.formula(ctx, "exprShapeY", VicParticleCommandDefaults.EXPR_SHAPE_Y),
            VicParticleCommandArgs.formula(ctx, "exprShapeZ", VicParticleCommandDefaults.EXPR_SHAPE_Z),
            color[0],
            color[1],
            color[2],
            color[3],
            color[4],
            color[5],
            color[6],
            color[7],
            colorBundle.drawDuration(),
            0,
            VicParticleCommandArgs.formula(
                ctx, "exprSpatialScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.formula(
                ctx, "exprGlobalScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.readTransformSpec(ctx, true),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetX"),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetY"),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetZ"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotX"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotY"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ"));
    broadcast(
        ctx,
        VicParticleNetworking.SHAPE_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleShapeSpawnPacket.encode(packet, buf));

    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.shape_ok",
                    id,
                    VicParticleCommandArgs.sampleRate(ctx)),
            true);
    return 1;
  }

  private static int runText(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String textContent = VicParticleTextArgumentType.getText(ctx, "textContent");
    String font = VicParticleFontArgumentType.getFont(ctx, "font");
    ShapeColorBundleParseResult colorBundle = VicParticleCommandArgs.shapeColorBundle(ctx);
    String[] color = colorBundle.channels();

    VicParticleNetworkMessages.VicParticleTextSpawnPacket packet =
        new VicParticleNetworkMessages.VicParticleTextSpawnPacket(
            id,
            origin.x,
            origin.y,
            origin.z,
            textContent,
            font,
            VicParticleCommandArgs.maxAge(ctx),
            VicParticleCommandArgs.speedScale(ctx),
            VicParticleCommandArgs.glyphScale(ctx),
            VicParticleCommandArgs.pixelStep(ctx),
            VicParticleCommandArgs.charSpacing(ctx),
            VicParticleCommandArgs.lineSpacing(ctx),
            color[0],
            color[1],
            color[2],
            color[3],
            color[4],
            color[5],
            color[6],
            color[7],
            colorBundle.drawDuration(),
            VicParticleCommandArgs.formula(
                ctx, "exprSpatialScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.formula(
                ctx, "exprGlobalScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.readTransformSpec(ctx, true),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetX"),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetY"),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetZ"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotX"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotY"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ"),
            0d,
            0d,
            null);
    broadcast(
        ctx,
        VicParticleNetworking.TEXT_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleTextSpawnPacket.encode(packet, buf));

    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.text_ok", id, textContent),
            true);
    return 1;
  }

  private static int runPointcloud(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String pointcloudFile = VicParticlePointcloudArgumentType.getPointcloudFile(ctx, "pointcloudFile");
    sendPointDisplayPacket(ctx, id, origin, pointcloudFile, true);
    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.pointcloud_ok",
                    id,
                    pointcloudFile,
                    VicParticleCommandArgs.modelScale(ctx)),
            true);
    return 1;
  }

  private static int runModel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String modelFile = VicParticleModelArgumentType.getModelFile(ctx, "modelFile");
    sendPointDisplayPacket(ctx, id, origin, modelFile, false);
    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.model_ok",
                    id,
                    modelFile,
                    VicParticleCommandArgs.modelScale(ctx)),
            true);
    return 1;
  }

  private static int runImage(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = ResourceLocationArgument.getId(ctx, "particle");
    requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String imageFile = VicParticleImageArgumentType.getImageFile(ctx, "imageFile");
    sendImagePacket(ctx, id, origin, imageFile);
    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.image_ok",
                    id,
                    imageFile,
                    VicParticleCommandArgs.modelScale(ctx)),
            true);
    return 1;
  }

  private static void sendPointDisplayPacket(
          CommandContext<CommandSourceStack> ctx,
          ResourceLocation id,
          Vec3 origin,
          String dataFile,
          boolean pointcloud)
          throws CommandSyntaxException {
    if (pointcloud) {
      VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket packet =
          new VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket(
              id,
              origin.x,
              origin.y,
              origin.z,
              dataFile,
              VicParticleCommandArgs.maxAge(ctx),
              VicParticleCommandArgs.speedScale(ctx),
              VicParticleCommandArgs.modelScale(ctx),
              VicParticleCommandArgs.modelPointStep(ctx),
              VicParticleCommandArgs.modelMaxPoints(ctx),
              VicParticleCommandArgs.drawDuration(ctx),
              VicParticleCommandArgs.brightness(ctx),
              VicParticleCommandArgs.formula(
                  ctx, "exprSpatialScale", VicParticleCommandDefaults.FORMULA_DASH),
              VicParticleCommandArgs.formula(
                  ctx, "exprGlobalScale", VicParticleCommandDefaults.FORMULA_DASH),
              VicParticleCommandArgs.readTransformSpec(ctx, true),
              VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetX"),
              VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetY"),
              VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetZ"),
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotX"),
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotY"),
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ"));
      broadcast(
          ctx,
          VicParticleNetworking.POINTCLOUD_SPAWN,
          buf -> VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket.encode(packet, buf));
    } else {
      VicParticleNetworkMessages.VicParticleModelSpawnPacket packet =
          new VicParticleNetworkMessages.VicParticleModelSpawnPacket(
              id,
              origin.x,
              origin.y,
              origin.z,
              dataFile,
              VicParticleCommandArgs.maxAge(ctx),
              VicParticleCommandArgs.speedScale(ctx),
              VicParticleCommandArgs.modelScale(ctx),
              VicParticleCommandArgs.modelPointStep(ctx),
              VicParticleCommandArgs.modelMaxPoints(ctx),
              VicParticleCommandArgs.drawDuration(ctx),
              VicParticleCommandArgs.brightness(ctx),
              VicParticleCommandArgs.formula(
                  ctx, "exprSpatialScale", VicParticleCommandDefaults.FORMULA_DASH),
              VicParticleCommandArgs.formula(
                  ctx, "exprGlobalScale", VicParticleCommandDefaults.FORMULA_DASH),
              VicParticleCommandArgs.readTransformSpec(ctx, true),
              VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetX"),
              VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetY"),
              VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetZ"),
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotX"),
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotY"),
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ"));
      broadcast(
          ctx,
          VicParticleNetworking.MODEL_SPAWN,
          buf -> VicParticleNetworkMessages.VicParticleModelSpawnPacket.encode(packet, buf));
    }
  }

  private static void sendImagePacket(
          CommandContext<CommandSourceStack> ctx,
          ResourceLocation id,
          Vec3 origin,
          String imageFile)
          throws CommandSyntaxException {
    VicParticleNetworkMessages.VicParticleImageSpawnPacket packet =
        new VicParticleNetworkMessages.VicParticleImageSpawnPacket(
            id,
            origin.x,
            origin.y,
            origin.z,
            imageFile,
            VicParticleCommandArgs.maxAge(ctx),
            VicParticleCommandArgs.speedScale(ctx),
            VicParticleCommandArgs.modelScale(ctx),
            VicParticleCommandArgs.modelPointStep(ctx),
            VicParticleCommandArgs.modelMaxPoints(ctx),
            VicParticleCommandArgs.drawDuration(ctx),
            VicParticleCommandArgs.brightness(ctx),
            VicParticleCommandArgs.alphaThreshold(ctx),
            VicParticleCommandArgs.imageRowSpacing(ctx),
            VicParticleCommandArgs.imageColSpacing(ctx),
            VicParticleCommandArgs.formula(
                ctx, "exprSpatialScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.formula(
                ctx, "exprGlobalScale", VicParticleCommandDefaults.FORMULA_DASH),
            VicParticleCommandArgs.readTransformSpec(ctx, true),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetX"),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetY"),
            VicParticleCommandArgs.wholeOffsetFormula(ctx, "exprWholeOffsetZ"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotX"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotY"),
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ"));
    broadcast(
        ctx,
        VicParticleNetworking.IMAGE_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleImageSpawnPacket.encode(packet, buf));
  }

  private static void broadcast(
      CommandContext<CommandSourceStack> ctx, int type, Consumer<FriendlyByteBuf> encoder) {
    FriendlyByteBuf payload = new FriendlyByteBuf(Unpooled.buffer());
    encoder.accept(payload);
    ServerPlayer player = ctx.getSource().getPlayer();
    if (player != null) {
      VicParticleNetworking.sendToAllPlayers(player, type, payload);
    } else {
      VicParticleNetworking.sendToAllPlayers(ctx.getSource().getServer(), type, payload);
    }
  }
}
