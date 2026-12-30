// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import net.minecraft.commands.CommandSourceStack;
import com.viccolor.viccolor.vicparticle.command.VicParticleDashUtil;
import com.viccolor.viccolor.vicparticle.command.VicParticleOriginArgumentType;
import com.viccolor.viccolor.vicparticle.command.VicParticleParticleArgumentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** 从 Brigadier 上下文解析参数；自 {@code maxAge} 起未出现的项使用 {@link VicParticleCommandDefaults}。 */
public final class VicParticleCommandArgs {

  private VicParticleCommandArgs() {}

  public static boolean has(CommandContext<CommandSourceStack> ctx, String name) {
    for (ParsedCommandNode<CommandSourceStack> node : ctx.getNodes()) {
      if (node.getNode() instanceof ArgumentCommandNode<?, ?> arg
          && name.equals(arg.getName())) {
        return true;
      }
    }
    return false;
  }

  public static int maxAge(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "maxAge")) {
      return IntegerArgumentType.getInteger(ctx, "maxAge");
    }
    return VicParticleCommandDefaults.VANILLA_MAX_AGE;
  }

  public static double speedScale(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "speedScale")) {
      return DoubleArgumentType.getDouble(ctx, "speedScale");
    }
    return VicParticleCommandDefaults.SPEED_SCALE;
  }

  public static double sampleStart(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "sampleStart")) {
      return DoubleArgumentType.getDouble(ctx, "sampleStart");
    }
    return VicParticleCommandDefaults.SAMPLE_START;
  }

  public static double sampleEnd(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "sampleEnd")) {
      return DoubleArgumentType.getDouble(ctx, "sampleEnd");
    }
    return VicParticleCommandDefaults.SAMPLE_END;
  }

  public static int sampleRate(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "sampleRate")) {
      return IntegerArgumentType.getInteger(ctx, "sampleRate");
    }
    return VicParticleCommandDefaults.SAMPLE_RATE;
  }

  public static String formula(CommandContext<CommandSourceStack> ctx, String name, String defaultFormula)
      throws CommandSyntaxException {
    if (has(ctx, name)) {
      return com.viccolor.viccolor.kinetic.KineticFormulaArgumentType.getFormula(ctx, name);
    }
    return defaultFormula;
  }

  public static double optionalDouble(CommandContext<CommandSourceStack> ctx, String name) {
    if (has(ctx, name)) {
      return DoubleArgumentType.getDouble(ctx, name);
    }
    return VicParticleCommandDefaults.ZERO;
  }

  public static double wholeScale(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "wholeScale")) {
      return DoubleArgumentType.getDouble(ctx, "wholeScale");
    }
    return VicParticleCommandDefaults.WHOLE_SCALE;
  }

  public static ModelLocalVec3 modelLocalVec3(CommandContext<CommandSourceStack> ctx, String name)
      throws CommandSyntaxException {
    if (has(ctx, name)) {
      return ModelLocalVec3ArgumentType.getModelLocalVec3(ctx, name);
    }
    return ModelLocalVec3.allDefault();
  }

  public static String[] singleColorBundle(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "colorBundle")) {
      return VicParticleSingleColorBundleArgumentType.getBundle(ctx, "colorBundle");
    }
    return VicParticleCommandDefaults.singleColorBundle();
  }

  public static ShapeColorBundleParseResult shapeColorBundle(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "colorBundle")) {
      return VicParticleShapeColorBundleArgumentType.getBundle(ctx, "colorBundle");
    }
    return new ShapeColorBundleParseResult(VicParticleCommandDefaults.shapeColorBundle(), 0);
  }

  public static double glyphScale(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "glyphScale")) {
      return DoubleArgumentType.getDouble(ctx, "glyphScale");
    }
    return VicParticleCommandDefaults.GLYPH_SCALE;
  }

  public static int pixelStep(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "pixelStep")) {
      return IntegerArgumentType.getInteger(ctx, "pixelStep");
    }
    return VicParticleCommandDefaults.PIXEL_STEP;
  }

  public static double charSpacing(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "charSpacing")) {
      return DoubleArgumentType.getDouble(ctx, "charSpacing");
    }
    return VicParticleCommandDefaults.CHAR_SPACING;
  }

  public static double lineSpacing(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "lineSpacing")) {
      return DoubleArgumentType.getDouble(ctx, "lineSpacing");
    }
    return VicParticleCommandDefaults.LINE_SPACING;
  }

  public static double modelScale(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "modelScale")) {
      return DoubleArgumentType.getDouble(ctx, "modelScale");
    }
    return VicParticleCommandDefaults.MODEL_SCALE;
  }

  public static int modelPointStep(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "pointStep")) {
      return IntegerArgumentType.getInteger(ctx, "pointStep");
    }
    return VicParticleCommandDefaults.MODEL_POINT_STEP;
  }

  public static int modelMaxPoints(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "maxPoints")) {
      return IntegerArgumentType.getInteger(ctx, "maxPoints");
    }
    return VicParticleCommandDefaults.MODEL_MAX_POINTS;
  }

  public static double brightness(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "brightness")) {
      return DoubleArgumentType.getDouble(ctx, "brightness");
    }
    return VicParticleCommandDefaults.BRIGHTNESS;
  }

  public static int drawDuration(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "drawDuration")) {
      return IntegerArgumentType.getInteger(ctx, "drawDuration");
    }
    return VicParticleCommandDefaults.DRAW_DURATION;
  }

  public static double alphaThreshold(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "alphaThreshold")) {
      return DoubleArgumentType.getDouble(ctx, "alphaThreshold");
    }
    return VicParticleCommandDefaults.ALPHA_THRESHOLD;
  }

  public static int imageRowSpacing(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "rowSpacing")) {
      return IntegerArgumentType.getInteger(ctx, "rowSpacing");
    }
    return VicParticleCommandDefaults.IMAGE_ROW_SPACING;
  }

  public static int imageColSpacing(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "colSpacing")) {
      return IntegerArgumentType.getInteger(ctx, "colSpacing");
    }
    return VicParticleCommandDefaults.IMAGE_COL_SPACING;
  }

  public static VicParticleGroupTransform readGroupTransform(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    VicParticleGroupTransform t = new VicParticleGroupTransform();
    t.wholeScale = wholeScale(ctx);
    t.wholeOffsetX = optionalDouble(ctx, "wholeOffsetX");
    t.wholeOffsetY = optionalDouble(ctx, "wholeOffsetY");
    t.wholeOffsetZ = optionalDouble(ctx, "wholeOffsetZ");
    t.wholeVelX = optionalDouble(ctx, "wholeVelX");
    t.wholeVelY = optionalDouble(ctx, "wholeVelY");
    t.wholeVelZ = optionalDouble(ctx, "wholeVelZ");
    t.selfRotX = optionalDouble(ctx, "selfRotX");
    t.selfRotY = optionalDouble(ctx, "selfRotY");
    t.selfRotZ = optionalDouble(ctx, "selfRotZ");
    t.selfRotSpeedX = optionalDouble(ctx, "selfRotSpeedX");
    t.selfRotSpeedY = optionalDouble(ctx, "selfRotSpeedY");
    t.selfRotSpeedZ = optionalDouble(ctx, "selfRotSpeedZ");
    t.orbitRotX = optionalDouble(ctx, "orbitRotX");
    t.orbitRotY = optionalDouble(ctx, "orbitRotY");
    t.orbitRotZ = optionalDouble(ctx, "orbitRotZ");
    t.orbitRotSpeedX = optionalDouble(ctx, "orbitRotSpeedX");
    t.orbitRotSpeedY = optionalDouble(ctx, "orbitRotSpeedY");
    t.orbitRotSpeedZ = optionalDouble(ctx, "orbitRotSpeedZ");
    return t;
  }

  public static ModelLocalVec3 selfPivotSpec(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    return modelLocalVec3(ctx, "selfPivot");
  }

  public static ModelLocalVec3 orbitPivotSpec(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    return modelLocalVec3(ctx, "orbitPivot");
  }

  public static VicParticleTransformSpec readTransformSpec(
          CommandContext<CommandSourceStack> ctx, boolean includeSelfRotation)
      throws CommandSyntaxException {
    VicParticleGroupTransform t = readGroupTransform(ctx);
    return new VicParticleTransformSpec(
        includeSelfRotation ? selfPivotSpec(ctx) : ModelLocalVec3.allDefault(),
        includeSelfRotation ? t.selfRotX : 0d,
        includeSelfRotation ? t.selfRotY : 0d,
        includeSelfRotation ? t.selfRotZ : 0d,
        includeSelfRotation ? t.selfRotSpeedX : 0d,
        includeSelfRotation ? t.selfRotSpeedY : 0d,
        includeSelfRotation ? t.selfRotSpeedZ : 0d,
        orbitPivotSpec(ctx),
        t.orbitRotX,
        t.orbitRotY,
        t.orbitRotZ,
        t.orbitRotSpeedX,
        t.orbitRotSpeedY,
        t.orbitRotSpeedZ,
        t.wholeScale,
        t.wholeOffsetX,
        t.wholeOffsetY,
        t.wholeOffsetZ,
        t.wholeVelX,
        t.wholeVelY,
        t.wholeVelZ);
  }

  public static VicParticleSingleOrbitSpec readSingleOrbitSpec(
          CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
    return new VicParticleSingleOrbitSpec(
        orbitPivotSpec(ctx),
        optionalDouble(ctx, "orbitRotX"),
        optionalDouble(ctx, "orbitRotY"),
        optionalDouble(ctx, "orbitRotZ"),
        optionalDouble(ctx, "orbitRotSpeedX"),
        optionalDouble(ctx, "orbitRotSpeedY"),
        optionalDouble(ctx, "orbitRotSpeedZ"),
        optionalDouble(ctx, "wholeOffsetX"),
        optionalDouble(ctx, "wholeOffsetY"),
        optionalDouble(ctx, "wholeOffsetZ"),
        optionalDouble(ctx, "wholeVelX"),
        optionalDouble(ctx, "wholeVelY"),
        optionalDouble(ctx, "wholeVelZ"));
  }

  public static String wholeOffsetFormula(
          CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
    return formula(ctx, name, VicParticleCommandDefaults.FORMULA_DASH);
  }

  public static String selfRotFormula(CommandContext<CommandSourceStack> ctx, String name)
      throws CommandSyntaxException {
    return formula(ctx, name, VicParticleCommandDefaults.FORMULA_DASH);
  }

  /** P8 全局前缀 scale（缺省 1.0）。 */
  public static double prefixScale(CommandContext<CommandSourceStack> ctx) {
    if (has(ctx, "scale")) {
      double value = DoubleArgumentType.getDouble(ctx, "scale");
      if (VicParticleDashUtil.isDoubleDash(value)) {
        return VicParticleCommandDefaults.WHOLE_SCALE;
      }
      return value;
    }
    return VicParticleCommandDefaults.WHOLE_SCALE;
  }

  public static ResourceLocation resolvedParticle(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "particle")) {
      return VicParticleParticleArgumentType.getParticle(ctx, "particle");
    }
    return VicParticleCommandDefaults.DEFAULT_PARTICLE_ID;
  }

  public static Vec3 resolvedOrigin(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "origin")) {
      return VicParticleOriginArgumentType.getOrigin(ctx, "origin");
    }
    Vec3 pos = ctx.getSource().getPosition();
    return pos.add(0d, VicParticleCommandDefaults.DEFAULT_ORIGIN_OFFSET_Y, 0d);
  }

  /** 文本类 origin：缺省 / {@code -} 为执行者位置（等价 {@code ~ ~ ~}），整段文字几何中心对齐该点。 */
  public static Vec3 resolvedTextOrigin(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "origin")) {
      return VicParticleOriginArgumentType.getTextOrigin(ctx, "origin");
    }
    return ctx.getSource().getPosition();
  }

  public static String[] prefixSingleColor(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "color")) {
      return VicParticlePrefixSingleColorBundleArgumentType.getBundle(ctx, "color");
    }
    return VicParticleCommandDefaults.singleColorBundle();
  }

  public static ShapeColorBundleParseResult prefixShapeColor(CommandContext<CommandSourceStack> ctx)
      throws CommandSyntaxException {
    if (has(ctx, "color")) {
      return VicParticlePrefixShapeColorBundleArgumentType.getBundle(ctx, "color");
    }
    return new ShapeColorBundleParseResult(VicParticleCommandDefaults.shapeColorBundle(), 0);
  }
}
