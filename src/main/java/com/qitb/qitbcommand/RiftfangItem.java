package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

public class RiftfangItem extends Item {
    private static final DustParticleOptions FRENZY_DUST = new DustParticleOptions(new Vector3f(0.86F, 0.18F, 0.24F), 1.1F);
    private static final double REND_RANGE = 10.0;

    public RiftfangItem() {
        super(new Item.Properties()
                .stacksTo(1)
                .durability(1200)
                .rarity(Rarity.EPIC)
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.3F)));
    }

    static boolean isFrenzy(LivingEntity target, LivingEntity attacker) {
        return target.getHealth() <= target.getMaxHealth() * 0.5F || attacker.isInWaterOrRain();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel sl) {
            double hitY = target.getY() + target.getBbHeight() * 0.6;
            if (isFrenzy(target, attacker) && attacker instanceof ServerPlayer sp) {
                // The melee hit just started invulnerability frames, which would swallow the bonus
                target.invulnerableTime = 0;
                target.hurt(sl.damageSources().playerAttack(sp), 4.0F);
                sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 0, true, false));
                sl.sendParticles(FRENZY_DUST, target.getX(), hitY, target.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
                sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9F, 0.95F);
            } else {
                sl.sendParticles(ParticleTypes.SPLASH, target.getX(), hitY, target.getZ(), 8, 0.25, 0.25, 0.25, 0.08);
            }
            PacketDistributor.sendToPlayersNear(sl, null, target.getX(), hitY, target.getZ(), 24.0,
                    new CombatFxPayload(0, target.getX(), hitY, target.getZ(), attacker.getYRot(), 12599551, 1.4F, 0.0F, 5));
        }
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown()) {
                riftRend(sp.serverLevel(), sp, stack);
            } else {
                sharkLunge(sp.serverLevel(), sp, stack);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void sharkLunge(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
        Vec3 look = sp.getLookAngle().normalize();
        double power = sp.isInWater() ? 1.85 : 1.25;
        sp.setDeltaMovement(look.x * power, Math.max(0.28, look.y * power * 0.6), look.z * power);
        sp.hurtMarked = true;
        sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.9F, 1.2F);
        RiftfangEffectManager.spawnWake(sl, sp, look);
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 32.0,
                new CombatFxPayload(1, sp.getX(), sp.getY() + 1.0, sp.getZ(), sp.getYRot(), 12599551, 3.5F, 0.0F, 10));
        PacketDistributor.sendToPlayersNear(sl, null, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40.0,
                new CombatFxPayload(2, sp.getX(), sp.getY() + 1.0, sp.getZ(), 0.0F, 0, 0.0F, 0.85F, 8));

        AABB box = sp.getBoundingBox().inflate(2.8, 1.5, 2.8).move(look.scale(1.6));
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, ex -> ex != sp && ex.isAlive())) {
            e.hurt(sl.damageSources().playerAttack(sp), 8.0F);
            e.push(look.x * 1.1, 0.35, look.z * 1.1);
            e.hurtMarked = true;
        }
        sp.getCooldowns().addCooldown(this, 70);
        stack.hurtAndBreak(2, sp, EquipmentSlot.MAINHAND);
    }

    private void riftRend(ServerLevel sl, ServerPlayer sp, ItemStack stack) {
        LivingEntity target = findPrey(sl, sp);
        if (target == null) {
            // No cost and no cooldown on a whiff
            sp.displayClientMessage(Component.literal("§5[RIFT REND] §7No prey in reach"), true);
            return;
        }

        sl.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.6F);
        Vec3 spot = findBlinkSpot(sl, sp, target);
        if (spot != null) {
            Vec3 aim = target.getBoundingBox().getCenter().subtract(spot.add(0.0, 1.62, 0.0));
            float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
            float pitch = (float) Math.toDegrees(-Math.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z)));
            sp.teleportTo(sl, spot.x, spot.y, spot.z, yaw, pitch);
            sp.setDeltaMovement(Vec3.ZERO);
            sp.hurtMarked = true;
            sp.resetFallDistance();
        }
        // With no safe spot the player stays put, but the rift still opens

        RiftfangEffectManager.spawnRend(sl, sp, target);
        sl.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.9F, 1.6F);
        double y = target.getY() + target.getBbHeight() * 0.55;
        PacketDistributor.sendToPlayersNear(sl, null, target.getX(), y, target.getZ(), 32.0,
                new CombatFxPayload(1, target.getX(), y, target.getZ(), sp.getYRot(), 12599551, 2.5F, 0.0F, 30));
        sp.displayClientMessage(Component.literal("§5§l[RIFT REND] §fThe rift takes hold!"), true);
        sp.getCooldowns().addCooldown(this, 130);
        stack.hurtAndBreak(3, sp, EquipmentSlot.MAINHAND);
    }

    /** Nearest visible enemy within range, inside a 60 degree half-angle cone. */
    private static LivingEntity findPrey(ServerLevel sl, ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle();
        return sl.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(REND_RANGE),
                        e -> isEnemy(sp, e)
                                && sp.distanceToSqr(e) <= REND_RANGE * REND_RANGE
                                && look.dot(e.getBoundingBox().getCenter().subtract(eye).normalize()) > 0.5
                                && sp.hasLineOfSight(e))
                .stream()
                .min(Comparator.comparingDouble((LivingEntity e) -> sp.distanceToSqr(e)))
                .orElse(null);
    }

    private static boolean isEnemy(ServerPlayer sp, LivingEntity e) {
        if (e == sp || !e.isAlive() || e.isSpectator() || sp.isAlliedTo(e)) {
            return false;
        }
        if (e instanceof OwnableEntity pet && sp.getUUID().equals(pet.getOwnerUUID())) {
            return false;
        }
        if (e instanceof Player other) {
            return !other.isCreative() && sp.canHarmPlayer(other);
        }
        return e instanceof Enemy || (e instanceof Mob mob && mob.getTarget() == sp);
    }

    /** Behind the prey if possible, then beside it, then just short of it. */
    private static Vec3 findBlinkSpot(ServerLevel sl, ServerPlayer sp, LivingEntity target) {
        Vec3 delta = target.position().subtract(sp.position());
        Vec3 forward = new Vec3(delta.x, 0.0, delta.z);
        if (forward.lengthSqr() < 0.001) {
            forward = new Vec3(0.0, 0.0, 1.0);
        }
        forward = forward.normalize();
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
        double gap = (target.getBbWidth() + sp.getBbWidth()) * 0.5 + 0.6;
        Vec3[] offsets = {
                forward.scale(gap), forward.scale(gap + 1.0), side.scale(gap), side.scale(-gap), forward.scale(-gap)
        };
        for (Vec3 offset : offsets) {
            for (int lift = 0; lift <= 1; lift++) {
                Vec3 spot = target.position().add(offset).add(0.0, lift, 0.0);
                if (isSafe(sl, sp, target, spot)) {
                    return spot;
                }
            }
        }
        return null;
    }

    private static boolean isSafe(ServerLevel sl, ServerPlayer sp, LivingEntity target, Vec3 spot) {
        // Standing size, so releasing sneak after the blink cannot wedge the player
        AABB box = sp.getDimensions(Pose.STANDING).makeBoundingBox(spot);
        if (!sl.getWorldBorder().isWithinBounds(box) || !sl.noCollision(sp, box)) {
            return false;
        }
        if (sl.getBlockStates(box).anyMatch(s -> s.is(BlockTags.FIRE) || s.getFluidState().is(FluidTags.LAVA))) {
            return false;
        }
        // No wall between the prey and the landing spot
        return sl.clip(new ClipContext(target.getBoundingBox().getCenter(), box.getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getType() == HitResult.Type.MISS;
    }

    /** Repairs the Riftfang in hand, or the first one in the inventory if it was swapped away. */
    static void repair(ServerPlayer player, int amount) {
        ItemStack stack = player.getMainHandItem();
        for (int i = 0; !(stack.getItem() instanceof RiftfangItem) && i < player.getInventory().getContainerSize(); i++) {
            stack = player.getInventory().getItem(i);
        }
        if (stack.getItem() instanceof RiftfangItem) {
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - amount));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Frenzy: +4.0 dmg in water or below 50% HP").withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("Right-Click: Shark Lunge dash slash").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Sneak + Right-Click: Rift Rend blink strike").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Delayed tear: 10 dmg (13 in Frenzy), a kill repairs 3").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal("Trophy drop from the Rift Shark").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
