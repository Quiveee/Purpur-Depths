package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.List;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class TidebreakerItem extends Item {
    private static final String COOLDOWN_END = "qitb_tidebreaker_cd_end";

    public TidebreakerItem() {
        super(new Item.Properties()
                .stacksTo(1)
                .durability(900)
                .rarity(Rarity.RARE)
                .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4, -2.4F)));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel sl) {
            double hitY = target.getY() + target.getBbHeight() * 0.6;
            sl.sendParticles(ParticleTypes.SPLASH, target.getX(), hitY, target.getZ(), 14, 0.35, 0.35, 0.35, 0.12);
            sl.sendParticles(ParticleTypes.GLOW, target.getX(), hitY, target.getZ(), 6, 0.25, 0.25, 0.25, 0.05);
            sl.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.9F, 1.15F);
            sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.6F, 1.25F);
            PacketDistributor.sendToPlayersNear(sl, null, target.getX(), hitY, target.getZ(), 24.0,
                    new CombatFxPayload(0, target.getX(), hitY, target.getZ(), attacker.getYRot(), 4172287, 1.4F, 0.0F, 5));

            if (WaveEffectManager.consumeUndertowMark(target)) {
                consumeMark(sl, stack, target, attacker, hitY);
            }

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

    private void consumeMark(ServerLevel sl, ItemStack stack, LivingEntity target, LivingEntity attacker, double hitY) {
        // The melee hit just started invulnerability frames, which would swallow the bonus
        target.invulnerableTime = 0;
        target.hurt(attacker instanceof Player p
                ? sl.damageSources().playerAttack(p)
                : sl.damageSources().mobAttack(attacker), 5.0F);
        stack.setDamageValue(Math.max(0, stack.getDamageValue() - 2));
        if (attacker instanceof ServerPlayer sp) {
            trimCooldown(sp, 20);
        }
        sl.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.2F, 1.8F);
        sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.5F);
        PacketDistributor.sendToPlayersNear(sl, null, target.getX(), hitY, target.getZ(), 24.0,
                new CombatFxPayload(1, target.getX(), hitY, target.getZ(), attacker.getYRot(), 9435135, 2.5F, 0.0F, 30));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            if (sp.isShiftKeyDown()) {
                undertowMark(sl, sp, stack);
            } else if (sp.isInWaterOrRain()
                    || sl.getBiome(sp.blockPosition()).is(BiomeTags.IS_OCEAN)
                    || sl.getBiome(sp.blockPosition()).is(BiomeTags.IS_DEEP_OCEAN)) {
                tidalSurge(sl, sp, stack);
            } else {
                pressureGeyser(sl, sp, stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void undertowMark(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
        AABB box = sp.getBoundingBox().inflate(8.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box,
                ex -> ex != sp && ex.isAlive() && !ex.isSpectator() && ex.distanceToSqr(sp) <= 64.0)) {
            Vec3 to = sp.position().subtract(e.position());
            Vec3 flat = new Vec3(to.x, 0.0, to.z);
            if (flat.lengthSqr() > 2.25) {
                Vec3 pull = flat.normalize();
                e.push(pull.x * 0.55, 0.15, pull.z * 0.55);
                e.hurtMarked = true;
            }
            WaveEffectManager.applyUndertowMark(sl, e);
        }

        sl.playSound(null, sp.blockPosition(), SoundEvents.CONDUIT_ATTACK_TARGET, SoundSource.PLAYERS, 1.0F, 0.7F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.8F, 0.6F);
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 0.2, sp.getZ(), 32.0,
                new CombatFxPayload(1, sp.getX(), sp.getY() + 0.2, sp.getZ(), sp.getYRot(), 4172287, 8.0F, 0.0F, 30));
        sp.displayClientMessage(Component.literal("§9§l[UNDERTOW MARK] §fThe tide drags them in!"), true);
        startCooldown(sp, 140);
        stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
    }

    private void tidalSurge(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
        Vec3 look = sp.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0.0, look.z);
        if (dir.lengthSqr() < 0.001) {
            dir = new Vec3(0.0, 0.0, 1.0);
        }
        dir = dir.normalize();

        WaveEffectManager.spawnWave(sl, sp, sp.position().add(dir.scale(1.5)), dir);
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 32.0,
                new CombatFxPayload(1, sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot(), 4172287, 4.0F, 0.0F, 10));
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40.0,
                new CombatFxPayload(2, sp.getX(), sp.getY() + 1.0, sp.getZ(), 0.0F, 0, 0.0F, 0.8F, 8));
        sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.1F, 0.85F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0F, 0.9F);
        sp.displayClientMessage(Component.literal("§b§l[TIDAL SURGE] §fWave unleashed!"), true);
        startCooldown(sp, 120);
        stack.hurtAndBreak(3, sp, EquipmentSlot.MAINHAND);
    }

    private void pressureGeyser(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
        if (sp.isOnFire()) {
            sp.clearFire();
        }

        sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0F, 1.1F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.3F);
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 32.0,
                new CombatFxPayload(1, sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot(), 4172287, 5.0F, 0.0F, 10));
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40.0,
                new CombatFxPayload(2, sp.getX(), sp.getY() + 1.0, sp.getZ(), 0.0F, 0, 0.0F, 0.9F, 10));

        WaveEffectManager.spawnPressureRing(sl, sp.position());

        AABB box = sp.getBoundingBox().inflate(6.0, 2.5, 6.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, ex -> ex != sp && ex.isAlive())) {
            e.hurt(sl.damageSources().playerAttack(sp), 7.0F);
            Vec3 push = e.position().subtract(sp.position()).normalize();
            e.push(push.x * 1.1, 0.45, push.z * 1.1);
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true));
        }

        sp.displayClientMessage(Component.literal("§3§l[PRESSURE GEYSER] §fBrine ring released!"), true);
        startCooldown(sp, 100);
        stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
    }

    /** ItemCooldowns does not expose remaining ticks, so the end time is tracked here. */
    private void startCooldown(ServerPlayer sp, int ticks) {
        sp.getCooldowns().addCooldown(this, ticks);
        sp.getPersistentData().putLong(COOLDOWN_END, sp.level().getGameTime() + ticks);
    }

    private void trimCooldown(ServerPlayer sp, int ticks) {
        if (!sp.getCooldowns().isOnCooldown(this)) {
            return;
        }
        long left = sp.getPersistentData().getLong(COOLDOWN_END) - sp.level().getGameTime() - ticks;
        if (left > 0) {
            startCooldown(sp, (int) left);
        } else {
            sp.getCooldowns().removeCooldown(this);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Swing: Brine slash & Slowness").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Right-Click (Ocean/Rain): Huge Tidal Wave").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal("Right-Click (Land): 360° Pressure Geyser").withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.literal("Sneak + Right-Click: Undertow Mark (pull & mark)").withStyle(ChatFormatting.DARK_BLUE));
        tooltip.add(Component.literal("Hit a marked foe: +5 damage, repair 2, -1s cooldown").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Found rarely in Salvage Crates & Sunken Relays")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
