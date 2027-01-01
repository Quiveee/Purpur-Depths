package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class SiltCrustBlock extends Block {
    public SiltCrustBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            int roll = level.random.nextInt(100);
            ItemStack bonus;
            if (roll < 35) {
                bonus = new ItemStack(ModItems.SALT.get(), 1 + level.random.nextInt(2));
            } else if (roll < 70) {
                bonus = new ItemStack(ModItems.SULFUR.get(), 1 + level.random.nextInt(2));
            } else {
                bonus = new ItemStack(ModItems.TRENCHITE_GRIT.get(), 1 + level.random.nextInt(2));
            }
            popResource(level, pos, bonus);
        }
    }
}
