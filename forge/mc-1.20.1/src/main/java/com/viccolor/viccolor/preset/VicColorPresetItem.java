// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

public class VicColorPresetItem extends Item {

    public static final String PRESET_NAME_TAG = "VicColorPresetName";
    public static final String PRESET_MARKER_TAG = "VicColorPresetItem";

    public VicColorPresetItem(Properties properties) {
        super(properties);
    }

    public static ItemStack createPresetStack(VicColorPreset preset) {
        ItemStack stack = createIconBackedStack(preset);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(PRESET_NAME_TAG, preset.getName());
        tag.putBoolean(PRESET_MARKER_TAG, true);
        stack.setHoverName(Component.literal(preset.getName()));
        applyGlintAndLore(stack);
        return stack;
    }

    public static Optional<VicColorPreset> getPreset(ItemStack stack) {
        if (!stack.hasTag()
                || !stack.getTag().contains(PRESET_NAME_TAG)
                || !stack.getTag().getBoolean(PRESET_MARKER_TAG)) {
            return Optional.empty();
        }
        String presetName = stack.getTag().getString(PRESET_NAME_TAG);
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

        if (player != null && !player.mayUseItemAt(placePos, context.getClickedFace(), heldStack)) {
            return InteractionResult.FAIL;
        }
        if (!level.getWorldBorder().isWithinBounds(placePos)) {
            return InteractionResult.FAIL;
        }
        if (player != null && !level.mayInteract(player, placePos)) {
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
        CollisionContext collisionContext = player == null ? CollisionContext.empty() : CollisionContext.of(player);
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

        if (player == null || !player.getAbilities().instabuild) {
            heldStack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("VicColor 预设粒子").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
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
        ResourceLocation iconId = ResourceLocation.tryParse(preset.getIcon());
        if (iconId == null) {
            return new ItemStack(VicColorItems.PRESET_PARTICLE_ITEM.get());
        }
        Item iconItem = BuiltInRegistries.ITEM.get(iconId);
        if (iconItem == null || iconItem == Items.AIR) {
            return new ItemStack(VicColorItems.PRESET_PARTICLE_ITEM.get());
        }
        return new ItemStack(iconItem);
    }

    private static void applyGlintAndLore(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        ListTag enchantments = new ListTag();
        CompoundTag enchant = new CompoundTag();
        enchant.putString("id", "minecraft:unbreaking");
        enchant.putShort("lvl", (short) 1);
        enchantments.add(enchant);
        tag.put("Enchantments", enchantments);
        tag.putInt("HideFlags", tag.getInt("HideFlags") | 1);

        CompoundTag display = stack.getOrCreateTagElement("display");
        ListTag lore = new ListTag();
        lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal("VicColor 预设粒子").withStyle(ChatFormatting.GRAY))));
        display.put("Lore", lore);
    }

}
