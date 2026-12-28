package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.qitb.qitbcommand.network.CombatFxPayload;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public class RiftfangItem extends Item {
    private static final DustParticleOptions FRENZY_DUST = new DustParticleOptions(new Vector3f(0.86f, 0.18f, 0.24f), 1.1f);

    public RiftfangItem() {
        super(new Item.Properties()
                .stacksTo(1)
                .durability(1200)
                .rarity(Rarity.EPIC)
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.3f)));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel sl) {
            boolean frenzy = target.getHealth() <= target.getMaxHealth() * 0.5f || attacker.isInWaterOrRain();
            if (frenzy && attacker instanceof ServerPlayer sp) {
                target.hurt(sl.damageSources().playerAttack(sp), 4.0f);
                sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 0, true, false));
                sl.sendParticles(FRENZY_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
                sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9f, 0.95f);
            } else {
                sl.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 8, 0.25, 0.25, 0.25, 0.08);
            }

            PacketDistributor.sendToPlayersNear(sl, null, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 24.0,
                    new CombatFxPayload(0, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
                            attacker.getYRot(), 0xC040FF, 1.4f, 0.0f, 5));
        }
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            Vec3 look = sp.getLookAngle().normalize();
            double power = sp.isInWater() ? 1.85 : 1.25;
            sp.setDeltaMovement(look.x * power, Math.max(0.28, look.y * power * 0.6), look.z * power);
            sp.hurtMarked = true;

            sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.9f, 1.2f);
            sl.sendParticles(ParticleTypes.SPLASH, sp.getX(), sp.getY() + 0.8, sp.getZ(), 16, 0.4, 0.3, 0.4, 0.14);

            PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 32.0,
                    new CombatFxPayload(1, sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot(),
                            0xC040FF, 3.5f, 0.0f, 10));
            PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40.0,
                    new CombatFxPayload(2, sp.getX(), sp.getY() + 1.0, sp.getZ(), 0.0f, 0, 0.0f, 0.85f, 8));

            AABB box = sp.getBoundingBox().inflate(2.8, 1.5, 2.8).move(look.scale(1.6));
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != sp && e.isAlive());
            for (LivingEntity e : hits) {
                e.hurt(sl.damageSources().playerAttack(sp), 8.0f);
                e.push(look.x * 1.1, 0.35, look.z * 1.1);
                e.hurtMarked = true;
            }

            sp.getCooldowns().addCooldown(this, 70); // 3.5s
            stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Frenzy: +4.0 dmg in water or below 50% HP").withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("Right-Click: Shark Lunge dash slash").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Trophy drop from the Rift Shark").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
