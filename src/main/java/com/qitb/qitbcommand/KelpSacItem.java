package com.qitb.qitbcommand;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

public class KelpSacItem extends Item {
    private static final int AIR_RESTORE = 90;
    private static final int COOLDOWN_TICKS = 80;

    public KelpSacItem() {
        super(new Item.Properties()
                .stacksTo(16)
                .rarity(Rarity.UNCOMMON)
                .food(new FoodProperties.Builder()
                        .nutrition(3)
                        .saturationModifier(0.4F)
                        .alwaysEdible()
                        .build()));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide() && entity instanceof Player player) {
            int maxAir = player.getMaxAirSupply();
            player.setAirSupply(Math.min(maxAir, player.getAirSupply() + AIR_RESTORE));
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,
                    SoundSource.PLAYERS,
                    0.85F,
                    1.15F
            );
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        return result;
    }
}
