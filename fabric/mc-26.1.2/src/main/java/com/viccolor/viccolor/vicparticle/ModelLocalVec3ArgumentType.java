// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.vicparticle.command.VicParticleSuggestionUtil;
import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** 解析模型本地 vec3：{@code ~} = 默认 pivot 分量，{@code ~1} = 默认 + 1，数字 = 绝对坐标。 */
public final class ModelLocalVec3ArgumentType implements ArgumentType<ModelLocalVec3> {

  private static final SimpleCommandExceptionType EXPECTED_COMPONENT =
      new SimpleCommandExceptionType(
          Component.literal("Expected model-local coordinate (~, ~1, or number)"));

  private ModelLocalVec3ArgumentType() {}

  public static ModelLocalVec3ArgumentType modelLocalVec3() {
    return new ModelLocalVec3ArgumentType();
  }

  public static ModelLocalVec3 getModelLocalVec3(
      CommandContext<CommandSourceStack> ctx, String name) {
    return ctx.getArgument(name, ModelLocalVec3.class);
  }

    @Override
    public ModelLocalVec3 parse(StringReader reader) throws CommandSyntaxException {
        if (com.viccolor.viccolor.vicparticle.command.VicParticleDashUtil.tryConsumeDash(reader)) {
            return ModelLocalVec3.allDefault();
        }
        return parseComponents(reader);
    }

    private ModelLocalVec3 parseComponents(StringReader reader) throws CommandSyntaxException {
    AxisComponent cx = readComponent(reader);
    reader.expect(' ');
    AxisComponent cy = readComponent(reader);
    reader.expect(' ');
    AxisComponent cz = readComponent(reader);
    return new ModelLocalVec3(
        cx.mode(), cx.value(), cy.mode(), cy.value(), cz.mode(), cz.value());
  }

  private record AxisComponent(ModelLocalAxis mode, double value) {}

  private AxisComponent readComponent(StringReader reader) throws CommandSyntaxException {
    if (!reader.canRead()) {
      throw EXPECTED_COMPONENT.create();
    }
    if (reader.peek() == '~') {
      reader.skip();
      if (!reader.canRead() || !isNumberStart(reader.peek())) {
        return new AxisComponent(ModelLocalAxis.DEFAULT, 0d);
      }
      return new AxisComponent(ModelLocalAxis.OFFSET, reader.readDouble());
    }
    return new AxisComponent(ModelLocalAxis.ABSOLUTE, reader.readDouble());
  }

  private static boolean isNumberStart(char c) {
    return c == '-' || c == '+' || c == '.' || (c >= '0' && c <= '9');
  }

  @Override
  public Collection<String> getExamples() {
    return Arrays.asList("-", "~ ~ ~", "~ ~1 ~", "0.5 -0.5 0");
  }

  @Override
  public <S> CompletableFuture<Suggestions> listSuggestions(
      CommandContext<S> context, SuggestionsBuilder builder) {
    return VicParticleSuggestionUtil.withDefaultFirst(
        builder, "-", "0 0 0", "~ ~ ~", "~ ~1 ~", "1 0 0", "0 1 0");
  }
}
