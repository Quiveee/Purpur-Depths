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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Random;

/**
 * Desolate Rifts variant of SalvageCrateBlock with slightly upgraded abyssal loot.
 */
public class RiftSalvageCrateBlock extends SalvageCrateBlock {
    private static final Random RIFT_RNG = new Random();

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.0f, 0.8f);
            sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.85f, 0.65f);
            sl.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6f, 0.95f);
            sl.sendParticles(ParticleTypes.PORTAL,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    18, 0.4, 0.3, 0.4, 0.08);
            sl.sendParticles(ParticleTypes.SPLASH,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    14, 0.4, 0.3, 0.4, 0.05);
            sl.destroyBlock(pos, false);

            // Better chance for a Drift Bottle (40%)
            if (RIFT_RNG.nextInt(100) < 40) {
                giveItem(sp, new ItemStack(ModItems.DRIFT_BOTTLE.get()));
            }

            // 3 upgraded loot rolls
            for (int i = 0; i < 3; i++) {
                giveItem(sp, rollRiftLoot());
            }

            // Small bonus rare roll (20%)
            if (RIFT_RNG.nextInt(100) < 20) {
                giveItem(sp, switch (RIFT_RNG.nextInt(4)) {
                    case 0 -> new ItemStack(Items.DIAMOND, 1);
                    case 1 -> new ItemStack(Items.ENDER_PEARL, 1 + RIFT_RNG.nextInt(2));
                    case 2 -> new ItemStack(Items.AMETHYST_SHARD, 2 + RIFT_RNG.nextInt(3));
                    default -> new ItemStack(Items.GOLDEN_APPLE, 1);
                });
            }

            sp.sendSystemMessage(
                    Component.literal("[Rift Salvage] Opened a sunken rift crate.")
                            .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static ItemStack rollRiftLoot() {
        return switch (RIFT_RNG.nextInt(10)) {
            case 0 -> new ItemStack(Items.IRON_INGOT, 2 + RIFT_RNG.nextInt(3));
            case 1 -> new ItemStack(Items.GOLD_INGOT, 1 + RIFT_RNG.nextInt(3));
            case 2 -> new ItemStack(Items.COPPER_INGOT, 3 + RIFT_RNG.nextInt(4));
            case 3 -> new ItemStack(Items.PRISMARINE_SHARD, 2 + RIFT_RNG.nextInt(4));
            case 4 -> new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + RIFT_RNG.nextInt(3));
            case 5 -> new ItemStack(Items.GLOW_INK_SAC, 2 + RIFT_RNG.nextInt(3));
            case 6 -> new ItemStack(Items.AMETHYST_SHARD, 2 + RIFT_RNG.nextInt(3));
            case 7 -> new ItemStack(Items.CHAIN, 2 + RIFT_RNG.nextInt(3));
            case 8 -> new ItemStack(Items.LAPIS_LAZULI, 4 + RIFT_RNG.nextInt(5));
            default -> new ItemStack(Items.COAL, 4 + RIFT_RNG.nextInt(6));
        };
    }

    private static void giveItem(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }
}
