package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public class AbyssalSlasherItem extends SwordItem {
    public static final int CLEAVE_COOLDOWN_TICKS = 120; // 6s
    public static final int SURGE_COOLDOWN_TICKS = 200;  // 10s
    private static final String CLEAVE_READY = "qitb_slasher_cleave_ready";
    private static final String SURGE_READY = "qitb_slasher_surge_ready";
    private static final String LAST_CAST = "qitb_slasher_last_cast";
    private static final String LAST_SWING = "qitb_slasher_last_swing";

    public AbyssalSlasherItem(Properties properties) {
        // Netherite base: 1 (player) + 4 (netherite) + 4 = 9 attack damage; 4.0 - 2.4 = 1.6 attack speed
        super(Tiers.NETHERITE, properties.rarity(Rarity.EPIC).attributes(
                SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.4F)
        ));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.consume(stack);
        }

        boolean surge = sp.isShiftKeyDown();
        String key = surge ? SURGE_READY : CLEAVE_READY;
        String name = surge ? "Trench Surge" : "Abyssal Cleave";
        int cooldown = surge ? SURGE_COOLDOWN_TICKS : CLEAVE_COOLDOWN_TICKS;

        CompoundTag data = sp.getPersistentData();
        long now = sp.level().getGameTime();
        long left = data.getLong(key) - now;
        if (left > 0 && left <= cooldown) {
            sp.displayClientMessage(Component.literal(
                    "§5" + name + " §7recharging: " + String.format("%.1f", left / 20.0F) + "s"), true);
            return InteractionResultHolder.fail(stack);
        }

        data.putLong(key, now + cooldown);
        data.putLong(LAST_CAST, now);
        ServerLevel sl = sp.serverLevel();
        if (surge) {
            castTrenchSurge(sl, sp);
        } else {
            castAbyssalCleave(sl, sp);
        }
        sp.swing(hand, true);
        stack.hurtAndBreak(surge ? 2 : 1, sp, LivingEntity.getSlotForHand(hand));
        return InteractionResultHolder.consume(stack);
    }

    @Override
    @SuppressWarnings("removal")
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity instanceof ServerPlayer sp) {
            CompoundTag data = sp.getPersistentData();
            long now = sp.level().getGameTime();
            long sinceSwing = now - data.getLong(LAST_SWING);
            if (sinceSwing >= 0 && sinceSwing < 4) {
                return false;
            }
            if (now - data.getLong(LAST_CAST) <= 1) {
                return false;
            }
            if (sp.pick(sp.blockInteractionRange(), 0.0F, false).getType() == HitResult.Type.BLOCK) {
                return false;
            }
            data.putLong(LAST_SWING, now);
            float tilt = sp.getRandom().nextBoolean() ? 18.0F : -18.0F;
            sendCrescent(sp.serverLevel(), sp, 4.4F, 8, tilt);
        }
        return false;
    }

    private static void sendCrescent(ServerLevel sl, ServerPlayer sp, float scale, int ticks, float tilt) {
        double x = sp.getX();
        double y = sp.getY() + sp.getEyeHeight() * 0.75D;
        double z = sp.getZ();
        PacketDistributor.sendToPlayersNear(sl, null, x, y, z, 30.0D,
                new CombatFxPayload(SabreCombat.CRESCENT_FX, x, y, z, sp.getYRot(),
                        SabreCombat.CRESCENT_COLOR_PURPLE, scale, tilt, ticks));
    }

    private static void castAbyssalCleave(ServerLevel sl, ServerPlayer sp) {
        sendCrescent(sl, sp, 5.6F, 9, 12.0F);
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle().normalize();
        for (double d = 1.5D; d <= 10.0D; d += 0.6D) {
            Vec3 p = eye.add(look.scale(d));
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y - 0.2D, p.z, 1, 0.3, 0.1, 0.3, 0.0);
            sl.sendParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, 5, 0.4, 0.25, 0.4, 0.1);
            sl.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 2, 0.3, 0.2, 0.3, 0.02);
        }

        AABB box = new AABB(eye, eye.add(look.scale(10.0D))).inflate(2.0D);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != sp && e.isAlive())) {
            Vec3 center = target.getBoundingBox().getCenter();
            double proj = center.subtract(eye).dot(look);
            if (proj < 0.0D || proj > 10.5D) continue;
            if (eye.add(look.scale(proj)).distanceTo(center) > 2.4D) continue;

            target.hurt(sl.damageSources().indirectMagic(sp, sp), 10.0F);
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
        }
        sl.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.65F, 1.35F);
    }

    private static void castTrenchSurge(ServerLevel sl, ServerPlayer sp) {
        sendCrescent(sl, sp, 6.4F, 10, 6.0F);
        Vec3 origin = sp.position().add(0.0D, 0.8D, 0.0D);
        for (int i = 0; i < 36; i++) {
            double a = (Math.PI * 2.0D * i) / 36.0D;
            double rx = origin.x + Math.cos(a) * 5.0D;
            double rz = origin.z + Math.sin(a) * 5.0D;
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, rx, origin.y, rz, 3, 0.3, 0.5, 0.3, 0.12);
            sl.sendParticles(ParticleTypes.END_ROD, rx, origin.y, rz, 1, 0.2, 0.3, 0.2, 0.05);
        }

        AABB area = sp.getBoundingBox().inflate(10.0D, 4.0D, 10.0D);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, e -> e != sp && e.isAlive())) {
            target.hurt(sl.damageSources().indirectMagic(sp, sp), 12.0F);
            Vec3 away = target.position().subtract(sp.position()).normalize();
            target.push(away.x * 1.1D, 0.45D, away.z * 1.1D);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        }
        sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 1));
        sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 1));
        sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.85F, 0.75F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Placeholder Relic Blade").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.literal("Right-Click: Abyssal Cleave (6s)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal(" 10m slash, 10 magic dmg + Wither II").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Sneak + Right-Click: Trench Surge (10s)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal(" 10m shockwave, 12 magic dmg, knockback + shield").withStyle(ChatFormatting.GRAY));
    }
}
