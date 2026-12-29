package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class VoidTrenchSabreItem extends SwordItem {
    public static final ResourceLocation SLIPSTREAM_MINING_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "void_sabre_submerged_mining");
    public static final int SIPHON_COOLDOWN_TICKS = 100; // 5s
    public static final double SIPHON_RANGE = 8.0D;
    public static final float SIPHON_DAMAGE = 4.0F;
    public static final int AIR_PER_HIT = 60; // 2 bubbles (30 air ticks each)

    public VoidTrenchSabreItem(Properties properties) {
        // Iron-tier base: 1 (base) + 2 (iron) + 3 = 6 attack damage; 4.0 - 2.4 = 1.6 attack speed
        super(Tiers.IRON, properties.attributes(
                SwordItem.createAttributes(Tiers.IRON, 3, -2.4F)
                        .withModifierAdded(
                                Attributes.SUBMERGED_MINING_SPEED,
                                new AttributeModifier(SLIPSTREAM_MINING_ID, 1.5D, AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND
                        )
        ));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.isInWater()) {
            attacker.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 20, 0, false, false, true));
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();

            for (double d = 1.0D; d <= SIPHON_RANGE; d += 0.5D) {
                Vec3 pos = eye.add(look.scale(d));
                serverLevel.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 6, 0.35, 0.25, 0.35, 0.08);
                serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y, pos.z, 3, 0.25, 0.2, 0.25, 0.04);
                serverLevel.sendParticles(ParticleTypes.SQUID_INK, pos.x, pos.y, pos.z, 1, 0.2, 0.15, 0.2, 0.01);
            }

            AABB box = new AABB(eye, eye.add(look.scale(SIPHON_RANGE))).inflate(1.6D);
            List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != player && e.isAlive());

            int hitCount = 0;
            for (LivingEntity target : candidates) {
                Vec3 center = target.position().add(0, target.getBbHeight() * 0.5, 0);
                Vec3 toTarget = center.subtract(eye);
                double proj = toTarget.dot(look);
                if (proj < 0.0D || proj > SIPHON_RANGE) continue;
                Vec3 closest = eye.add(look.scale(proj));
                if (closest.distanceTo(center) > 2.0D) continue;

                Vec3 pullDir = player.position().subtract(target.position());
                double dist = pullDir.length();
                if (dist > 0.1D) {
                    double pullDist = Math.min(3.0D, dist);
                    Vec3 norm = pullDir.normalize();
                    Vec3 dest = target.position().add(norm.scale(pullDist));
                    target.setDeltaMovement(target.getDeltaMovement().add(norm.scale(0.55D)).add(0, 0.12D, 0));
                    target.moveTo(dest.x, dest.y, dest.z, target.getYRot(), target.getXRot());
                    target.hurtMarked = true;
                }

                target.hurt(serverLevel.damageSources().indirectMagic(player, player), SIPHON_DAMAGE);
                hitCount++;
            }

            if (hitCount > 0) {
                player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + hitCount * AIR_PER_HIT));
            }

            serverLevel.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, 0.65F);
            player.getCooldowns().addCooldown(this, SIPHON_COOLDOWN_TICKS);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Slipstream Edge: Submerged mining boost & 1s Dolphin's Grace on hit").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Right-Click (Siphon Rift): 8m wave, pulls 3m, 4 magic dmg, +2 air/hit (5s)").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
