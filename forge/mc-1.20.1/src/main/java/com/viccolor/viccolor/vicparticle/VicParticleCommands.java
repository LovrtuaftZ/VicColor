package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.viccolor.viccolor.VicColorMod;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

@Mod.EventBusSubscriber(modid = VicColorMod.MOD_ID)
public final class VicParticleCommands {

  private static final DynamicCommandExceptionType UNKNOWN_PARTICLE =
      new DynamicCommandExceptionType(id -> Component.literal("Unknown particle type: " + id));
  private static final SimpleCommandExceptionType NOT_SIMPLE =
      new SimpleCommandExceptionType(Component.translatable("commands.viccolor.vicparticle.not_simple"));

  private VicParticleCommands() {}

  @SubscribeEvent
  public static void register(RegisterCommandsEvent event) {
    var d = event.getDispatcher();
    LiteralArgumentBuilder<CommandSourceStack> root =
        Commands.literal("particlevic").requires(s -> s.hasPermission(2));
    com.viccolor.viccolor.vfx.FxCommands.attach(root);
    root.then(Commands.literal("clear").executes(VicParticleCommands::runClear));
    root.then(
        Commands.literal("preset")
            .then(Commands.literal("reload").executes(VicParticleCommands::runPresetReload)));
    root.then(buildSingleBranch());
    root.then(buildShapeBranch());
    root.then(buildTextBranch());
    root.then(buildPointcloudBranch());
    root.then(buildModelBranch());
    root.then(buildImageBranch());
    d.register(root);
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildSingleBranch() {
    return Commands.literal("single")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument("start", Vec3Argument.vec3())
                                .executes(VicParticleCommands::runSingle)
                                .then(
                                    VicParticleCommandTree.buildSingleOptionalTail(
                                        VicParticleCommands::runSingle)))));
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
                                        .executes(VicParticleCommands::runText)
                                        .then(
                                            VicParticleCommandTree.buildTextOptionalTail(
                                                VicParticleCommands::runText))))));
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
                                .then(
                                    Commands.argument(
                                            "maxAge",
                                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 600000))
                                        .executes(VicParticleCommands::runPointcloud)
                                        .then(
                                            VicParticleCommandTree.buildPointDisplayOptionalTail(
                                                VicParticleCommands::runPointcloud))))));
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildModelBranch() {
    return Commands.literal("model")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument("modelFile", VicParticleModelArgumentType.modelFile())
                                .then(
                                    Commands.argument(
                                            "maxAge",
                                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 600000))
                                        .executes(VicParticleCommands::runModel)
                                        .then(
                                            VicParticleCommandTree.buildPointDisplayOptionalTail(
                                                VicParticleCommands::runModel))))));
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildImageBranch() {
    return Commands.literal("image")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .then(
                            Commands.argument("imageFile", VicParticleImageArgumentType.imageFile())
                                .then(
                                    Commands.argument(
                                            "maxAge",
                                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 600000))
                                        .executes(VicParticleCommands::runImage)
                                        .then(
                                            VicParticleCommandTree.buildImageOptionalTail(
                                                VicParticleCommands::runImage))))));
  }

  private static LiteralArgumentBuilder<CommandSourceStack> buildShapeBranch() {
    return Commands.literal("shape")
        .then(
            Commands.argument("particle", ResourceLocationArgument.id())
                .then(
                    Commands.argument("origin", Vec3Argument.vec3())
                        .executes(VicParticleCommands::runShape)
                        .then(
                            VicParticleCommandTree.buildShapeOptionalTail(
                                VicParticleCommands::runShape))));
  }

  private static int runClear(CommandContext<CommandSourceStack> ctx) {
    com.viccolor.viccolor.vfx.FxServer.get(ctx.getSource().getServer()).clear();
    VicParticleNetworking.CHANNEL.send(
        PacketDistributor.ALL.noArg(), new VicParticleNetworkMessages.VicParticleClearPacket());
    ctx.getSource().sendSuccess(() -> Component.translatable("commands.viccolor.vicparticle.clear_ok"), true);
    return 1;
  }

  private static int runPresetReload(CommandContext<CommandSourceStack> ctx) {
    ParticlePresetManager manager = ParticlePresetManager.getInstance();
    manager.reloadAllPresets();
    int builtin = manager.getBuiltinCount();
    int custom = manager.getCustomCount();
    int total = builtin + custom;
    VicParticleNetworking.CHANNEL.send(
        PacketDistributor.ALL.noArg(),
        new VicParticleNetworkMessages.VicParticlePresetReloadPacket(manager.getAllPresets()));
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

    VicParticleNetworking.CHANNEL.send(
        PacketDistributor.ALL.noArg(),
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
            VicParticleCommandArgs.readSingleOrbitSpec(ctx)));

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

    VicParticleNetworking.CHANNEL.send(
        PacketDistributor.ALL.noArg(),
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
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ")));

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

    VicParticleNetworking.CHANNEL.send(
        PacketDistributor.ALL.noArg(),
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
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ")));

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
      VicParticleNetworking.CHANNEL.send(
          PacketDistributor.ALL.noArg(),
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
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ")));
    } else {
      VicParticleNetworking.CHANNEL.send(
          PacketDistributor.ALL.noArg(),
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
              VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ")));
    }
  }

  private static void sendImagePacket(
          CommandContext<CommandSourceStack> ctx,
          ResourceLocation id,
          Vec3 origin,
          String imageFile)
          throws CommandSyntaxException {
    VicParticleNetworking.CHANNEL.send(
        PacketDistributor.ALL.noArg(),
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
            VicParticleCommandArgs.selfRotFormula(ctx, "exprSelfRotZ")));
  }
}
