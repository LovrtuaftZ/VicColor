// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class DecorativeEndGatewayBlockEntity extends TheEndPortalBlockEntity
        implements DecorativeEndGatewayAccess {

    private static final String DECORATIVE_TAG = "viccolor:Decorative";
    private static final String SOLID_TAG = "viccolor:Solid";

    private long age;
    private int teleportCooldown;
    private boolean decorative = true;
    private boolean solid;

    public DecorativeEndGatewayBlockEntity(BlockPos pos, BlockState state) {
        super(VicColorBlocks.DECORATIVE_END_GATEWAY_BE, pos, state);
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
        if (this.level == null) {
            return true;
        }
        BlockPos neighborPos = this.getBlockPos().relative(direction);
        BlockState neighborState = this.level.getBlockState(neighborPos);
        return Block.shouldRenderFace(this.getBlockState(), neighborState, direction);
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
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
        view.putLong("Age", this.age);
        if (this.teleportCooldown > 0) {
            view.putInt("Cooldown", this.teleportCooldown);
        }
        if (this.decorative) {
            view.putBoolean(DECORATIVE_TAG, true);
        }
        if (this.solid) {
            view.putBoolean(SOLID_TAG, true);
        }
    }

    @Override
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        this.age = view.getLongOr("Age", 0L);
        this.teleportCooldown = view.getIntOr("Cooldown", 0);
        this.decorative = view.getBooleanOr(DECORATIVE_TAG, true);
        this.solid = view.getBooleanOr(SOLID_TAG, false);
    }
}
