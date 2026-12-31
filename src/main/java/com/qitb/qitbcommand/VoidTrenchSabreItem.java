package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

public class VoidTrenchSabreItem extends SwordItem {
    public static final ResourceLocation SLIPSTREAM_MINING_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "void_sabre_submerged_mining");

    public static final int SIPHON_COOLDOWN_TICKS = 100; // 5s
    public static final int DASH_COOLDOWN_TICKS = 160;   // 8s

    // Each ability has its own timer: the vanilla item cooldown would lock both at once
    private static final String SIPHON_READY = "qitb_sabre_siphon_ready";
    private static final String DASH_READY = "qitb_sabre_dash_ready";
    private static final String LAST_CAST = "qitb_sabre_last_cast";
    private static final String LAST_SWING = "qitb_sabre_last_swing";
    private static final String LAST_WHOOSH = "qitb_sabre_last_whoosh";
    private static final String COMBO_CAST = "qitb_sabre_combo_cast";
    private static final String COMBO_AT = "qitb_sabre_combo_at";
    private static final String METER_SENT = "qitb_sabre_meter_sent";

    public VoidTrenchSabreItem(Properties properties) {
        // Iron-tier base: 1 (base) + 2 (iron) + 3 = 6 attack damage; 4.0 - 2.4 = 1.6 attack speed
        super(Tiers.IRON, properties.rarity(Rarity.RARE).attributes(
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
        if (attacker instanceof ServerPlayer sp) {
            SabreEffectManager.chargeFromMelee(sp, target);
        }
        if (attacker.level() instanceof ServerLevel sl) {
            double y = target.getY() + target.getBbHeight() * 0.6;
            PacketDistributor.sendToPlayersNear(sl, null, target.getX(), y, target.getZ(), 24.0,
                    new CombatFxPayload(4, target.getX(), y, target.getZ(), attacker.getYRot(),
                            SabreEffectManager.PURPLE, 1.5F, 0.0F, 7));
            if (attacker.isInWater() || target.isInWater()) {
                sl.playSound(null, target.blockPosition(), ModSounds.SABRE_UNDERWATER_HIT.get(),
                        SoundSource.PLAYERS, 1.0F, 0.95F + sl.random.nextFloat() * 0.12F);
                sl.sendParticles(ParticleTypes.BUBBLE, target.getX(), y, target.getZ(), 16, 0.3, 0.3, 0.3, 0.15);
                sl.sendParticles(ParticleTypes.BUBBLE_POP, target.getX(), y, target.getZ(), 8, 0.35, 0.35, 0.35, 0.02);
            }
            sl.sendParticles(SabreEffectManager.PURPLE_DUST, target.getX(), y, target.getZ(), 8, 0.25, 0.25, 0.25, 0.0);
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    @SuppressWarnings("removal")
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity instanceof ServerPlayer sp) {
            playWhoosh(sp);
        }
        return false;
    }

    private static void playWhoosh(ServerPlayer sp) {
        CompoundTag data = sp.getPersistentData();
        long now = sp.level().getGameTime();
        long sinceSwing = now - data.getLong(LAST_SWING);
        data.putLong(LAST_SWING, now);
        if (now - data.getLong(LAST_CAST) <= 1) {
            return; // the ability has its own sound
        }
        // Holding attack on a block swings every tick; that is mining, not slashing
        if (sinceSwing >= 0 && sinceSwing < 4
                && sp.pick(sp.blockInteractionRange(), 0.0F, false).getType() == HitResult.Type.BLOCK) {
            return;
        }
        long sinceWhoosh = now - data.getLong(LAST_WHOOSH);
        if (sinceWhoosh >= 0 && sinceWhoosh < 5) {
            return;
        }
        data.putLong(LAST_WHOOSH, now);
        sp.level().playSound(null, sp.blockPosition(), ModSounds.SABRE_SWING.get(), SoundSource.PLAYERS,
                0.7F, 0.94F + sp.getRandom().nextFloat() * 0.14F);
        float tilt = sp.getRandom().nextBoolean() ? 16.0F : -16.0F;
        sendCrescent(sp, SabreCombat.CRESCENT_MELEE_SCALE, SabreCombat.CRESCENT_MELEE_TICKS, tilt);
    }

    private static void sendCrescent(ServerPlayer sp, float scale, int ticks, float tilt) {
        double x = sp.getX();
        double y = sp.getY() + sp.getEyeHeight() * 0.75D;
        double z = sp.getZ();
        PacketDistributor.sendToPlayersNear(sp.serverLevel(), null, x, y, z, 28.0D,
                new CombatFxPayload(SabreCombat.CRESCENT_FX, x, y, z, sp.getYRot(),
                        SabreCombat.CRESCENT_COLOR_CYAN, scale, tilt, ticks));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) {
            // The server swings the arm only when an ability actually fires
            return InteractionResultHolder.consume(stack);
        }

        boolean dash = sp.isShiftKeyDown();
        long now = sp.level().getGameTime();
        CompoundTag data = sp.getPersistentData();
        int step = 0;
        if (!dash) {
            step = SabreCombat.nextStep(data.getInt(COMBO_CAST), now - data.getLong(COMBO_AT));
            if (step == SabreCombat.TOO_SOON) {
                return InteractionResultHolder.consume(stack);
            }
        }
        String name = dash ? "Trench Dash" : "Siphon Rift";
        String key = dash ? DASH_READY : SIPHON_READY;
        int cooldown = dash ? DASH_COOLDOWN_TICKS : SIPHON_COOLDOWN_TICKS;
        if (HadalRiftArmorItem.hasFullSet(sp)) {
            cooldown = Math.max(10, Math.round(cooldown * 0.30F)); // 70% shorter with full Hadal set
        }

        // Follow-up rift steps ignore the cooldown, which keeps running from the latest cast
        int left = step > 0 ? 0 : remaining(sp, key, cooldown);
        if (left > 0) {
            sp.displayClientMessage(Component.literal(
                    "§5" + name + " §7recharging: " + String.format("%.1f", left / 20.0F) + "s"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (dash && sp.isPassenger()) {
            sp.displayClientMessage(Component.literal("§5Trench Dash §7can't be used while riding"), true);
            return InteractionResultHolder.fail(stack);
        }

        data.putLong(key, now + cooldown);
        data.putLong(LAST_CAST, now);
        if (dash) {
            SabreEffectManager.startDash(sp.serverLevel(), sp);
            sendCrescent(sp, SabreCombat.CRESCENT_DASH_SCALE, SabreCombat.CRESCENT_FINISHER_TICKS, 10.0F);
        } else {
            data.putInt(COMBO_CAST, step + 1);
            data.putLong(COMBO_AT, now);
            SabreEffectManager.castSiphon(sp.serverLevel(), sp, step);
            boolean finisher = step >= SabreCombat.COMBO_STEPS - 1;
            sendCrescent(sp, finisher ? SabreCombat.CRESCENT_FINISHER_SCALE : 4.0F,
                    finisher ? SabreCombat.CRESCENT_FINISHER_TICKS : 8, finisher ? 24.0F : 14.0F);
        }
        sp.swing(hand, true);
        if (dash || step == 0) { // a whole combo costs the same durability as one rift
            stack.hurtAndBreak(dash ? 2 : 1, sp, LivingEntity.getSlotForHand(hand));
        }
        showCooldownSweep(sp);
        return InteractionResultHolder.consume(stack);
    }

    /** The vanilla sweep blocks right-click, so it only shows while neither ability is usable. */
    private void showCooldownSweep(ServerPlayer sp) {
        int siphon = comboOpen(sp) ? 0 : remaining(sp, SIPHON_READY, SIPHON_COOLDOWN_TICKS);
        int wait = Math.min(siphon, remaining(sp, DASH_READY, DASH_COOLDOWN_TICKS));
        if (wait > 0) {
            sp.getCooldowns().addCooldown(this, wait);
        }
    }

    private static boolean comboOpen(ServerPlayer sp) {
        CompoundTag data = sp.getPersistentData();
        return SabreCombat.comboOpen(data.getInt(COMBO_CAST), sp.level().getGameTime() - data.getLong(COMBO_AT));
    }

    /** Sends the HUD state when it changes, plus once a second in case the client lost it. */
    private static void syncMeter(ServerPlayer sp, long now) {
        CompoundTag data = sp.getPersistentData();
        int charge = SabreEffectManager.charge(sp);
        boolean open = comboOpen(sp);
        int cast = open ? data.getInt(COMBO_CAST) : 0;
        int windowLeft = open ? (int) (SabreCombat.COMBO_WINDOW_TICKS - (now - data.getLong(COMBO_AT))) : 0;
        int state = charge * SabreCombat.COMBO_STEPS + cast;
        if (data.contains(METER_SENT) && data.getInt(METER_SENT) == state && now % 20 != 0) {
            return;
        }
        data.putInt(METER_SENT, state);
        PacketDistributor.sendToPlayer(sp, new CombatFxPayload(8, sp.getX(), sp.getY(), sp.getZ(),
                0.0F, 0, cast, charge, windowLeft));
    }

    private static int remaining(ServerPlayer sp, String key, int max) {
        long left = sp.getPersistentData().getLong(key) - sp.level().getGameTime();
        return left > 0 && left <= max ? (int) left : 0;
    }

    /** A Void Execution kill hands Siphon Rift back immediately. */
    static void resetSiphon(ServerPlayer sp) {
        sp.getPersistentData().remove(SIPHON_READY);
        sp.getCooldowns().removeCooldown(ModItems.VOID_TRENCH_SABRE.get());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof ServerPlayer held && (held.getMainHandItem() == stack || held.getOffhandItem() == stack)) {
            long now = level.getGameTime();
            syncMeter(held, now);
            CompoundTag data = held.getPersistentData();
            // The combo just lapsed, so the rift is now really on cooldown
            if (data.getInt(COMBO_CAST) < SabreCombat.COMBO_STEPS
                    && now - data.getLong(COMBO_AT) == SabreCombat.COMBO_WINDOW_TICKS + 1) {
                showCooldownSweep(held);
            }
        }
        if (selected && entity instanceof ServerPlayer sp) {
            long now = level.getGameTime();
            if (sp.getPersistentData().getLong(SIPHON_READY) == now) {
                sp.displayClientMessage(Component.literal("§dSiphon Rift ready"), true);
            } else if (sp.getPersistentData().getLong(DASH_READY) == now) {
                sp.displayClientMessage(Component.literal("§dTrench Dash ready"), true);
            }
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // Durability changes must not dip the blade in the middle of an ability
        return slotChanged || !newStack.is(oldStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Full Hadal Set: -70% ability cooldowns").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Slipstream Edge: underwater mining & Dolphin's Grace on hit")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Right-Click: Siphon Rift, 3-hit combo (5s)")
                .withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal(" 8m waves that pull and steal air: 4, 4, then 6 magic dmg")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Sneak + Right-Click: Trench Dash (8s)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal(" 5 dmg lunge, untouchable for 0.5s")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Void Charge: hits fill the meter, idling drains it")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Void Execution: full meter + dash a siphoned foe, +6 to +14")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal(" More on wounded prey; a kill resets Siphon Rift")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
