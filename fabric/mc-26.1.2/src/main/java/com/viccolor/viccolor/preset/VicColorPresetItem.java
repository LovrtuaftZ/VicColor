// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

public class VicColorPresetItem extends Item {

    public static final String PRESET_NAME_TAG = "VicColorPresetName";
    public static final String PRESET_MARKER_TAG = "VicColorPresetItem";

    public VicColorPresetItem(Properties properties) {
        super(properties);
    }

    private static CompoundTag getCustomTag(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        return customData != null ? customData.copyTag() : null;
    }

    private static void setCustomTag(ItemStack stack, CompoundTag tag) {
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
    }

    public static ItemStack createPresetStack(VicColorPreset preset) {
        ItemStack stack = createIconBackedStack(preset);
        CompoundTag tag = new CompoundTag();
        tag.putString(PRESET_NAME_TAG, preset.getName());
        tag.putBoolean(PRESET_MARKER_TAG, true);
        setCustomTag(stack, tag);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(preset.getName()));
        applyGlintAndLore(stack);
        return stack;
    }

    static boolean isPresetStack(ItemStack stack) {
        return hasMarker(getCustomTag(stack));
    }

    private static boolean hasMarker(CompoundTag tag) {
        return tag != null && tag.contains(PRESET_NAME_TAG) && tag.getBoolean(PRESET_MARKER_TAG).orElse(false);
    }

    public static Optional<VicColorPreset> getPreset(ItemStack stack) {
        CompoundTag tag = getCustomTag(stack);
        if (!hasMarker(tag)) {
            return Optional.empty();
        }
        String presetName = tag.getString(PRESET_NAME_TAG).orElse("");
        return ParticlePresetManager.getInstance().findByName(presetName);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return placePresetFromStack(context);
    }

    public static InteractionResult placePresetFromStack(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null || !player.canUseGameMasterBlocks()) return InteractionResult.FAIL;
        ItemStack heldStack = context.getItemInHand();
        BlockPlaceContext placeContext = new BlockPlaceContext(context);
        Optional<VicColorPreset> optionalPreset = getPreset(heldStack);
        if (optionalPreset.isEmpty()) {
            return InteractionResult.FAIL;
        }

        BlockPos clickedPos = context.getClickedPos();
        BlockPos placePos = level.getBlockState(clickedPos).canBeReplaced(placeContext)
                ? clickedPos
                : clickedPos.relative(context.getClickedFace());

        if (!player.mayUseItemAt(placePos, context.getClickedFace(), heldStack)) {
            return InteractionResult.FAIL;
        }
        if (!level.getWorldBorder().isWithinBounds(placePos)) {
            return InteractionResult.FAIL;
        }
        if (!level.mayInteract(player, placePos)) {
            return InteractionResult.FAIL;
        }
        if (!level.getBlockState(placePos).canBeReplaced(placeContext)) {
            return InteractionResult.FAIL;
        }

        VicColorPreset preset = optionalPreset.get();
        if (!VicColorPreset.fitsCommandBlock(preset.getCommand())) {
            if (!level.isClientSide()) {
                player.sendSystemMessage(Component.translatable("viccolor.preset.command_too_large"));
            }
            return InteractionResult.FAIL;
        }
        BlockState commandBlockState = createCommandBlockState(
                preset.getBlockType(),
                context.getHorizontalDirection(),
                preset.isConditional());
        if (commandBlockState == null) {
            return InteractionResult.FAIL;
        }
        CollisionContext collisionContext = CollisionContext.of(player);
        if (!level.isUnobstructed(commandBlockState, placePos, collisionContext)) {
            return InteractionResult.FAIL;
        }
        if (!commandBlockState.canSurvive(level, placePos)) {
            return InteractionResult.FAIL;
        }

        if (!level.setBlock(placePos, commandBlockState, Block.UPDATE_ALL_IMMEDIATE)) {
            return InteractionResult.FAIL;
        }

        if (level instanceof ServerLevel) {
            if (level.getBlockEntity(placePos) instanceof CommandBlockEntity commandBlockEntity) {
                commandBlockEntity.setAutomatic(preset.isAlwaysActive());
                commandBlockEntity.getCommandBlock().setCommand(preset.getCommand());
                commandBlockEntity.setChanged();
                level.sendBlockUpdated(placePos, commandBlockState, commandBlockState, Block.UPDATE_ALL);
            }
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        Optional<VicColorPreset> optionalPreset = getPreset(stack);
        if (optionalPreset.isPresent()) {
            return Component.literal(optionalPreset.get().getName());
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay displayComponent,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        tooltipAdder.accept(Component.literal("VicColor 预设粒子").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    private static BlockState createCommandBlockState(String blockType, Direction playerFacing, boolean conditional) {
        Block block = switch (blockType) {
            case "repeat" -> Blocks.REPEATING_COMMAND_BLOCK;
            case "chain" -> Blocks.CHAIN_COMMAND_BLOCK;
            case "pulse" -> Blocks.COMMAND_BLOCK;
            default -> null;
        };
        if (block == null) {
            return null;
        }
        BlockState baseState = block.defaultBlockState();
        if (baseState.hasProperty(CommandBlock.FACING)) {
            baseState = baseState.setValue(CommandBlock.FACING, playerFacing.getOpposite());
        }
        if (baseState.hasProperty(CommandBlock.CONDITIONAL)) {
            baseState = baseState.setValue(CommandBlock.CONDITIONAL, conditional);
        }
        return baseState;
    }

    private static ItemStack createIconBackedStack(VicColorPreset preset) {
        Identifier iconId = Identifier.tryParse(preset.getIcon());
        if (iconId == null) {
            return new ItemStack(VicColorItems.PRESET_PARTICLE_ITEM);
        }
        Item iconItem = BuiltInRegistries.ITEM.getValue(iconId);
        if (iconItem == null || iconItem == Items.AIR) {
            return new ItemStack(VicColorItems.PRESET_PARTICLE_ITEM);
        }
        return new ItemStack(iconItem);
    }

    private static void applyGlintAndLore(ItemStack stack) {
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(
                DataComponents.LORE,
                new ItemLore(List.of(Component.literal("VicColor 预设粒子").withStyle(ChatFormatting.GRAY))));
    }
}
