// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.vfx.FxCommands;
import com.viccolor.viccolor.vfx.FxServer;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetCommandFactory;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetCommands;
import com.viccolor.viccolor.vicparticle.command.VicParticleAuthorCommands;
import com.viccolor.viccolor.vicparticle.command.VicParticleAssetCategory;
import com.viccolor.viccolor.vicparticle.command.VicParticleGlobalPrefixBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleLegacyCommands;
import com.viccolor.viccolor.vicparticle.command.VicParticleParticleArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleSuggestions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class VicParticleCommands {

  private VicParticleCommands() {}

  public static void register(CommandDispatcher<CommandSourceStack> d) {
    LiteralArgumentBuilder<CommandSourceStack> root =
        Commands.literal("particlevic").requires(s -> s.hasPermission(2));
    root.then(Commands.literal("clear").executes(VicParticleCommands::runClear));
    FxCommands.attach(root);
    root.then(VicParticleAuthorCommands.buildHelp());
    root.then(
        Commands.literal("preset")
            .then(VicParticleAuthorCommands.buildPlay(d))
            .then(Commands.literal("reload").executes(VicParticleCommands::runPresetReload)));
    root.then(VicParticleLegacyCommands.buildRootDeprecatedSingleBranch());
    root.then(VicParticleLegacyCommands.buildRootDeprecatedShapeBranch());
    root.then(VicParticleLegacyCommands.buildLegacyBranch().then(buildTextBranch()));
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
            Commands.argument("particle", VicParticleParticleArgumentType.particle())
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
            Commands.argument("particle", VicParticleParticleArgumentType.particle())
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
            Commands.argument("particle", VicParticleParticleArgumentType.particle())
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
            Commands.argument("particle", VicParticleParticleArgumentType.particle())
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
    FxServer.get(ctx.getSource().getServer()).clear();
    VicParticleDispatch.broadcast(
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
    VicParticleDispatch.reloadPresets(ctx.getSource().getServer());
    ctx.getSource()
        .sendSystemMessage(
            Component.translatable(
                "commands.viccolor.vicparticle.preset_reload_ok", total, builtin, custom));
    return 1;
  }

  private static ResourceLocation requireSimpleParticle(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    return VicParticleParticleArgumentType.requireSimple(
        VicParticleParticleArgumentType.getParticle(ctx, "particle"));
  }

  private static int runSingle(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = requireSimpleParticle(ctx);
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
    VicParticleDispatch.broadcast(
        ctx,
        VicParticleNetworking.SINGLE_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleSingleSpawnPacket.encode(packet, buf));

    ctx.getSource()
        .sendSuccess(
            () -> Component.translatable("commands.viccolor.vicparticle.single_ok", id.toString()), true);
    return 1;
  }

  private static int runShape(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = requireSimpleParticle(ctx);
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
    VicParticleDispatch.broadcast(
        ctx,
        VicParticleNetworking.SHAPE_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleShapeSpawnPacket.encode(packet, buf));

    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.shape_ok",
                    id.toString(),
                    VicParticleCommandArgs.sampleRate(ctx)),
            true);
    return 1;
  }

  private static int runText(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = requireSimpleParticle(ctx);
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
    VicParticleDispatch.broadcast(
        ctx,
        VicParticleNetworking.TEXT_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleTextSpawnPacket.encode(packet, buf));

    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.text_ok", id.toString(), textContent),
            true);
    return 1;
  }

  private static int runPointcloud(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String pointcloudFile = VicParticlePointcloudArgumentType.getPointcloudFile(ctx, "pointcloudFile");
    sendPointDisplayPacket(ctx, id, origin, pointcloudFile, true);
    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.pointcloud_ok",
                    id.toString(),
                    pointcloudFile,
                    VicParticleCommandArgs.modelScale(ctx)),
            true);
    return 1;
  }

  private static int runModel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String modelFile = VicParticleModelArgumentType.getModelFile(ctx, "modelFile");
    sendPointDisplayPacket(ctx, id, origin, modelFile, false);
    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.model_ok",
                    id.toString(),
                    modelFile,
                    VicParticleCommandArgs.modelScale(ctx)),
            true);
    return 1;
  }

  private static int runImage(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    ResourceLocation id = requireSimpleParticle(ctx);
    Vec3 origin = Vec3Argument.getVec3(ctx, "origin");
    String imageFile = VicParticleImageArgumentType.getImageFile(ctx, "imageFile");
    sendImagePacket(ctx, id, origin, imageFile);
    ctx.getSource()
        .sendSuccess(
            () ->
                Component.translatable(
                    "commands.viccolor.vicparticle.image_ok",
                    id.toString(),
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
      VicParticleDispatch.broadcast(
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
      VicParticleDispatch.broadcast(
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
    VicParticleDispatch.broadcast(
        ctx,
        VicParticleNetworking.IMAGE_SPAWN,
        buf -> VicParticleNetworkMessages.VicParticleImageSpawnPacket.encode(packet, buf));
  }
}
