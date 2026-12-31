package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.item.UseAnim;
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
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                undertowMark(sp.serverLevel(), sp, stack, hand);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        player.startUsingItem(hand);
        level.playSound(player, player.blockPosition(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE,
                SoundSource.PLAYERS, 1.0F, 1.2F);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    /** Gives other players a raised-weapon pose; first person is posed by TidebreakerClientExtensions. */
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        int charged = getUseDuration(stack, user) - remaining;
        ParticleOptions drop = user.isUnderWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH;
        double waist = user.getY() + user.getBbHeight() * 0.35;
        if (charged == TidebreakerCombat.FULL_CHARGE_TICKS) {
            sl.playSound(null, user.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.6F);
            sl.sendParticles(ParticleTypes.GLOW, user.getX(), waist, user.getZ(), 16, 0.5, 0.3, 0.5, 0.05);
        } else if (charged % 3 == 0) {
            // Water spiralling in, tighter as pressure builds
            float progress = TidebreakerCombat.chargeProgress(charged);
            double radius = 1.4 - 0.7 * progress;
            for (int i = 0; i < 3; i++) {
                double a = charged * 0.35 + i * Math.PI * 2.0 / 3.0;
                sl.sendParticles(drop, user.getX() + Math.cos(a) * radius, waist,
                        user.getZ() + Math.sin(a) * radius, 2, 0.05, 0.1, 0.05, 0.02);
            }
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        if (!(user instanceof ServerPlayer sp)) {
            return;
        }
        ServerLevel sl = sp.serverLevel();
        int charged = getUseDuration(stack, user) - timeLeft;
        boolean full = charged >= TidebreakerCombat.FULL_CHARGE_TICKS - TidebreakerCombat.RELEASE_GRACE_TICKS;
        TidebreakerCombat.Surge surge = full ? TidebreakerCombat.FULL : TidebreakerCombat.QUICK;

        sp.clearFire();
        if (sp.isUnderWater()) {
            hydroJet(sl, sp, surge, full);
        } else if (sp.isInWaterOrRain()
                || sl.getBiome(sp.blockPosition()).is(BiomeTags.IS_OCEAN)
                || sl.getBiome(sp.blockPosition()).is(BiomeTags.IS_DEEP_OCEAN)) {
            tidalSurge(sl, sp, surge, full);
        } else {
            pressureBurst(sl, sp, surge, full);
        }
        startCooldown(sp, surge.cooldownTicks());
        stack.hurtAndBreak(surge.durability(), sp, LivingEntity.getSlotForHand(sp.getUsedItemHand()));
    }

    private void undertowMark(ServerLevel sl, ServerPlayer sp, ItemStack stack, InteractionHand hand) {
        AABB box = sp.getBoundingBox().inflate(8.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box,
                ex -> WaveEffectManager.canAffect(sp, ex) && ex.distanceToSqr(sp) <= 64.0)) {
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
        startCooldown(sp, TidebreakerCombat.MARK_COOLDOWN_TICKS);
        stack.hurtAndBreak(2, sp, LivingEntity.getSlotForHand(hand));
    }

    private void tidalSurge(ServerLevel sl, ServerPlayer sp, TidebreakerCombat.Surge surge, boolean full) {
        Vec3 dir = Vec3.directionFromRotation(0.0F, sp.getYRot());
        Vec3 origin = sp.position().add(dir.scale(1.5));
        // WaveEffectManager keeps hit timing/knockback; add the smooth additive surge VFX
        WaveEffectManager.spawnWave(sl, sp, origin, dir, surge.wave());
        TidebreakerCombat.sendTidalSurgeFx(sl, origin, sp.getYRot(),
                full ? 5.0F : 3.0F, surge.wave().lifeTicks());
        burstFx(sl, sp, full ? 5.0F : 3.0F, full ? 0.8F : 0.3F);
        sl.playSound(null, sp.blockPosition(),
                (full ? SoundEvents.TRIDENT_RIPTIDE_3 : SoundEvents.TRIDENT_RIPTIDE_1).value(),
                SoundSource.PLAYERS, 1.1F, full ? 0.75F : 1.1F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0F, 0.9F);
        sp.displayClientMessage(Component.literal(full
                ? "§b§l[TIDAL SURGE] §fThe full tide breaks!"
                : "§b[Tidal Surge] §fQuick wave."), true);
    }

    private void pressureBurst(ServerLevel sl, ServerPlayer sp, TidebreakerCombat.Surge surge, boolean full) {
        // WaveEffectManager keeps burst damage/knockback; add the smooth additive geyser VFX
        WaveEffectManager.pressureBurst(sp, surge.burst());
        TidebreakerCombat.sendPressureGeyserFx(sl, sp.position(), surge.burst().radius(),
                full ? 24 : 16);
        burstFx(sl, sp, surge.burst().radius(), full ? 0.9F : 0.35F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS,
                1.0F, full ? 0.8F : 1.2F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.3F);
        sp.displayClientMessage(Component.literal(full
                ? "§3§l[PRESSURE GEYSER] §fBrine ring released!"
                : "§3[Pressure Geyser] §fQuick burst."), true);
    }

    private void hydroJet(ServerLevel sl, ServerPlayer sp, TidebreakerCombat.Surge surge, boolean full) {
        burstFx(sl, sp, (float) surge.jet().radius(), full ? 0.5F : 0.2F);
        WaveEffectManager.hydroJet(sp, surge.jet());
        sl.playSound(null, sp.blockPosition(),
                (full ? SoundEvents.TRIDENT_RIPTIDE_2 : SoundEvents.TRIDENT_RIPTIDE_1).value(),
                SoundSource.PLAYERS, 1.0F, 1.3F);
        sl.playSound(null, sp.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 1.0F, 1.0F);
        sp.displayClientMessage(Component.literal(full
                ? "§9§l[HYDRO-JET] §fFull pressure!"
                : "§9[Hydro-Jet] §fShort burst."), true);
    }

    /** Shockwave ring and camera shake for everyone nearby. */
    private static void burstFx(ServerLevel sl, ServerPlayer sp, float ring, float shake) {
        double y = sp.getY() + 1.0;
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), y, sp.getZ(), 32.0,
                new CombatFxPayload(1, sp.getX(), y, sp.getZ(), sp.getYRot(), 4172287, ring, 0.0F, 10));
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), y, sp.getZ(), 40.0,
                new CombatFxPayload(2, sp.getX(), y, sp.getZ(), 0.0F, 0, 0.0F, shake, 8));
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
        tooltip.add(Component.literal("Hold Right-Click: charge (full = bigger, harder hit)").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal("Release in Water/Rain/Ocean: Tidal Wave").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal("Release Submerged: Hydro-Jet boost & deflect").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.literal("Release on Land: 360° Pressure Geyser").withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.literal("Sneak + Right-Click: Undertow Mark (pull & mark)").withStyle(ChatFormatting.DARK_BLUE));
        tooltip.add(Component.literal("Hit a marked foe: +5 damage, repair 2, -1s cooldown").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Found rarely in Salvage Crates & Sunken Relays")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
