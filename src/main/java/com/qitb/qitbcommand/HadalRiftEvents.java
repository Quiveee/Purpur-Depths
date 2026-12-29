package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

public final class HadalRiftEvents {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        boolean hasHelmet = player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof HadalRiftArmorItem;
        boolean hasLegs = player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof HadalRiftArmorItem;
        boolean hasBoots = player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof HadalRiftArmorItem;
        boolean fullSet = HadalRiftArmorItem.hasFullSet(player);

        // Helmet: Night Vision when submerged + Glowing on hostile aquatic mobs within 16 blocks
        if (hasHelmet && player.isUnderWater()) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 220, 0, false, false, false));
            if (player.tickCount % 10 == 0) {
                AABB box = player.getBoundingBox().inflate(16.0D);
                List<LivingEntity> hostiles = player.level().getEntitiesOfClass(LivingEntity.class, box,
                        e -> e instanceof Enemy && (e.isInWater() || e.getType().is(EntityTypeTags.AQUATIC)));
                for (LivingEntity mob : hostiles) {
                    mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false, false));
                }
            }
        }

        // Leggings: Bubble column drag resistance
        if (hasLegs) {
            BlockPos pos = player.blockPosition();
            if (player.level().getBlockState(pos).is(Blocks.BUBBLE_COLUMN)
                    || player.level().getBlockState(pos.below()).is(Blocks.BUBBLE_COLUMN)) {
                Vec3 vel = player.getDeltaMovement();
                player.setDeltaMovement(vel.x, vel.y * 0.35D, vel.z);
                player.hurtMarked = true;
            }
        }

        // Boots: Toggleable crouch-anchor raising step_height & planting player on seabed
        AttributeInstance stepAttr = player.getAttribute(Attributes.STEP_HEIGHT);
        if (stepAttr != null) {
            boolean anchorActive = hasBoots && player.isShiftKeyDown();
            if (anchorActive) {
                if (!stepAttr.hasModifier(HadalRiftArmorItem.TREADS_ANCHOR_STEP_ID)) {
                    stepAttr.addTransientModifier(new AttributeModifier(
                            HadalRiftArmorItem.TREADS_ANCHOR_STEP_ID, 0.65D, AttributeModifier.Operation.ADD_VALUE));
                }
                if (player.isInWater()) {
                    Vec3 vel = player.getDeltaMovement();
                    if (vel.y > -0.18D) {
                        player.setDeltaMovement(vel.x * 0.85D, -0.18D, vel.z * 0.85D);
                        player.hurtMarked = true;
                    }
                }
            } else {
                stepAttr.removeModifier(HadalRiftArmorItem.TREADS_ANCHOR_STEP_ID);
            }
        }

        // Full Set Bonus (Hadal Veil): Steady air restore near light level >= 7
        if (fullSet && player.isUnderWater() && player.tickCount % 5 == 0) {
            int light = player.level().getMaxLocalRawBrightness(player.blockPosition());
            if (light >= 7 && player.getAirSupply() < player.getMaxAirSupply()) {
                player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + 12));
            }
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof HadalRiftArmorItem)) return;

        boolean fromAquatic = false;
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            fromAquatic = attacker.getType().is(EntityTypeTags.AQUATIC) || attacker.isInWater();
        }
        boolean waterHazard = event.getSource().is(DamageTypeTags.IS_DROWNING)
                || event.getSource().is(DamageTypeTags.WITCH_RESISTANT_TO);

        if (fromAquatic || waterHazard) {
            event.setAmount(event.getAmount() * 0.70F);
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof Player player)) return;
        if (!(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof HadalRiftArmorItem)) return;

        LivingEntity predator = event.getEntity();
        if (predator.getType().is(EntityTypeTags.AQUATIC) || predator.isInWater()) {
            double maxRange = 9.0D;
            if (predator.distanceToSqr(player) > maxRange * maxRange) {
                event.setNewAboutToBeSetTarget(null);
            }
        }
    }

    private HadalRiftEvents() {}
}
