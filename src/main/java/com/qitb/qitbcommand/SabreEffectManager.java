package com.qitb.qitbcommand;

import com.mojang.math.Transformation;
import com.qitb.qitbcommand.network.CombatFxPayload;
import com.qitb.qitbcommand.network.RiftPullPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Server side of the Void-Trench Sabre: charge meter, rift combo, pulls, air tethers, void marks and the dash. */
@EventBusSubscriber(modid = QitBCommandMod.MODID)
public class SabreEffectManager {
    static final int PURPLE = 0x9B4DFF;
    static final DustParticleOptions PURPLE_DUST = new DustParticleOptions(new Vector3f(0.61F, 0.30F, 1.0F), 1.0F);
    private static final DustParticleOptions DEEP_DUST = new DustParticleOptions(new Vector3f(0.37F, 0.20F, 0.56F), 0.8F);
    private static final DustParticleOptions AIR_DUST = new DustParticleOptions(new Vector3f(0.94F, 0.82F, 1.0F), 1.2F);

    private static final double SIPHON_RANGE = 8.0;
    // The three rift steps: cut, backhand, collapse
    private static final float[] STEP_DAMAGE = {4.0F, 4.0F, 6.0F};
    private static final double[] STEP_PULL = {3.0, 1.5, 3.0};
    private static final int[] STEP_AIR = {60, 30, 30}; // 30 = 1 bubble
    private static final float[] STEP_ROLL = {0.38F, -0.38F, 0.0F}; // keep in step with CombatFxClient
    private static final double[] STEP_WIDTH = {1.0, 1.0, 1.35}; // keep in step with CombatFxClient
    private static final int[] STEP_FX = {3, 9, 10};
    private static final float SIPHON_DAMAGE_PER_EXTRA = 0.5F;
    private static final float SIPHON_EXTRA_CAP = 2.0F;
    private static final double PLAYER_PULL_IMPULSE = 0.12;
    private static final int MARK_TICKS = 100;
    private static final float DASH_DAMAGE = 5.0F;
    private static final float EXECUTE_BONUS = 6.0F;
    private static final float EXECUTE_MISSING_HEALTH_BONUS = 8.0F;

    private static final String FX_TAG = "qitb_sabre_fx";
    private static final String MARK_UNTIL = "qitb_void_mark_until";
    private static final String MARK_OWNER = "qitb_void_mark_owner";
    private static final String CHARGE = "qitb_sabre_charge";
    private static final String CHARGE_AT = "qitb_sabre_charge_at";
    private static final String SWING_STRENGTH = "qitb_sabre_swing_strength";
    private static final String IFRAMES_UNTIL = "qitb_sabre_iframes_until";
    private static final List<Effect> EFFECTS = new ArrayList<>();

