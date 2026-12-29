package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Random;

public class MineralOutcropBlock extends Block {
    private static final Random RNG = new Random();
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 7.0, 15.0);

    public MineralOutcropBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.5f, 3.0f)
                .sound(SoundType.STONE)
                .lightLevel(s -> 5)
                .noOcclusion());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
            sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.05);
            sl.destroyBlock(pos, false);

            sp.giveExperiencePoints(12);
            int roll = RNG.nextInt(100);
            ItemStack drop;
            if (roll < 4) {
                drop = new ItemStack(Items.DIAMOND, 1);
            } else if (roll < 12) {
                drop = new ItemStack(Items.EMERALD, 1 + RNG.nextInt(2));
            } else if (roll < 32) {
                drop = new ItemStack(Items.RAW_GOLD, 2 + RNG.nextInt(3));
            } else if (roll < 60) {
                drop = new ItemStack(Items.RAW_IRON, 3 + RNG.nextInt(4));
            } else if (roll < 82) {
                drop = new ItemStack(Items.RAW_COPPER, 4 + RNG.nextInt(5));
            } else {
                drop = new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + RNG.nextInt(4));
            }
            if (!sp.getInventory().add(drop)) sp.drop(drop, false);
            sp.displayClientMessage(Component.literal("§b[Outcrop] §fHarvested " + drop.getCount() + "x " + drop.getHoverName().getString()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
