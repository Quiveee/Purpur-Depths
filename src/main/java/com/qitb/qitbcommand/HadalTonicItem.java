package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.food.FoodProperties;

import java.util.List;

public class HadalTonicItem extends Item {
    public HadalTonicItem() {
        super(new Item.Properties()
                .stacksTo(8)
                .food(new FoodProperties.Builder()
                        .nutrition(2)
                        .saturationModifier(0.2F)
                        .alwaysEdible()
                        .build()));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide && entity instanceof Player player) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 2400, 0)); // 2:00
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1800, 0));    // 1:30
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 400, 0));   // 0:20
            player.setAirSupply(player.getMaxAirSupply());
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.8F, 1.15F);
            if (!player.getAbilities().instabuild) {
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (!player.getInventory().add(bottle)) {
                    player.drop(bottle, false);
                }
            }
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Water Breathing (2:00) • Night Vision (1:30) • Dolphin's Grace (0:20)").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Instantly refills oxygen on drink").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
