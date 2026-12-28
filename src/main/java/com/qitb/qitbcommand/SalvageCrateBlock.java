package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Random;

public class SalvageCrateBlock extends Block {
    private static final Random RNG = new Random();

    public SalvageCrateBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.2f, 2.0f)
                .sound(SoundType.WOOD)
                .noOcclusion());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0f, 0.85f);
            sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.8f, 0.75f);
            sl.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6f, 1.1f);
            sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 16, 0.4, 0.3, 0.4, 0.05);
            sl.destroyBlock(pos, false);

            // Always drop either a Drift Bottle or a Captain's Log
            if (RNG.nextInt(100) < 40) {
                give(sp, new ItemStack(ModItems.CAPTAINS_LOG.get()));
            } else {
                give(sp, new ItemStack(ModItems.DRIFT_BOTTLE.get()));
            }

            // 2-3 cool, balanced maritime items (no OP gear)
            int rolls = 2 + RNG.nextInt(2);
            for (int i = 0; i < rolls; i++) {
                give(sp, rollMaritimeLoot());
            }
            sp.sendSystemMessage(Component.literal("[Salvage] Cracked open a drifting sea crate!").withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static ItemStack rollMaritimeLoot() {
        return switch (RNG.nextInt(12)) {
            case 0 -> new ItemStack(Items.COPPER_INGOT, 4 + RNG.nextInt(7));
            case 1 -> new ItemStack(Items.PRISMARINE_SHARD, 2 + RNG.nextInt(4));
            case 2 -> new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + RNG.nextInt(3));
            case 3 -> new ItemStack(Items.LANTERN, 1 + RNG.nextInt(2));
            case 4 -> new ItemStack(Items.CHAIN, 4 + RNG.nextInt(6));
            case 5 -> new ItemStack(Items.GOLD_NUGGET, 6 + RNG.nextInt(10));
            case 6 -> new ItemStack(Items.DRIED_KELP_BLOCK, 2 + RNG.nextInt(3));
            case 7 -> new ItemStack(Items.NAUTILUS_SHELL, 1);
            case 8 -> new ItemStack(Items.NAME_TAG, 1);
            case 9 -> new ItemStack(Items.SPYGLASS, 1);
            case 10 -> new ItemStack(Items.COMPASS, 1);
            default -> new ItemStack(Items.IRON_NUGGET, 8 + RNG.nextInt(10));
        };
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }
}
