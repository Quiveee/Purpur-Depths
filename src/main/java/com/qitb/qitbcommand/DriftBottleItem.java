package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Random;

public class DriftBottleItem extends Item {
    private static final Random RNG = new Random();
    private static final String[] NOTES = {
            "\"Saw black oil slicks east of the strait... bring extra buckets.\"",
            "\"If the fog swallows your compass, follow the rising smoke.\"",
            "\"Five continents, one ocean. Never sail out without spare coal.\"",
            "\"They say a sovereign cache sank somewhere near deep waters.\"",
            "\"Built our first blast furnace on the northern ridge. Best view in the world.\""
    };

    public DriftBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, sp.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0f, 1.1f);
            sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.5f, 1.4f);
            sl.sendParticles(ParticleTypes.SPLASH, sp.getX(), sp.getY() + 1.1, sp.getZ(), 14, 0.3, 0.3, 0.3, 0.05);

            String note = NOTES[RNG.nextInt(NOTES.length)];
            sp.sendSystemMessage(Component.literal("[Drift Bottle] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(note).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY)));

            int roll = RNG.nextInt(100);
            ItemStack reward;
            if (roll < 3) {
                reward = new ItemStack(Items.HEART_OF_THE_SEA, 1);
            } else if (roll < 15) {
                reward = new ItemStack(Items.DIAMOND, 1 + RNG.nextInt(2));
            } else if (roll < 35) {
                reward = new ItemStack(Items.NAUTILUS_SHELL, 1);
            } else if (roll < 60) {
                reward = new ItemStack(Items.EMERALD, 3 + RNG.nextInt(4));
            } else if (roll < 80) {
                reward = new ItemStack(Items.GOLD_NUGGET, 8 + RNG.nextInt(9));
            } else {
                reward = new ItemStack(Items.COPPER_INGOT, 6 + RNG.nextInt(6));
            }
            if (!sp.getInventory().add(reward)) {
                sp.drop(reward, false);
            }
            sp.sendSystemMessage(Component.literal("  Found inside: " + reward.getCount() + "x " + reward.getHoverName().getString()).withStyle(ChatFormatting.YELLOW));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
