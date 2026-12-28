package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Random;

public class HydroVentBlock extends Block {
    private static final Random RNG = new Random();

    public HydroVentBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(2.5f, 6.0f)
                .sound(SoundType.BASALT)
                .lightLevel(s -> 12));
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && entity instanceof LivingEntity le) {
            le.hurt(level.damageSources().hotFloor(), 1.0f);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.1f);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 16, 0.35, 0.5, 0.35, 0.04);
            sl.destroyBlock(pos, false);

            sp.giveExperiencePoints(25);
            give(sp, new ItemStack(Items.COAL, 4 + RNG.nextInt(5)));
            give(sp, new ItemStack(Items.GUNPOWDER, 2 + RNG.nextInt(4)));
            give(sp, new ItemStack(Items.REDSTONE, 4 + RNG.nextInt(5)));

            int bonus = RNG.nextInt(100);
            if (bonus < 20) {
                give(sp, new ItemStack(Items.MAGMA_CREAM, 1 + RNG.nextInt(2)));
            } else if (bonus < 45) {
                give(sp, new ItemStack(Items.QUARTZ, 3 + RNG.nextInt(4)));
            } else if (bonus < 55) {
                give(sp, new ItemStack(Items.OBSIDIAN, 1 + RNG.nextInt(2)));
            }
            sp.displayClientMessage(Component.literal("§6[Thermal Vent] §fHarvested deep-sea minerals!"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
    }
}
