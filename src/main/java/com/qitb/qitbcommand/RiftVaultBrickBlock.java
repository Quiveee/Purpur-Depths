package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Organic weathered brick forming the Overgrown Rift Vault.
 * Completely unbreakable (getDestroyProgress = 0) while unlocked=false;
 * becomes normally breakable once the Vault Seal Lock is opened with a Kraken Vault Key.
 */
public class RiftVaultBrickBlock extends Block {

    public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

    public RiftVaultBrickBlock(Properties properties) {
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
}
