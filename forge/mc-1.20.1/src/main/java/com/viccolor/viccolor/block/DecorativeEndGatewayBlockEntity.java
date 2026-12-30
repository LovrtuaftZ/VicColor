// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class DecorativeEndGatewayBlockEntity extends TheEndPortalBlockEntity
        implements DecorativeEndGatewayAccess {

    private static final String DECORATIVE_TAG = "viccolor:Decorative";
    private static final String SOLID_TAG = "viccolor:Solid";

    private long age;
    private int teleportCooldown;
    private boolean decorative = true;
    private boolean solid;

    public DecorativeEndGatewayBlockEntity(BlockPos pos, BlockState state) {
        super(VicColorBlocks.DECORATIVE_END_GATEWAY_BE.get(), pos, state);
    }

    public static void tick(
            Level level, BlockPos pos, BlockState state, DecorativeEndGatewayBlockEntity blockEntity) {
        ++blockEntity.age;
        if (blockEntity.isCoolingDown()) {
            --blockEntity.teleportCooldown;
        }
    }

    public boolean isSpawning() {
        return this.age < 200L;
    }

    public boolean isCoolingDown() {
        return this.teleportCooldown > 0;
    }

    public float getSpawnPercent(float partialTick) {
        return Mth.clamp(((float) this.age + partialTick) / 200.0F, 0.0F, 1.0F);
    }

    public float getCooldownPercent(float partialTick) {
        return 1.0F - Mth.clamp(((float) this.teleportCooldown - partialTick) / 40.0F, 0.0F, 1.0F);
    }

    @Override
    public boolean shouldRenderFace(Direction direction) {
        return Block.shouldRenderFace(
                this.getBlockState(),
                this.level,
                this.getBlockPos(),
                direction,
                this.getBlockPos().relative(direction));
    }

    public int getParticleAmount() {
        int count = 0;
        for (Direction direction : Direction.values()) {
            if (this.shouldRenderFace(direction)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public boolean viccolor$isDecorative() {
        return decorative;
    }

    @Override
    public void viccolor$setDecorative(boolean decorative) {
        this.decorative = decorative;
    }

    @Override
    public boolean viccolor$isSolid() {
        return solid;
    }

    @Override
    public void viccolor$setSolid(boolean solid) {
        this.solid = solid;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Age", this.age);
        if (this.teleportCooldown > 0) {
            tag.putInt("Cooldown", this.teleportCooldown);
        }
        if (this.decorative) {
            tag.putBoolean(DECORATIVE_TAG, true);
        }
        if (this.solid) {
            tag.putBoolean(SOLID_TAG, true);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.age = tag.getLong("Age");
        this.teleportCooldown = tag.getInt("Cooldown");
        this.decorative = tag.getBoolean(DECORATIVE_TAG);
        this.solid = tag.getBoolean(SOLID_TAG);
    }
}
