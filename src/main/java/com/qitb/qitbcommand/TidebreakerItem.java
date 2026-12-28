package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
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

import com.qitb.qitbcommand.network.CombatFxPayload;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public class TidebreakerItem extends Item {
    public TidebreakerItem() {
        super(new Item.Properties()
                .stacksTo(1)
                .durability(900)
                .rarity(Rarity.RARE)
                .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4, -2.4f)));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 14, 0.35, 0.35, 0.35, 0.12);
            sl.sendParticles(ParticleTypes.GLOW, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
            sl.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.9f, 1.15f);
            sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.6f, 1.25f);

            PacketDistributor.sendToPlayersNear(sl, null, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 24.0,
                    new CombatFxPayload(0, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
                            attacker.getYRot(), 0x3FA9FF, 1.4f, 0.0f, 5));

            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0, false, true));
            if (attacker.isInWaterOrRain()) {
                Vec3 push = attacker.getLookAngle().multiply(0.9, 0.25, 0.9);
                target.push(push.x, push.y + 0.18, push.z);
                target.hurtMarked = true;
            }
        }
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            boolean oceanMode = sp.isInWaterOrRain() || sl.getBiome(sp.blockPosition()).is(BiomeTags.IS_OCEAN)
                    || sl.getBiome(sp.blockPosition()).is(BiomeTags.IS_DEEP_OCEAN);

            if (oceanMode) {
                // MODE 2A: Advancing Tidal Wave in aim direction
                Vec3 look = sp.getLookAngle();
                Vec3 dir = new Vec3(look.x, 0.0, look.z);
                if (dir.lengthSqr() < 0.001) dir = new Vec3(0, 0, 1);
                dir = dir.normalize();

                WaveEffectManager.spawnWave(sl, sp, sp.position().add(dir.scale(1.5)), dir);
                PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 32.0,
                        new CombatFxPayload(1, sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot(),
                                0x3FA9FF, 4.0f, 0.0f, 10));
                PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40.0,
                        new CombatFxPayload(2, sp.getX(), sp.getY() + 1.0, sp.getZ(), 0.0f, 0, 0.0f, 0.8f, 8));
                sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.1f, 0.85f);
                sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0f, 0.9f);
                sp.displayClientMessage(Component.literal("§b§l[TIDAL SURGE] §fWave unleashed!"), true);
                sp.getCooldowns().addCooldown(this, 120); // 6s
                stack.hurtAndBreak(3, sp, EquipmentSlot.MAINHAND);
            } else {
                // MODE 2B: Dry Land 360 Pressure Geyser Slam
                if (sp.isOnFire()) sp.clearFire();
                sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0f, 1.1f);
                sl.playSound(null, sp.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.3f);

                PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 32.0,
                        new CombatFxPayload(1, sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot(),
                                0x3FA9FF, 5.0f, 0.0f, 10));
                PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40.0,
                        new CombatFxPayload(2, sp.getX(), sp.getY() + 1.0, sp.getZ(), 0.0f, 0, 0.0f, 0.9f, 10));

                for (int i = 0; i < 36; i++) {
                    double angle = (Math.PI * 2.0 * i) / 36.0;
                    double rx = sp.getX() + Math.cos(angle) * 3.8;
                    double rz = sp.getZ() + Math.sin(angle) * 3.8;
                    sl.sendParticles(ParticleTypes.SPLASH, rx, sp.getY() + 0.6, rz, 4, 0.25, 0.4, 0.25, 0.12);
                    sl.sendParticles(ParticleTypes.GLOW, rx, sp.getY() + 0.8, rz, 2, 0.2, 0.3, 0.2, 0.04);
                }

                AABB box = sp.getBoundingBox().inflate(6.0, 2.5, 6.0);
                List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != sp && e.isAlive());
                for (LivingEntity e : targets) {
                    e.hurt(sl.damageSources().playerAttack(sp), 7.0f);
                    Vec3 push = e.position().subtract(sp.position()).normalize();
                    e.push(push.x * 1.1, 0.45, push.z * 1.1);
                    e.hurtMarked = true;
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true));
                }

                sp.displayClientMessage(Component.literal("§3§l[PRESSURE GEYSER] §fBrine ring released!"), true);
                sp.getCooldowns().addCooldown(this, 100); // 5s
                stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Swing: Brine slash & Slowness").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Right-Click (Ocean/Rain): Huge Tidal Wave").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal("Right-Click (Land): 360° Pressure Geyser").withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.literal("Found rarely in Salvage Crates & Sunken Relays").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