    static void castSiphon(ServerLevel level, ServerPlayer owner, int step) {
        Vec3 eye = owner.getEyePosition();
        Vec3 look = owner.getLookAngle().normalize();
        BlockHitResult wall = level.clip(new ClipContext(eye, eye.add(look.scale(SIPHON_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        double reach = wall.getType() == HitResult.Type.MISS ? SIPHON_RANGE : eye.distanceTo(wall.getLocation());

        EFFECTS.add(new RiftWave(level, owner, eye, look, reach, step));
        boolean finisher = step == SabreCombat.COMBO_STEPS - 1;
        level.playSound(null, owner.blockPosition(),
                finisher ? ModSounds.RIFT_COLLAPSE.get() : ModSounds.SIPHON_RIFT.get(),
                SoundSource.PLAYERS, finisher ? 1.3F : 1.1F, step == 1 ? 1.18F : 1.0F);
        if (finisher) {
            shake(owner, 0.5F, 8);
        }
        // First-person pose for this step
        PacketDistributor.sendToPlayer(owner,
                new CombatFxPayload(11, eye.x, eye.y, eye.z, 0.0F, 0, step, 0.0F, 8));
        Vec3 origin = eye.subtract(0.0, 0.45, 0.0);
        // For the rift wave the intensity field carries the pitch
        sendFx(level, STEP_FX[step], origin, owner.getYRot(), PURPLE, (float) reach, owner.getXRot(), 14);
    }

    static void startDash(ServerLevel level, ServerPlayer owner) {
        owner.getPersistentData().putLong(IFRAMES_UNTIL, level.getGameTime() + SabreCombat.DASH_IFRAME_TICKS);
        EFFECTS.add(new Dash(level, owner));
        level.playSound(null, owner.blockPosition(), ModSounds.TRENCH_DASH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        Vec3 origin = owner.position().add(0.0, owner.getBbHeight() * 0.45, 0.0);
        sendFx(level, 7, origin, owner.getYRot(), PURPLE, 6.0F, owner.getXRot(), 10);
        PacketDistributor.sendToPlayer(owner,
                new CombatFxPayload(6, origin.x, origin.y, origin.z, 0.0F, 0, 0.0F, 0.0F, 10));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (Effect effect : new ArrayList<>(EFFECTS)) {
            effect.age++;
            if (!effect.tick()) {
                effect.discard();
                EFFECTS.remove(effect);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        EFFECTS.forEach(Effect::discard);
        EFFECTS.clear();
    }

    /** Effect displays that were saved with a chunk (crash, unload) must never come back. */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(FX_TAG)) {
            event.setCanceled(true);
        }
    }

    /** Trench Dash i-frames. /kill and the void still get through. */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && SabreCombat.invulnerable(sp.getPersistentData().getLong(IFRAMES_UNTIL), sp.level().getGameTime())) {
            event.setCanceled(true);
        }
    }

    /** The swing strength is read here because it has been reset by the time the hit lands. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getPersistentData().putFloat(SWING_STRENGTH, sp.getAttackStrengthScale(0.5F));
        }
    }

    static void chargeFromMelee(ServerPlayer owner, LivingEntity target) {
        if (isFoe(owner, target)) {
            addCharge(owner, SabreCombat.meleeCharge(owner.getPersistentData().getFloat(SWING_STRENGTH)));
        }
    }

    static int charge(ServerPlayer owner) {
        CompoundTag data = owner.getPersistentData();
        return SabreCombat.decayed(data.getInt(CHARGE), owner.level().getGameTime() - data.getLong(CHARGE_AT));
    }

    private static void setCharge(ServerPlayer owner, int value) {
        owner.getPersistentData().putInt(CHARGE, value);
        owner.getPersistentData().putLong(CHARGE_AT, owner.level().getGameTime());
    }

    private static void addCharge(ServerPlayer owner, int amount) {
        if (amount <= 0) {
            return;
        }
        int before = charge(owner);
        int after = SabreCombat.gain(before, amount);
        setCharge(owner, after);
        if (before < SabreCombat.EXECUTE_COST && after >= SabreCombat.EXECUTE_COST) {
            owner.level().playSound(null, owner.blockPosition(), ModSounds.CHARGE_READY.get(),
                    SoundSource.PLAYERS, 0.8F, 1.0F);
            owner.displayClientMessage(Component.literal("§d§lVoid Execution charged"), true);
        }
    }

    private static boolean canTarget(ServerPlayer owner, LivingEntity e) {
        return e.isAlive() && e.isAttackable() && isFoe(owner, e);
    }

    /** Who counts as an enemy. Separate from canTarget so that a killing blow still charges the meter. */
    private static boolean isFoe(ServerPlayer owner, LivingEntity e) {
        if (e == owner || e.isSpectator() || e instanceof ArmorStand
                || owner.isAlliedTo(e) || owner.isPassengerOfSameVehicle(e)) {
            return false;
        }
        if (e instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) {
            return false;
        }
        return !(e instanceof Player other) || (!other.isCreative() && owner.canHarmPlayer(other));
    }

    private static boolean clearPath(ServerLevel level, ServerPlayer owner, Vec3 from, LivingEntity target) {
        return level.clip(new ClipContext(from, target.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getType() == HitResult.Type.MISS
                || level.clip(new ClipContext(from, target.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getType() == HitResult.Type.MISS;
    }

    private static void sendFx(ServerLevel level, int type, Vec3 at, float yaw, int color,
                               float scale, float intensity, int duration) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 40.0,
                new CombatFxPayload(type, at.x, at.y, at.z, yaw, color, scale, intensity, duration));
    }

    private static void shake(ServerPlayer owner, float strength, int duration) {
        PacketDistributor.sendToPlayer(owner, new CombatFxPayload(2, owner.getX(), owner.getY(), owner.getZ(),
                0.0F, 0, 0.0F, strength, duration));
    }

    private static void mark(ServerLevel level, ServerPlayer owner, LivingEntity target) {
        CompoundTag data = target.getPersistentData();
        data.putLong(MARK_UNTIL, level.getGameTime() + MARK_TICKS);
        data.putUUID(MARK_OWNER, owner.getUUID());
        EFFECTS.removeIf(e -> e instanceof Mark m && m.target == target);
        EFFECTS.add(new Mark(level, owner.getUUID(), target));
    }

    private static boolean isMarked(LivingEntity target, ServerPlayer owner) {
        CompoundTag data = target.getPersistentData();
        return data.hasUUID(MARK_OWNER) && data.getUUID(MARK_OWNER).equals(owner.getUUID())
                && data.getLong(MARK_UNTIL) > target.level().getGameTime();
    }

    private static void clearMark(LivingEntity target) {
        target.getPersistentData().remove(MARK_UNTIL);
        target.getPersistentData().remove(MARK_OWNER);
    }

    private abstract static class Effect {
        final ServerLevel level;
        final UUID ownerId;
        final List<Display.BlockDisplay> parts = new ArrayList<>();
        int age;

        Effect(ServerLevel level, UUID ownerId) {
            this.level = level;
            this.ownerId = ownerId;
        }

        /** Returns false once the effect is finished. */
        abstract boolean tick();

        /** The caster, or null if gone or in another dimension. */
        ServerPlayer owner() {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(ownerId);
            return p != null && p.isAlive() && p.level() == level ? p : null;
        }

        void discard() {
            parts.forEach(Display.BlockDisplay::discard);
            parts.clear();
        }
    }

    /** The travelling crescent. The smooth ribbon is drawn client side; this adds hits and tumbling shards. */
    private static final class RiftWave extends Effect {
        private static final int SHARDS = 11;
        private final Vec3 origin;
        private final Vec3 forward;
        private final Vec3 right;
        private final Vec3 up;
        private final double reach;
        private final float damage;
        private final int caught;
        private final int step;
        private final double width;
        private final int life;
        private final List<LivingEntity> victims = new ArrayList<>();
        private final List<Double> distances = new ArrayList<>();
        private boolean shaken;

        RiftWave(ServerLevel level, ServerPlayer owner, Vec3 eye, Vec3 look, double reach, int step) {
            super(level, owner.getUUID());
            this.step = step;
            this.width = STEP_WIDTH[step];
            float roll = STEP_ROLL[step];
            this.origin = eye.subtract(0.0, 0.45, 0.0);
            this.forward = look;
            Vec3 side = look.cross(new Vec3(0.0, 1.0, 0.0));
            side = side.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
            Vec3 top = side.cross(look).normalize();
            this.right = side.scale(Mth.cos(roll)).add(top.scale(Mth.sin(roll)));
            this.up = top.scale(Mth.cos(roll)).subtract(side.scale(Mth.sin(roll)));
            this.reach = reach;
            this.life = Mth.ceil(reach) + 2;

            AABB box = new AABB(eye, eye.add(look.scale(reach))).inflate(3.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, ex -> canTarget(owner, ex))) {
                Vec3 rel = e.getBoundingBox().getCenter().subtract(eye);
                double along = rel.dot(look);
                if (along < -0.5 || along > reach + e.getBbWidth() * 0.5) {
                    continue;
                }
                if (rel.subtract(look.scale(along)).length() > 1.6 * width + e.getBbWidth() * 0.5
                        || !clearPath(level, owner, eye, e)) {
                    continue;
                }
                victims.add(e);
                distances.add(along);
            }
            this.caught = victims.size();
            this.damage = STEP_DAMAGE[step]
                    + Math.min(SIPHON_EXTRA_CAP, SIPHON_DAMAGE_PER_EXTRA * Math.max(0, caught - 1));

            for (int i = 0; i < SHARDS; i++) {
                addShard(i % 3 == 0 ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                        : Blocks.CRYING_OBSIDIAN.defaultBlockState(), i % 3 == 0);
            }
        }

        private void addShard(BlockState state, boolean glow) {
            Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
            if (d == null) {
                return;
            }
            d.setPos(origin.x, origin.y, origin.z);
            d.addTag(FX_TAG);
            d.setBlockState(state);
            if (glow) {
                d.setBrightnessOverride(new Brightness(15, 15));
            }
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
            level.addFreshEntity(d);
            parts.add(d);
        }

        @Override
        boolean tick() {
            ServerPlayer owner = owner();
            if (owner == null || age > life) {
                return false;
            }
            double front = Math.min(reach, 1.0 + age);
            for (int i = victims.size() - 1; i >= 0; i--) {
                if (distances.get(i) <= front + 0.5) {
                    LivingEntity victim = victims.remove(i);
                    distances.remove(i);
                    if (victim.isAlive() && victim.level() == level) {
                        strike(owner, victim);
                    }
                }
            }

            double half = (1.0 + 1.3 * Math.min(1.0, front / 4.0)) * width;
            float fade = Math.min(1.0F, (life - age + 1) / 4.0F);
            for (int i = 0; i < parts.size(); i++) {
                double s = -1.0 + 2.0 * i / (SHARDS - 1.0);
                double back = s * s * 1.1 + 0.35 + (i % 3) * 0.3;
                Vec3 at = forward.scale(Math.max(0.8, front - back))
                        .add(right.scale(s * half))
                        .add(up.scale(Mth.sin(age * 0.9F + i * 2.1F) * 0.18));
                Quaternionf spin = new Quaternionf().rotationXYZ(age * 0.6F + i, age * 0.4F + i * 1.7F, i * 0.9F);
                Vector3f scale = new Vector3f(0.09F, 0.26F, 0.07F).mul(fade * (1.0F - 0.4F * (float) Math.abs(s)));
                Vector3f half3 = spin.transform(new Vector3f(scale).mul(0.5F));
                Display.BlockDisplay d = parts.get(i);
                d.setTransformationInterpolationDuration(2);
                d.setTransformationInterpolationDelay(0);
                d.setTransformation(new Transformation(at.toVector3f().sub(half3), spin, scale, new Quaternionf()));
                if (i % 2 == age % 2) {
                    Vec3 p = origin.add(at);
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.02);
                    level.sendParticles(DEEP_DUST, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.0);
                }
            }
            Vec3 core = origin.add(forward.scale(front));
            level.sendParticles(ParticleTypes.SQUID_INK, core.x, core.y, core.z, 2, 0.4, 0.2, 0.4, 0.01);
            return true;
        }

        private void strike(ServerPlayer owner, LivingEntity target) {
            target.invulnerableTime = 0;
            if (!target.hurt(level.damageSources().indirectMagic(owner, owner), damage)) {
                return;
            }
            Vec3 center = target.getBoundingBox().getCenter();
            mark(level, owner, target);
            addCharge(owner, SabreCombat.RIFT_CHARGE);
            if (target.isAlive()) {
                EFFECTS.removeIf(e -> e instanceof Pull p && p.target == target);
                EFFECTS.add(new Pull(level, ownerId, target, owner.position(), STEP_PULL[step]));
            }
            EFFECTS.add(new Tether(level, ownerId, center, STEP_AIR[step]));
            sendFx(level, 4, center, owner.getYRot(), PURPLE, 1.6F + Math.min(1.0F, caught * 0.25F), 0.0F, 8);
            level.sendParticles(PURPLE_DUST, center.x, center.y, center.z, 14, 0.3, 0.35, 0.3, 0.0);
            if (target.isInWater()) {
                level.playSound(null, target.blockPosition(), ModSounds.SABRE_UNDERWATER_HIT.get(),
                        SoundSource.PLAYERS, 0.65F, 0.85F + level.random.nextFloat() * 0.2F);
            }
            if (!shaken) {
                shaken = true;
                shake(owner, Math.min(0.8F, 0.3F + 0.15F * caught), 10);
            }
        }
    }

    /**
     * Steers by velocity, so normal collision keeps the victim out of walls. Players are nudged through
     * RiftPullPayload instead, which adds to their own movement and leaves their sprint alone.
     */
    private static final class Pull extends Effect {
        private static final int LIFE = 10;
        private final LivingEntity target;
        private final Vec3 destination;
        private final boolean swimming;

        Pull(ServerLevel level, UUID ownerId, LivingEntity target, Vec3 caster, double distance) {
            super(level, ownerId);
            this.target = target;
            this.swimming = target.isInWater();
            Vec3 to = caster.subtract(target.position());
            if (!swimming) {
                to = new Vec3(to.x, 0.0, to.z);
            }
            double gap = 1.2 + target.getBbWidth() * 0.5;
            double resist = Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
            double travel = Mth.clamp(to.length() - gap, 0.0, distance) * (1.0 - resist);
            this.destination = travel > 0.1 ? target.position().add(to.normalize().scale(travel)) : null;
            // Also replaces the knockback from the hit, which points the wrong way
            steer();
        }

        private boolean steer() {
            if (destination == null) {
                return false;
            }
            Vec3 rest = destination.subtract(target.position());
            if (!swimming) {
                rest = new Vec3(rest.x, 0.0, rest.z);
            }
            if (rest.lengthSqr() < 0.06) {
                return false;
            }
            if (target instanceof ServerPlayer player) {
                // Not on the first tick: the hit's own knockback packet would overwrite the nudge
                if (age > 0) {
                    Vec3 nudge = rest.normalize().scale(PLAYER_PULL_IMPULSE);
                    PacketDistributor.sendToPlayer(player, new RiftPullPayload(nudge.x, nudge.y, nudge.z));
                }
                return true;
            }
            Vec3 step = rest.scale(0.4);
            if (step.length() > 0.7) {
                step = step.normalize().scale(0.7);
            }
            double y = swimming ? step.y
                    : age == 0 && target.onGround() ? 0.22 : target.getDeltaMovement().y;
            target.setDeltaMovement(step.x, y, step.z);
            target.hurtMarked = true;
            return true;
        }

        @Override
        boolean tick() {
            if (!target.isAlive() || target.level() != level) {
                return false;
            }
            if (age <= LIFE && steer()) {
                return true;
            }
            if (!(target instanceof ServerPlayer)) {
                target.setDeltaMovement(target.getDeltaMovement().multiply(0.3, 1.0, 0.3));
                target.hurtMarked = true;
            }
            return false;
        }
    }

    /** A bead of stolen air that arcs back to the caster and pays out on arrival. */
    private static final class Tether extends Effect {
        private static final int TRAVEL = 14;
        private final Vec3 start;
        private final Vec3 bend;
        private final int air;
        private Vec3 last;

        Tether(ServerLevel level, UUID ownerId, Vec3 start, int air) {
            super(level, ownerId);
            this.air = air;
            this.start = start;
            this.last = start;
            this.bend = new Vec3(level.random.nextDouble() * 3.0 - 1.5, 0.6 + level.random.nextDouble() * 1.4,
                    level.random.nextDouble() * 3.0 - 1.5);
        }

        private Vec3 point(Vec3 end, double t) {
            Vec3 control = start.add(end).scale(0.5).add(bend);
            double u = 1.0 - t;
            return start.scale(u * u).add(control.scale(2.0 * u * t)).add(end.scale(t * t));
        }

        @Override
        boolean tick() {
            ServerPlayer owner = owner();
            if (owner == null) {
                return false;
            }
            Vec3 end = owner.position().add(0.0, owner.getBbHeight() * 0.65, 0.0);
            double t = Math.min(1.0, age / (double) TRAVEL);
            double eased = t * t * (3.0 - 2.0 * t);
            Vec3 bead = point(end, eased);
            for (int i = 0; i < 4; i++) {
                Vec3 p = last.lerp(bead, i / 4.0);
                level.sendParticles(PURPLE_DUST, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            for (int i = 1; i <= 4; i++) {
                Vec3 p = point(end, Math.max(0.0, eased - i * 0.08));
                level.sendParticles(DEEP_DUST, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            level.sendParticles(AIR_DUST, bead.x, bead.y, bead.z, 2, 0.04, 0.04, 0.04, 0.0);
            level.sendParticles(ParticleTypes.BUBBLE_POP, bead.x, bead.y, bead.z, 1, 0.05, 0.05, 0.05, 0.0);
            last = bead;
            if (age < TRAVEL) {
                return true;
            }
            owner.setAirSupply(Math.min(owner.getMaxAirSupply(), owner.getAirSupply() + air));
            level.playSound(null, owner.blockPosition(), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,
                    SoundSource.PLAYERS, 0.8F, 1.1F + level.random.nextFloat() * 0.3F);
            return false;
        }
    }

    /** The orbiting ring that shows which foes are open to Void Execution. */
    private static final class Mark extends Effect {
        private final LivingEntity target;

        Mark(ServerLevel level, UUID ownerId, LivingEntity target) {
            super(level, ownerId);
            this.target = target;
        }

        @Override
        boolean tick() {
            if (!target.isAlive() || target.level() != level
                    || target.getPersistentData().getLong(MARK_UNTIL) <= level.getGameTime()) {
                return false;
            }
            if (age % 2 == 0) {
                double radius = Math.max(0.4, target.getBbWidth() * 0.65);
                double y = target.getY() + target.getBbHeight() + 0.3;
                for (int i = 0; i < 3; i++) {
                    double a = age * 0.22 + Math.PI * 2.0 * i / 3.0;
                    level.sendParticles(PURPLE_DUST, target.getX() + Math.cos(a) * radius, y,
                            target.getZ() + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            return true;
        }
    }

    /** Follows the lunging caster and cuts whatever the swept path touches, once each. */
    private static final class Dash extends Effect {
        private static final int LIFE = 8;
        private final Vec3 look;
        private final Set<UUID> hit = new HashSet<>();
        private Vec3 last;
        private boolean executing; // one full meter covers every marked foe in this dash

        Dash(ServerLevel level, ServerPlayer owner) {
            super(level, owner.getUUID());
            this.look = owner.getLookAngle().normalize();
            this.last = owner.getBoundingBox().getCenter();
            boolean water = owner.isInWater();
            double speed = water ? 1.75 : 1.35;
            double y = water ? look.y * speed : Mth.clamp(look.y * speed * 0.6, 0.2, 0.7);
            owner.setDeltaMovement(look.x * speed, y, look.z * speed);
            owner.hurtMarked = true;
            owner.resetFallDistance();
        }

        @Override
        boolean tick() {
            ServerPlayer owner = owner();
            if (owner == null) {
                return false;
            }
            Vec3 now = owner.getBoundingBox().getCenter();
            AABB swept = new AABB(last, now).inflate(1.4, 1.1, 1.4);
            if (age <= 2) {
                swept = swept.minmax(new AABB(now, now.add(look.scale(2.0))).inflate(0.8));
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, swept,
                    ex -> canTarget(owner, ex) && !hit.contains(ex.getUUID()))) {
                if (clearPath(level, owner, now, e)) {
                    hit.add(e.getUUID());
                    cut(owner, e);
                }
            }
            for (int i = 0; i < 4; i++) {
                Vec3 p = last.lerp(now, i / 4.0);
                level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 1, 0.15, 0.25, 0.15, 0.01);
                level.sendParticles(PURPLE_DUST, p.x, p.y, p.z, 2, 0.25, 0.35, 0.25, 0.0);
            }
            last = now;
            owner.resetFallDistance();
            return age < LIFE;
        }

        private void cut(ServerPlayer owner, LivingEntity target) {
            boolean marked = isMarked(target, owner);
            boolean execute = marked && (executing || charge(owner) >= SabreCombat.EXECUTE_COST);
            float damage = DASH_DAMAGE;
            if (execute) {
                float missing = 1.0F - Mth.clamp(target.getHealth() / target.getMaxHealth(), 0.0F, 1.0F);
                damage += EXECUTE_BONUS + EXECUTE_MISSING_HEALTH_BONUS * missing;
            }
            target.invulnerableTime = 0;
            if (!target.hurt(level.damageSources().playerAttack(owner), damage)) {
                return;
            }
            Vec3 center = target.getBoundingBox().getCenter();
            sendFx(level, 4, center, owner.getYRot(), PURPLE, 2.2F, 0.0F, 8);
            if (target.isInWater()) {
                level.playSound(null, target.blockPosition(), ModSounds.SABRE_UNDERWATER_HIT.get(),
                        SoundSource.PLAYERS, 0.9F, 1.05F);
            }
            if (!execute) {
                if (!executing) {
                    addCharge(owner, SabreCombat.DASH_CHARGE);
                }
                if (marked) {
                    // The mark stays, so it can still be executed once the meter is full
                    owner.displayClientMessage(Component.literal(
                            "§5Void Execution §7needs a full charge (" + charge(owner) + "%)"), true);
                }
                return;
            }
            if (!executing) {
                executing = true;
                setCharge(owner, charge(owner) - SabreCombat.EXECUTE_COST);
            }
            clearMark(target);
            float size = Math.max(1.8F, target.getBbHeight() * 1.3F);
            sendFx(level, 5, center, owner.getYRot(), PURPLE, size, 0.0F, 14);
            shake(owner, 0.9F, 14);
            level.playSound(null, target.blockPosition(), ModSounds.VOID_EXECUTION.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 3, 0.4, 0.4, 0.4, 0.0);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 40, 0.2, 0.3, 0.2, 0.25);
            level.sendParticles(AIR_DUST, center.x, center.y, center.z, 16, 0.5, 0.5, 0.5, 0.0);
            boolean killed = target.isDeadOrDying();
            if (killed) {
                VoidTrenchSabreItem.resetSiphon(owner);
            }
            owner.displayClientMessage(Component.literal(killed
                    ? "§5§l[VOID EXECUTION] §dSiphon Rift restored!"
                    : "§5§l[VOID EXECUTION]"), true);
        }
    }
}
