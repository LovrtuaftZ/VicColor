// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.viccolor.viccolor.kinetic.KineticFormulaArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** 为 {@code maxAge} 及之后的参数链挂载可在任意前缀结束的 {@code executes}。 */
public final class VicParticleCommandTree {

  private VicParticleCommandTree() {}

  public static ArgumentBuilder<CommandSourceStack, ?> buildSingleOptionalTail(
          Command<CommandSourceStack> execute) {
    ArgumentBuilder<CommandSourceStack, ?> tail =
            optional("wholeVelZ", DoubleArgumentType.doubleArg(), execute);
    tail = optional("wholeVelY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("exprParticleScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("colorBundle", VicParticleSingleColorBundleArgumentType.singleBundle(), execute, tail);
    tail = optional("speedScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    tail = optional("maxAge", IntegerArgumentType.integer(1, 600000), execute, tail);
    tail = optional("exprCurrentZ", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprCurrentY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprCurrentX", KineticFormulaArgumentType.formula(), execute, tail);
    return tail;
  }

  public static ArgumentBuilder<CommandSourceStack, ?> buildShapeOptionalTail(
          Command<CommandSourceStack> execute) {
    ArgumentBuilder<CommandSourceStack, ?> tail =
            optional("exprSelfRotZ", KineticFormulaArgumentType.formula(), execute);
    tail = optional("exprSelfRotY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprSelfRotX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetZ", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("wholeVelZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    tail = optional("orbitRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("selfRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("exprGlobalScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprSpatialScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("colorBundle", VicParticleShapeColorBundleArgumentType.shapeBundle(), execute, tail);
    tail = optional("exprShapeZ", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprShapeY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprShapeX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("sampleRate", IntegerArgumentType.integer(1, 2048), execute, tail);
    tail = optional("sampleEnd", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("sampleStart", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("speedScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    tail = optional("maxAge", IntegerArgumentType.integer(1, 600000), execute, tail);
    return tail;
  }

  static ArgumentBuilder<CommandSourceStack, ?> buildTextOptionalTail(
          Command<CommandSourceStack> execute) {
    ArgumentBuilder<CommandSourceStack, ?> tail =
            optional("exprSelfRotZ", KineticFormulaArgumentType.formula(), execute);
    tail = optional("exprSelfRotY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprSelfRotX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetZ", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("wholeVelZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    tail = optional("orbitRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("selfRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("exprGlobalScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprSpatialScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("colorBundle", VicParticleShapeColorBundleArgumentType.shapeBundle(), execute, tail);
    tail = optional("lineSpacing", DoubleArgumentType.doubleArg(0.1d, 100d), execute, tail);
    tail = optional("charSpacing", DoubleArgumentType.doubleArg(0d, 256d), execute, tail);
    tail = optional("pixelStep", IntegerArgumentType.integer(1, 8), execute, tail);
    tail = optional("glyphScale", DoubleArgumentType.doubleArg(0.0001d, 1000d), execute, tail);
    tail = optional("speedScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    tail = optional("maxAge", IntegerArgumentType.integer(1, 600000), execute, tail);
    return tail;
  }

  static ArgumentBuilder<CommandSourceStack, ?> buildPointDisplayOptionalTail(
          Command<CommandSourceStack> execute) {
    return buildPointDisplayOptionalTail(execute, false);
  }

  static ArgumentBuilder<CommandSourceStack, ?> buildPointDisplayOptionalTail(
          Command<CommandSourceStack> execute, boolean imageRowColSpacing) {
    ArgumentBuilder<CommandSourceStack, ?> tail =
            optional("exprSelfRotZ", KineticFormulaArgumentType.formula(), execute);
    tail = optional("exprSelfRotY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprSelfRotX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetZ", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetY", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprWholeOffsetX", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("wholeVelZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeVelX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeOffsetX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("wholeScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    tail = optional("orbitRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("orbitPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("selfRotSpeedZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotSpeedY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotSpeedX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotZ", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotY", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfRotX", DoubleArgumentType.doubleArg(), execute, tail);
    tail = optional("selfPivot", ModelLocalVec3ArgumentType.modelLocalVec3(), execute, tail);
    tail = optional("exprGlobalScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("exprSpatialScale", KineticFormulaArgumentType.formula(), execute, tail);
    tail = optional("drawDuration", IntegerArgumentType.integer(0, 600000), execute, tail);
    tail = optional("brightness", DoubleArgumentType.doubleArg(0d, 10d), execute, tail);
    if (imageRowColSpacing) {
      tail = optional("colSpacing", IntegerArgumentType.integer(1, 256), execute, tail);
      tail = optional("rowSpacing", IntegerArgumentType.integer(1, 256), execute, tail);
    }
    tail = optional("maxPoints", IntegerArgumentType.integer(0, 2_000_000), execute, tail);
    tail = optional("pointStep", IntegerArgumentType.integer(1, 64), execute, tail);
    tail = optional("modelScale", DoubleArgumentType.doubleArg(0.0001d, 1000d), execute, tail);
    tail = optional("speedScale", DoubleArgumentType.doubleArg(0d, 1_000_000d), execute, tail);
    return tail;
  }

  static ArgumentBuilder<CommandSourceStack, ?> buildImageOptionalTail(
          Command<CommandSourceStack> execute) {
    return optional(
            "alphaThreshold",
            DoubleArgumentType.doubleArg(0d, 1d),
            execute,
            buildPointDisplayOptionalTail(execute, true));
  }

  private static ArgumentBuilder<CommandSourceStack, ?> optional(
          String name, ArgumentType<?> type, Command<CommandSourceStack> execute) {
    return Commands.argument(name, type).executes(execute);
  }

  private static ArgumentBuilder<CommandSourceStack, ?> optional(
          String name,
          ArgumentType<?> type,
          Command<CommandSourceStack> execute,
          ArgumentBuilder<CommandSourceStack, ?> then) {
    RequiredArgumentBuilder<CommandSourceStack, ?> node = Commands.argument(name, type);
    node.executes(execute);
    node.then(then);
    return node;
  }
}
