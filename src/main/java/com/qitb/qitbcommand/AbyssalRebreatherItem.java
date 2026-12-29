package com.qitb.qitbcommand;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

public class AbyssalRebreatherItem extends ArmorItem {
    private static final int AIR_RESTORE_INTERVAL_TICKS = 20;
    private static final int AIR_RESTORE_AMOUNT = 12;
    private static final int LOW_AIR_THRESHOLD = 75;
    private static final int DEEP_VISION_Y_THRESHOLD = 52;
    private static final int NIGHT_VISION_DURATION_TICKS = 220;

    public AbyssalRebreatherItem() {
        super(
                ArmorMaterials.TURTLE,
                ArmorItem.Type.HELMET,
                new Item.Properties().durability(260).rarity(Rarity.UNCOMMON)
        );
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (level.isClientSide() || !(entity instanceof Player player)) {
            return;
        }
        if (player.getItemBySlot(EquipmentSlot.HEAD) != stack) {
            return;
        }
        if (!player.isUnderWater()) {
            return;
        }

        if (level.getGameTime() % AIR_RESTORE_INTERVAL_TICKS == 0L) {
            int maxAir = player.getMaxAirSupply();
            int currentAir = player.getAirSupply();
            if (currentAir < maxAir) {
                player.setAirSupply(Math.min(maxAir, currentAir + AIR_RESTORE_AMOUNT));
            }
            if (player.getAirSupply() <= LOW_AIR_THRESHOLD) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.WATER_BREATHING,
                        45,
                        0,
                        true,
                        false,
                        false
                ));
            }
            if (player.getY() < DEEP_VISION_Y_THRESHOLD) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.NIGHT_VISION,
                        NIGHT_VISION_DURATION_TICKS,
                        0,
                        true,
                        false,
                        false
                ));
            }
        }
    }
}
