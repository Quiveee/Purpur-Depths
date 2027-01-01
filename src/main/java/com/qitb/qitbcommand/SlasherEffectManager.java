package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server side of the Abyssal Slasher: Cleave, Trench Surge and the delayed Abyssal Execution. */
@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class SlasherEffectManager {
    private static final String IFRAMES_UNTIL = "qitb_slasher_iframes_until";
    private static final int MAGENTA = 0xD84CFF;
    private static final int CYAN = 0x22E8FF;
    private static final int MAX_SEVER_VICTIMS = 12;
    private static final double SEVER_PATH_RADIUS = 2.0;
    private static final List<Sever> PENDING = new ArrayList<>();

    static void castCleave(ServerLevel level, ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle().normalize();
        BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(look.scale(SlasherCombat.CLEAVE_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        double reach = wall.getType() == HitResult.Type.MISS
                ? SlasherCombat.CLEAVE_RANGE : eye.distanceTo(wall.getLocation());

        sendCrescent(level, sp, 5.6F, 9, 12.0F);
        send(level, SlasherCombat.FX_CRESCENT, eye.subtract(0.0, 0.4, 0.0), sp.getYRot(), MAGENTA,
                (float) reach, sp.getXRot(), 14);
        for (double d = 1.5; d <= reach; d += 1.2) {
            Vec3 p = eye.add(look.scale(d));
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y - 0.3, p.z, 3, 0.35, 0.2, 0.35, 0.04);
            level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y - 0.3, p.z, 1, 0.25, 0.15, 0.25, 0.01);
        }

        int hits = 0;
        AABB box = new AABB(eye, eye.add(look.scale(reach))).inflate(2.4);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> SabreEffectManager.canTarget(sp, e))) {
            Vec3 center = target.getBoundingBox().getCenter();
            double along = center.subtract(eye).dot(look);
            if (along < 0.0 || along > reach + 0.5) continue;
            if (eye.add(look.scale(along)).distanceTo(center) > 2.4) continue;
            if (!SabreEffectManager.clearPath(level, sp, eye, target)) continue;

            if (strike(level, sp, target, SlasherCombat.CLEAVE_DAMAGE)) {
                hits++;
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
                send(level, SlasherCombat.FX_RIFT_MARK, center, 0.0F, MAGENTA,
                        Math.max(1.0F, target.getBbWidth()), 0.0F, 7);
            }
        }
        sound(level, sp.position(), ModSounds.SIPHON_RIFT.get(), 1.1F, 0.72F);
        sound(level, sp.position(), ModSounds.SABRE_SWING.get(), 1.0F, 0.55F);
        if (hits > 0) {
            shake(sp, 0.35F, 6);
        }
    }

    static void castSurge(ServerLevel level, ServerPlayer sp) {
        Vec3 feet = sp.position();
        sendCrescent(level, sp, 6.4F, 10, 6.0F);
        send(level, SlasherCombat.FX_SURGE, feet.add(0.0, 0.1, 0.0), sp.getYRot(), CYAN,
                (float) SlasherCombat.SURGE_RADIUS, 0.0F, 18);
        shake(sp, 0.7F, 10);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2.0 * i / 24.0;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x + Math.cos(a) * 5.0, feet.y + 0.6,
                    feet.z + Math.sin(a) * 5.0, 3, 0.3, 0.4, 0.3, 0.1);
        }

        AABB area = sp.getBoundingBox().inflate(SlasherCombat.SURGE_RADIUS, 4.0, SlasherCombat.SURGE_RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> SabreEffectManager.canTarget(sp, e))) {
            Vec3 flat = new Vec3(target.getX() - feet.x, 0.0, target.getZ() - feet.z);
            // the box has corners the ring never reaches
            if (flat.length() > SlasherCombat.SURGE_RADIUS + target.getBbWidth() * 0.5) continue;
            if (!strike(level, sp, target, SlasherCombat.SURGE_DAMAGE)) continue;
            Vec3 away = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : new Vec3(1.0, 0.0, 0.0);
            target.push(away.x * 1.1, 0.45, away.z * 1.1);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        }
        sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 1));
        sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 1));
        sound(level, feet, ModSounds.RIFT_COLLAPSE.get(), 1.3F, 0.9F);
        sound(level, feet, SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 0.8F);
    }

    /** Rift blink through (or past) the aimed foe, then the delayed cross-slash and burst. */
    static void castSever(ServerLevel level, ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle().normalize();
        LivingEntity aimed = aimedTarget(level, sp, eye, look);

        Vec3 dir = look;
        double distance = SlasherCombat.SEVER_BLINK_RANGE;
        if (aimed != null) { // end up just behind the target
            Vec3 to = aimed.getBoundingBox().getCenter().subtract(sp.getBoundingBox().getCenter());
            distance = to.length() + aimed.getBbWidth() * 0.5 + 1.6;
            dir = to.normalize();
        } else if (sp.onGround() && look.y < 0.0) { // looking down must not stop the blink dead
            Vec3 flat = new Vec3(look.x, 0.0, look.z);
            if (flat.lengthSqr() > 1.0E-4) dir = flat.normalize();
        }

        Vec3 half = new Vec3(0.0, sp.getBbHeight() * 0.5, 0.0);
        Vec3 from = sp.position().add(half);
        Vec3 dest = blinkDestination(level, sp, dir, distance);
        Vec3 to = dest.add(half);

        List<LivingEntity> victims = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                new AABB(from, to).inflate(SEVER_PATH_RADIUS + 2.0),
                e -> {
                    if (!SabreEffectManager.canTarget(sp, e)) return false;
                    Vec3 center = e.getBoundingBox().getCenter();
                    Vec3 near = closestOnSegment(center, from, to);
                    return near.distanceTo(center) <= SEVER_PATH_RADIUS + e.getBbWidth() * 0.5
                            && SabreEffectManager.clearPath(level, sp, near, e);
                }));
        victims.sort(Comparator.comparingDouble(e -> e.distanceToSqr(from)));
        if (aimed != null) {
            victims.remove(aimed);
            victims.addFirst(aimed);
        }
        if (victims.size() > MAX_SEVER_VICTIMS) {
            victims.subList(MAX_SEVER_VICTIMS, victims.size()).clear();
        }

        sp.teleportTo(dest.x, dest.y, dest.z);
        sp.setDeltaMovement(Vec3.ZERO);
        sp.hurtMarked = true;
        sp.resetFallDistance();
        sp.getPersistentData().putLong(IFRAMES_UNTIL, level.getGameTime() + SlasherCombat.SEVER_IFRAME_TICKS);

        Vec3 path = to.subtract(from);
        double length = path.length();
        if (length > 0.5) {
            float yaw = (float) Math.toDegrees(Math.atan2(-path.x, path.z));
            float pitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(path.y / length, -1.0, 1.0)));
            send(level, SlasherCombat.FX_BLINK, from, yaw, CYAN, (float) length, pitch, 12);
        }
        PacketDistributor.sendToPlayer(sp, new CombatFxPayload(SlasherCombat.FX_SEVER_POSE,
                to.x, to.y, to.z, 0.0F, 0, 0.0F, 0.0F, SlasherCombat.SLASH_DELAY_TICKS));

        for (LivingEntity victim : victims) {
            // Pinned long enough for the slash to read
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    SlasherCombat.BURST_DELAY_TICKS, 3));
            send(level, SlasherCombat.FX_RIFT_MARK, victim.getBoundingBox().getCenter(), 0.0F, CYAN,
                    Math.max(1.2F, victim.getBbHeight()), 0.0F, SlasherCombat.SLASH_DELAY_TICKS);
        }
        PENDING.add(new Sever(level, sp.getUUID(), victims, from, from.lerp(to, 0.5).subtract(half), sp.getYRot()));
        sound(level, from, ModSounds.TRENCH_DASH.get(), 1.2F, 0.75F);
        sound(level, to, ModSounds.SABRE_SWING.get(), 1.0F, 0.5F);
    }

    /** Ribbon and spark for an ordinary blade hit. */
    static void meleeImpact(ServerLevel level, LivingEntity attacker, LivingEntity target) {
        double y = target.getY() + target.getBbHeight() * 0.6;
        send(level, SlasherCombat.FX_CROSS, new Vec3(target.getX(), y, target.getZ()), attacker.getYRot(),
                CYAN, 0.9F, 1.0F, 6); // intensity 1 = single cut
        if (attacker.isInWater() || target.isInWater()) {
            sound(level, target.position(), ModSounds.SABRE_UNDERWATER_HIT.get(), 0.9F, 0.75F);
            level.sendParticles(ParticleTypes.BUBBLE, target.getX(), y, target.getZ(), 14, 0.3, 0.3, 0.3, 0.15);
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), y, target.getZ(), 8, 0.2, 0.2, 0.2, 0.08);
    }

    static void swingRibbon(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        sendCrescent(level, sp, 4.4F, 8, sp.getRandom().nextBoolean() ? 18.0F : -18.0F);
        sound(level, sp.position(), ModSounds.SABRE_SWING.get(), 0.8F, 0.68F + sp.getRandom().nextFloat() * 0.08F);
    }

    /** The sweeping crescent ribbon shared with the Void-Trench Sabre; tilt is in degrees. */
    private static void sendCrescent(ServerLevel level, ServerPlayer sp, float scale, int ticks, float tilt) {
        send(level, SabreCombat.CRESCENT_FX, new Vec3(sp.getX(), sp.getY() + sp.getEyeHeight() * 0.75, sp.getZ()),
                sp.getYRot(), SabreCombat.CRESCENT_COLOR_PURPLE, scale, tilt, ticks);
    }

    static void shake(ServerPlayer sp, float strength, int duration) {
        PacketDistributor.sendToPlayer(sp, new CombatFxPayload(2, sp.getX(), sp.getY(), sp.getZ(),
                0.0F, 0, 0.0F, strength, duration));
    }

    private static void send(ServerLevel level, int type, Vec3 at, float yaw, int color,
                             float scale, float intensity, int duration) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 48.0,
                new CombatFxPayload(type, at.x, at.y, at.z, yaw, color, scale, intensity, duration));
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Ability damage must not be swallowed by the invulnerability window of an earlier hit. */
    private static boolean strike(ServerLevel level, ServerPlayer sp, LivingEntity target, float damage) {
        target.invulnerableTime = 0;
        return target.hurt(level.damageSources().indirectMagic(sp, sp), damage);
    }

    /** The nearest foe the crosshair is on (with a little forgiveness), in line of sight. */
    private static LivingEntity aimedTarget(ServerLevel level, ServerPlayer sp, Vec3 eye, Vec3 look) {
        Vec3 end = eye.add(look.scale(SlasherCombat.SEVER_AIM_RANGE));
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(2.0),
                ex -> SabreEffectManager.canTarget(sp, ex))) {
            double distance = e.distanceToSqr(eye);
            if (distance < bestDistance && e.getBoundingBox().inflate(0.6).clip(eye, end).isPresent()
                    && SabreEffectManager.clearPath(level, sp, eye, e)) {
                best = e;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Walks the player's own hitbox forward, so the blink can never pass through blocks. */
    private static Vec3 blinkDestination(ServerLevel level, ServerPlayer sp, Vec3 dir, double distance) {
        int steps = Mth.ceil(distance / 0.4); // shorter than the hitbox is wide: nothing slips between steps
        Vec3 step = dir.scale(distance / steps);
        Vec3 current = sp.position();
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        for (int i = 0; i < steps; i++) {
            Vec3 next = current.add(step);
            if (fits(level, sp, next)) {
                current = next;
            } else if (fits(level, sp, current.add(up)) && fits(level, sp, next.add(up))) {
                current = next.add(up); // ledge
            } else {
                break;
            }
        }
        return current;
    }

    private static boolean fits(ServerLevel level, ServerPlayer sp, Vec3 feet) {
        AABB box = sp.getBoundingBox().move(feet.subtract(sp.position()));
        return level.noCollision(sp, box) && level.getWorldBorder().isWithinBounds(box);
    }

    private static Vec3 closestOnSegment(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lengthSqr = ab.lengthSqr();
        if (lengthSqr < 1.0E-6) return a;
        return a.add(ab.scale(Mth.clamp(point.subtract(a).dot(ab) / lengthSqr, 0.0, 1.0)));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!PENDING.isEmpty()) {
            PENDING.removeIf(sever -> !sever.tick());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        PENDING.clear();
    }

    /** Abyssal Execution i-frames. /kill and the void still get through. */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && SlasherCombat.remaining(sp.getPersistentData().getLong(IFRAMES_UNTIL),
                        sp.level().getGameTime(), SlasherCombat.SEVER_IFRAME_TICKS) > 0) {
            event.setCanceled(true);
        }
    }

    private static final class Sever {
        private final ServerLevel level;
        private final UUID ownerId;
        private final List<LivingEntity> victims;
        private final Vec3 origin;
        private final Vec3 midpoint;
        private final float yaw;
        private int age;
        private boolean refunded;

        Sever(ServerLevel level, UUID ownerId, List<LivingEntity> victims, Vec3 origin, Vec3 midpoint, float yaw) {
            this.level = level;
            this.ownerId = ownerId;
            this.victims = victims;
            this.origin = origin;
            this.midpoint = midpoint;
            this.yaw = yaw;
        }

        /** Returns false once finished, or if the caster died, left or changed dimension. */
        boolean tick() {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
            if (owner == null || !owner.isAlive() || owner.level() != level) {
                return false;
            }
            age++;
            if (age == SlasherCombat.SLASH_DELAY_TICKS) {
                slash(owner);
            }
            if (age < SlasherCombat.BURST_DELAY_TICKS) {
                return true;
            }
            burst(owner);
            return false;
        }

        private boolean present(LivingEntity e) {
            return e.isAlive() && !e.isRemoved() && e.level() == level && e.distanceToSqr(origin) < 32.0 * 32.0;
        }

        private void slash(ServerPlayer owner) {
            boolean executed = false;
            boolean hit = false;
            for (LivingEntity victim : victims) {
                if (!present(victim)) continue;
                Vec3 center = victim.getBoundingBox().getCenter();
                boolean boss = victim.getType().is(Tags.EntityTypes.BOSSES)
                        || SlasherCombat.bossSized(victim.getMaxHealth());
                boolean execute = SlasherCombat.executes(victim.getHealth(), victim.getMaxHealth());
                float damage = SlasherCombat.slashDamage(victim.getHealth(), victim.getMaxHealth(), boss);
                send(level, SlasherCombat.FX_CROSS, center, yaw, MAGENTA,
                        Math.max(1.8F, victim.getBbHeight() * 1.2F), 0.0F, 14);
                if (strike(level, owner, victim, damage)) {
                    hit = true;
                    executed |= execute;
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z,
                            2, 0.3, 0.3, 0.3, 0.0);
                    if (victim.isDeadOrDying()) refund(owner);
                }
            }
            if (hit) {
                sound(level, owner.position(), ModSounds.VOID_EXECUTION.get(), 1.3F, 0.9F);
                shake(owner, 0.6F, 8);
            }
            if (executed && !refunded) { // a kill already reported itself, with the cooldown it returned
                owner.displayClientMessage(Component.literal("§d§l[EXECUTED]"), true);
            }
        }

        private void burst(ServerPlayer owner) {
            // Centre on the primary target if there was one, even if the slash just killed it
            Vec3 at = !victims.isEmpty() && victims.getFirst().level() == level
                    && victims.getFirst().distanceToSqr(origin) < 32.0 * 32.0
                    ? victims.getFirst().position() : midpoint;
            Vec3 core = at.add(0.0, 1.0, 0.0);
            send(level, SlasherCombat.FX_BURST, at, yaw, MAGENTA,
                    (float) SlasherCombat.SEVER_BURST_RADIUS, 0.0F, 22);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, 60, 0.4, 0.5, 0.4, 0.35);
            sound(level, at, ModSounds.RIFT_COLLAPSE.get(), 1.5F, 0.65F);
            sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, 0.55F, 0.8F);
            shake(owner, 1.0F, 14);

            double radius = SlasherCombat.SEVER_BURST_RADIUS;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(core, core).inflate(radius), e -> SabreEffectManager.canTarget(owner, e))) {
                if (target.getBoundingBox().getCenter().distanceTo(core) > radius + target.getBbWidth() * 0.5
                        || !SabreEffectManager.clearPath(level, owner, core, target)) {
                    continue;
                }
                if (!strike(level, owner, target, SlasherCombat.BURST_DAMAGE)) continue;
                if (target.isDeadOrDying()) refund(owner);
                Vec3 flat = new Vec3(target.getX() - at.x, 0.0, target.getZ() - at.z);
                Vec3 away = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : Vec3.ZERO;
                double give = 1.0 - Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
                target.push(away.x * 1.2 * give, 0.5 * give, away.z * 1.2 * give);
                target.hurtMarked = true;
            }
        }

        private void refund(ServerPlayer owner) {
            if (refunded) return;
            refunded = true;
            AbyssalSlasherItem.refundSever(owner);
        }
    }

    private SlasherEffectManager() {
    }
}
