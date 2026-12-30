package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Doorway lock for the Overgrown Rift Vault.
 * Right-click with a Kraken Vault Key (dropped by the Step 3 Rift Kraken) to unseal:
 *  - Opens the 3x3 doorway into water
 *  - Flips all surrounding Sealed Rift Vault Brick blocks to unlocked=true (breakable!)
 */
public class VaultSealLockBlock extends Block {

    public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

    public VaultSealLockBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(UNLOCKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UNLOCKED);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!state.getValue(UNLOCKED)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (!state.getValue(UNLOCKED) && stack.is(ModItems.KRAKEN_VAULT_KEY.get())) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(UNLOCKED, true), 3);

                // Clear the 3x3 doorway around the lock to water & unlock all nearby vault walls
                for (int dx = -14; dx <= 14; dx++) {
                    for (int dy = -8; dy <= 10; dy++) {
                        for (int dz = -14; dz <= 14; dz++) {
                            BlockPos p = pos.offset(dx, dy, dz);
                            BlockState bs = level.getBlockState(p);
                            if (bs.is(ModBlocks.SEALED_VAULT_WALL.get()) && !bs.getValue(SealedVaultWallBlock.UNLOCKED)) {
                                // Open immediate doorway breach around the lock
                                if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && Math.abs(dz) <= 1) {
                                    level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
                                } else {
                                    level.setBlock(p, bs.setValue(SealedVaultWallBlock.UNLOCKED, true), 3);
                                }
                            }
                        }
                    }
                }
                // Replace the lock itself with open water once unsealed
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);

                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.END_ROD,
                            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                            45, 1.2D, 1.2D, 1.2D, 0.08D);
                    sl.sendParticles(ParticleTypes.PORTAL,
                            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                            60, 1.5D, 1.5D, 1.5D, 0.25D);
                }
                level.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.85F, 1.25F);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.85F);

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                player.displayClientMessage(
                        Component.literal("§d✦ The Rift Vault Seal Shatters — The Chamber Is Unlocked"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && !state.getValue(UNLOCKED)) {
            player.displayClientMessage(
                    Component.literal("§7Sealed — Requires a Kraken Vault Key"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
