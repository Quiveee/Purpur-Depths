package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

public class AbyssalSlasherItem extends SwordItem {
    private static final String CLEAVE_READY = "qitb_slasher_cleave_ready";
    private static final String SURGE_READY = "qitb_slasher_surge_ready";
    private static final String SEVER_READY = "qitb_slasher_sever_ready";
    private static final String LAST_CAST = "qitb_slasher_last_cast";
    private static final String LAST_SWING = "qitb_slasher_last_swing";

    public AbyssalSlasherItem(Properties properties) {
        // 1 (player) + 4 (netherite) + 7 = 12 attack damage (Netherite Sword: 8); 4.0 - 2.7 = 1.3 attack speed
        super(Tiers.NETHERITE, properties.rarity(Rarity.EPIC).fireResistant().attributes(
                SwordItem.createAttributes(Tiers.NETHERITE, 7, -2.7F)
        ));
    }

    // ---- Melee ----

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel sl) {
            SlasherEffectManager.meleeImpact(sl, attacker, target);
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
        if (!(entity instanceof ServerPlayer sp)) {
            return false;
        }
        CompoundTag data = sp.getPersistentData();
        long now = sp.level().getGameTime();
        long sinceSwing = now - data.getLong(LAST_SWING);
        // Rate limited; abilities send their own ribbon, and attacking a block is mining
        if ((sinceSwing >= 0 && sinceSwing < 4) || now - data.getLong(LAST_CAST) <= 1
                || sp.pick(sp.blockInteractionRange(), 0.0F, false).getType() == HitResult.Type.BLOCK) {
            return false;
        }
        data.putLong(LAST_SWING, now);
        SlasherEffectManager.swingRibbon(sp);
        return false;
    }

    // ---- Abilities ----

    /** Sneak: Trench Surge at once. Otherwise, hold: released early it cleaves, fully charged it executes. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.consume(stack);
        }
        int left = remaining(sp, SURGE_READY, SlasherCombat.SURGE_COOLDOWN_TICKS);
        if (left > 0) {
            deny(sp, "Trench Surge", left);
            return InteractionResultHolder.fail(stack);
        }
        begin(sp, SURGE_READY, SlasherCombat.SURGE_COOLDOWN_TICKS);
        SlasherEffectManager.castSurge(sp.serverLevel(), sp);
        finish(sp, stack, hand, 2, "§b§l[TRENCH SURGE] §7Absorption II + Resistance II");
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        if (!(user instanceof ServerPlayer sp)) {
            return;
        }
        int held = getUseDuration(stack, user) - timeLeft;
        InteractionHand hand = sp.getUsedItemHand();
        int severLeft = 0;
        if (SlasherCombat.fullyCharged(held)) {
            severLeft = remaining(sp, SEVER_READY, SlasherCombat.SEVER_COOLDOWN_TICKS);
            if (severLeft == 0) {
                if (sp.isPassenger()) {
                    sp.displayClientMessage(
                            Component.literal("§5Abyssal Execution §7can't be used while riding"), true);
                    return;
                }
                begin(sp, SEVER_READY, SlasherCombat.SEVER_COOLDOWN_TICKS);
                SlasherEffectManager.castSever(sp.serverLevel(), sp);
                finish(sp, stack, hand, 3, "§d§l[ABYSSAL EXECUTION]");
                return;
            }
        }

        int cleaveLeft = remaining(sp, CLEAVE_READY, SlasherCombat.CLEAVE_COOLDOWN_TICKS);
        if (cleaveLeft > 0) {
            deny(sp, severLeft > 0 ? "Abyssal Execution" : "Abyssal Cleave", severLeft > 0 ? severLeft : cleaveLeft);
            return;
        }
        begin(sp, CLEAVE_READY, SlasherCombat.CLEAVE_COOLDOWN_TICKS);
        SlasherEffectManager.castCleave(sp.serverLevel(), sp);
        finish(sp, stack, hand, 1, severLeft > 0
                ? "§5[Abyssal Cleave] §7Execution in " + seconds(severLeft)
                : "§5§l[ABYSSAL CLEAVE]");
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingUse) {
        if (!(user instanceof ServerPlayer sp)) {
            return;
        }
        int held = getUseDuration(stack, user) - remainingUse;
        if (held < 3 || remaining(sp, SEVER_READY, SlasherCombat.SEVER_COOLDOWN_TICKS) > 0) {
            return;
        }
        if (held == SlasherCombat.SEVER_CHARGE_TICKS) {
            sp.playNotifySound(ModSounds.CHARGE_READY.get(), SoundSource.PLAYERS, 0.9F, 0.8F);
            sp.displayClientMessage(Component.literal("§dAbyssal Execution armed: release"), true);
        } else if (held < SlasherCombat.SEVER_CHARGE_TICKS) {
            double a = held * 0.7;
            sp.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX() + Math.cos(a),
                    sp.getY() + 0.8, sp.getZ() + Math.sin(a), 3, 0.05, 0.1, 0.05, 0.02);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    /** Raised-blade pose for other players; first person is posed on the client. */
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    // ---- Cooldowns and feedback ----

    private static void begin(ServerPlayer sp, String key, int cooldown) {
        long now = sp.level().getGameTime();
        sp.getPersistentData().putLong(key, now + cooldown);
        sp.getPersistentData().putLong(LAST_CAST, now);
    }

    private static void finish(ServerPlayer sp, ItemStack stack, InteractionHand hand, int wear, String message) {
        sp.swing(hand, true);
        stack.hurtAndBreak(wear, sp, LivingEntity.getSlotForHand(hand));
        sp.displayClientMessage(Component.literal(message), true);
        syncStatus(sp);
    }

    private static void deny(ServerPlayer sp, String name, int left) {
        sp.displayClientMessage(Component.literal("§5" + name + " §7recharging: " + seconds(left)), true);
        sp.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5F, 0.7F);
    }

    private static String seconds(int ticks) {
        return String.format("%.1fs", ticks / 20.0F);
    }

    private static int remaining(ServerPlayer sp, String key, int max) {
        return SlasherCombat.remaining(sp.getPersistentData().getLong(key), sp.level().getGameTime(), max);
    }

    /** A kill during Abyssal Execution gives back part of its cooldown. */
    static void refundSever(ServerPlayer sp) {
        int left = remaining(sp, SEVER_READY, SlasherCombat.SEVER_COOLDOWN_TICKS);
        if (left == 0) {
            return;
        }
        long now = sp.level().getGameTime();
        // At least one tick stays, so the usual "ready" cue still fires
        int rest = Math.max(1, left - SlasherCombat.SEVER_KILL_REFUND_TICKS);
        sp.getPersistentData().putLong(SEVER_READY, now + rest);
        sp.displayClientMessage(Component.literal("§d§l[EXECUTED] §7Execution cooldown -"
                + seconds(left - rest)), true);
        syncStatus(sp);
    }

    private static void syncStatus(ServerPlayer sp) {
        PacketDistributor.sendToPlayer(sp, new CombatFxPayload(SlasherCombat.FX_STATUS,
                sp.getX(), sp.getY(), sp.getZ(), 0.0F, 0,
                remaining(sp, CLEAVE_READY, SlasherCombat.CLEAVE_COOLDOWN_TICKS),
                remaining(sp, SURGE_READY, SlasherCombat.SURGE_COOLDOWN_TICKS),
                remaining(sp, SEVER_READY, SlasherCombat.SEVER_COOLDOWN_TICKS)));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer sp)) {
            return;
        }
        long now = level.getGameTime();
        // The stack carries "Execution recharging" so every client can dim the core; no flag means armed
        boolean cooling = remaining(sp, SEVER_READY, SlasherCombat.SEVER_COOLDOWN_TICKS) > 0;
        if (cooling != stack.has(DataComponents.CUSTOM_MODEL_DATA) && !(sp.isUsingItem() && sp.getUseItem() == stack)) {
            if (cooling) {
                stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
            } else {
                stack.remove(DataComponents.CUSTOM_MODEL_DATA);
            }
        }

        if (sp.getMainHandItem() != stack && sp.getOffhandItem() != stack) {
            return;
        }
        if (now % 10 == 0) {
            syncStatus(sp);
        }
        CompoundTag data = sp.getPersistentData();
        String ready = data.getLong(SEVER_READY) == now ? "§dAbyssal Execution ready"
                : data.getLong(SURGE_READY) == now ? "§bTrench Surge ready"
                : data.getLong(CLEAVE_READY) == now ? "§5Abyssal Cleave ready" : null;
        if (ready != null) {
            sp.displayClientMessage(Component.literal(ready), true);
            sp.playNotifySound(ModSounds.CHARGE_READY.get(), SoundSource.PLAYERS, 0.35F, 1.3F);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // Durability and core-state changes must not dip the blade mid-ability
        return slotChanged || !newStack.is(oldStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Apex Abyssal Relic").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        tooltip.add(Component.literal("The trench kept one edge for itself.")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        ability(tooltip, "Right-Click: Abyssal Cleave", SlasherCombat.CLEAVE_COOLDOWN_TICKS,
                "10m void crescent: 10 magic dmg + Wither II");
        ability(tooltip, "Sneak + Right-Click: Trench Surge", SlasherCombat.SURGE_COOLDOWN_TICKS,
                "10m shockwave: 12 magic dmg, knockback, shield");
        ability(tooltip, "Hold, then release: Abyssal Execution", SlasherCombat.SEVER_COOLDOWN_TICKS,
                "Rift blink, delayed cross-slash, rift burst");
        tooltip.add(Component.literal(" Hits harder on the wounded and on bosses")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(" A kill returns 7s of its cooldown")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    private static void ability(List<Component> tooltip, String title, int cooldown, String detail) {
        tooltip.add(Component.literal(title + " (" + cooldown / 20 + "s)").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal(" " + detail).withStyle(ChatFormatting.GRAY));
    }
}
