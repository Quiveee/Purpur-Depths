package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.network.CombatFxPayload;
import com.qitb.qitbcommand.worldgen.RiftKrakenArenaSavedData;
import com.qitb.qitbcommand.network.RiftPullPayload;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RiftSharkEntity extends Monster {
    private enum Special { NONE, DASH, WAVE, MAELSTROM, FISSURE }

    private static final int RECOVERY_TICKS = 10;
    private static final int DEATH_TICKS = 30;
    private static final double TARGET_ACQUIRE_RADIUS = 64.0D;
    private static final double TARGET_LEASH_RADIUS = 72.0D;
    private static final double ARENA_TARGET_MARGIN = 24.0D;
    private static final ResourceKey<Biome> DESOLATE_RIFTS_BIOME = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));
    private static final int DASH_WINDUP = 14;
    private static final int DASH_LUNGE = 12;
    private static final int WAVE_CHARGE = 12;
    private static final int WAVE_TRAVEL = 28;
    private static final double WAVE_SPEED = 1.25;
    private static final int WAVE_HALF = 4;
    private static final int MAELSTROM_WARN = 18;
    private static final int MAELSTROM_SPIN = 36;
    private static final double MAELSTROM_RADIUS = 7.0;
    private static final double MAELSTROM_PULL = 0.018;
    private static final int RING_PLATES = 24;
    private static final int VORTEX_PLATES = 18;
    private static final int FISSURE_WARN = 20;
    private static final int FISSURE_LINGER = 12;
    private static final int FISSURE_LENGTH = 7;
    private static final int RIFT_BLUE = 4172287;
    private static final int RIFT_PURPLE = 11816191;

    private static final Queue<RiftSharkEntity> PENDING_DISPLAY_DISCARDS = new ArrayDeque<>();

    private final ServerBossEvent bossEvent;
    private final RiftSharkRigController rig;
    private final RiftSharkAttackFx fx = new RiftSharkAttackFx();
    private final Set<UUID> hitIds = new HashSet<>();
    private boolean displayDiscardQueued;

    private Special special = Special.NONE;
    private int specialTicks;
    private int recoveryTicks;
    private int dashCooldown = 20;
    private int waveCooldown = 45;
    private int maelstromCooldown = 70;
    private int fissureCooldown = 20;
    private int piranhaCooldown = 80;
    private int targetRescanCooldown;
    private boolean spawnedEnragePack;
    private Vec3 aimDir = new Vec3(0.0, 0.0, 1.0);
    private Vec3 attackPos = Vec3.ZERO;
    private double fissureAngle;

    public RiftSharkEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.03F, 0.12F, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
        this.xpReward = 45;
        this.bossEvent = new ServerBossEvent(this.getDisplayName(), BossBarColor.PURPLE, BossBarOverlay.NOTCHED_10);
        this.bossEvent.setDarkenScreen(false);
        this.rig = new RiftSharkRigController(this);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return WaterAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 165.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 1.45)
                .add(Attributes.FOLLOW_RANGE, 80.0)
                .add(Attributes.ARMOR, 5.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.65)
                .add(Attributes.SCALE, 2.65);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.45, true) {
            @Override
            public boolean canUse() {
                return !isMovementLocked() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isMovementLocked() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 1.1, 15) {
            @Override
            public boolean canUse() {
                return !isMovementLocked() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isMovementLocked() && super.canContinueToUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected int decreaseAirSupply(int currentAir) {
        return currentAir;
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInAquaticMedium()) {
            boolean locked = this.isMovementLocked();
            if (!locked) {
                this.moveRelative(this.getSpeed(), travelVector);
            }
            this.move(MoverType.SELF, this.getDeltaMovement());
            boolean lunging = this.special == Special.DASH && this.specialTicks > DASH_WINDUP;
            this.setDeltaMovement(this.getDeltaMovement().scale(locked && !lunging ? 0.6 : 0.9));
            if (!this.isInWater()) {
                Vec3 delta = this.getDeltaMovement();
                if (delta.y < -0.06D) {
                    this.setDeltaMovement(delta.x, -0.06D, delta.z);
                }
            }
        } else {
            super.travel(travelVector);
        }
    }

    /** Treat shallow water and the water surface as swimmable, even when only the feet are submerged. */
    private boolean isInAquaticMedium() {
        if (this.isInWater()) {
            return true;
        }
        BlockPos feet = BlockPos.containing(this.getX(), this.getBoundingBox().minY + 0.05D, this.getZ());
        return this.level().getFluidState(feet).is(FluidTags.WATER)
                || this.level().getFluidState(this.blockPosition()).is(FluidTags.WATER);
    }

    // ------------------------------------------------------------ lifecycle

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.isAlive() && !this.isRemoved()) {
            if (this.isMovementLocked()) {
                this.faceAim();
            }
            this.rig.tick(this.currentPose(), this.specialTicks);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level && this.isDeadOrDying()) {
            this.fx.clear();
            this.special = Special.NONE;
            this.bossEvent.setProgress(0.0F);
            this.sound(level, SoundEvents.PORTAL_TRIGGER, 0.4F, 1.6F);
        }
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (this.level().isClientSide) {
            return;
        }
        this.rig.tick(RiftSharkPose.DEATH_THRASH, this.deathTime);
        if (this.deathTime >= DEATH_TICKS && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        this.queueDiscardDisplays();
        super.remove(reason);
    }

    /** Chunk unload and dimension change skip remove(), but both end up here. */
    @Override
    public void onRemovedFromLevel() {
        this.queueDiscardDisplays();
        super.onRemovedFromLevel();
    }

    /**
     * Display parts are entities in the same section as the shark. Removing them synchronously
     * here can run while PersistentEntitySectionManager.updateChunkStatus is streaming that
     * section, causing a ConcurrentModificationException, so defer the discard to the end of the tick.
     */
    private void queueDiscardDisplays() {
        if (!this.displayDiscardQueued) {
            this.displayDiscardQueued = true;
            PENDING_DISPLAY_DISCARDS.add(this);
        }
    }

    private void discardDisplays() {
        this.displayDiscardQueued = false;
        this.rig.discard();
        this.fx.clear();
    }

    static void flushPendingDisplayDiscards() {
        RiftSharkEntity shark;
        while ((shark = PENDING_DISPLAY_DISCARDS.poll()) != null) {
            shark.discardDisplays();
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    // ------------------------------------------------------------ AI

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.updateAggressiveTarget(level);
        float health = Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F);
        boolean enraged = health < 0.5F;
        if (enraged && this.bossEvent.getColor() != BossBarColor.RED) {
            this.sound(level, SoundEvents.PORTAL_TRIGGER, 0.5F, 1.3F);
            this.sound(level, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5F, 0.6F);
        }
        this.bossEvent.setProgress(health);
        this.bossEvent.setName(this.getDisplayName());
        this.bossEvent.setColor(enraged ? BossBarColor.RED : BossBarColor.PURPLE);

        if (this.dashCooldown > 0) --this.dashCooldown;
        if (this.waveCooldown > 0) --this.waveCooldown;
        if (this.maelstromCooldown > 0) --this.maelstromCooldown;
        if (this.fissureCooldown > 0) --this.fissureCooldown;
        if (this.piranhaCooldown > 0) --this.piranhaCooldown;
        if (this.getAirSupply() < this.getMaxAirSupply()) {
            this.setAirSupply(this.getMaxAirSupply());
        }

        if (this.special != Special.NONE) {
            ++this.specialTicks;
            switch (this.special) {
                case DASH -> this.tickDash(level, enraged);
                case WAVE -> this.tickWave(level);
                case MAELSTROM -> this.tickMaelstrom(level);
                case FISSURE -> this.tickFissure(level);
                default -> {
                }
            }
            return;
        }
        if (this.recoveryTicks > 0) {
            --this.recoveryTicks;
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || this.trySummonPiranhas(level, target, enraged)) {
            return;
        }
        double dist = this.distanceTo(target);
        if (enraged && this.fissureCooldown <= 0 && dist <= 24.0) {
            this.startFissure(level, target);
        } else if (this.maelstromCooldown <= 0 && dist >= 6.0 && dist <= 18.0) {
            this.startMaelstrom(level, target, enraged);
        } else if (this.waveCooldown <= 0 && dist >= 12.0 && dist <= 40.0) {
            this.begin(Special.WAVE, target);
            this.waveCooldown = enraged ? 50 : 75;
        } else if (this.dashCooldown <= 0 && dist >= 4.0 && dist <= 19.0) {
            this.begin(Special.DASH, target);
            this.dashCooldown = enraged ? 40 : 60;
        } else if (this.isInAquaticMedium()
                && (this.getNavigation().isDone() || !this.isInWater())) {
            this.steerTowardTarget(target);
        }
    }

    private void steerTowardTarget(LivingEntity target) {
        Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(this.center());
        if (to.lengthSqr() < 1.0E-4D) {
            return;
        }
        double wantedY = this.getY() + Mth.clamp(to.y * 0.5D, -1.5D, 1.0D);
        if (!this.isInWater()) {
            wantedY = Math.max(wantedY, target.getY() + 0.1D);
        }
        this.getMoveControl().setWantedPosition(target.getX(), wantedY, target.getZ(), 1.25D);
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    private void updateAggressiveTarget(ServerLevel level) {
        LivingEntity current = this.getTarget();
        if (current != null && (!current.isAlive() || !this.isValidAggroTarget(current))) {
            this.setTarget(null);
            current = null;
            this.targetRescanCooldown = 0;
        }
        if (this.targetRescanCooldown > 0) {
            --this.targetRescanCooldown;
        }
        if (current != null || this.targetRescanCooldown > 0) {
            return;
        }
        this.targetRescanCooldown = 4;
        Player best = null;
        double bestDistSq = TARGET_ACQUIRE_RADIUS * TARGET_ACQUIRE_RADIUS;
        Player bestInZone = null;
        double bestZoneDistSq = bestDistSq;
        AABB search = new AABB(
                this.getX() - TARGET_ACQUIRE_RADIUS, this.getY() - 32.0D, this.getZ() - TARGET_ACQUIRE_RADIUS,
                this.getX() + TARGET_ACQUIRE_RADIUS, this.getY() + 32.0D, this.getZ() + TARGET_ACQUIRE_RADIUS);
        for (Player player : level.getEntitiesOfClass(Player.class, search,
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            double distSq = this.distanceToSqr(player);
            if (isInsideTargetZone(level, player.blockPosition())) {
                if (distSq <= bestZoneDistSq) {
                    bestZoneDistSq = distSq;
                    bestInZone = player;
                }
            } else if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                best = player;
            }
        }
        if (bestInZone != null) {
            best = bestInZone;
        }
        if (best != null) {
            this.setTarget(best);
        }
    }

    private boolean isValidAggroTarget(LivingEntity target) {
        if (target == null || !target.isAlive() || target == this) {
            return false;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        return this.distanceToSqr(target) <= TARGET_LEASH_RADIUS * TARGET_LEASH_RADIUS;
    }

    private static boolean isInsideTargetZone(ServerLevel level, BlockPos pos) {
        if (level.getBiome(pos).is(DESOLATE_RIFTS_BIOME)) {
            return true;
        }
        double arenaLeash = RiftKrakenArenaSavedData.ARENA_RADIUS + ARENA_TARGET_MARGIN;
        double arenaLeashSq = arenaLeash * arenaLeash;
        for (BlockPos center : RiftKrakenArenaSavedData.get(level).getAll()) {
            double dx = pos.getX() + 0.5D - (center.getX() + 0.5D);
            double dz = pos.getZ() + 0.5D - (center.getZ() + 0.5D);
            if (dx * dx + dz * dz <= arenaLeashSq) {
                return true;
            }
        }
        return false;
    }

    private void begin(Special next, LivingEntity target) {
        this.special = next;
        this.specialTicks = 0;
        this.hitIds.clear();
        this.fx.clear();
        this.getNavigation().stop();
        this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
        this.aimAt(target);
    }

    private void endSpecial() {
        this.fx.clear();
        this.special = Special.NONE;
        this.specialTicks = 0;
        this.recoveryTicks = RECOVERY_TICKS;
    }

    private boolean isMovementLocked() {
        if (this.special == Special.NONE) {
            return false;
        }
        return switch (this.special) {
            case WAVE -> this.specialTicks <= WAVE_CHARGE + 6;
            case DASH -> this.specialTicks <= DASH_WINDUP + DASH_LUNGE;
            case MAELSTROM -> this.specialTicks <= MAELSTROM_WARN + MAELSTROM_SPIN;
            case FISSURE -> this.specialTicks <= FISSURE_WARN + FISSURE_LINGER;
            default -> false;
        };
    }

    private RiftSharkPose currentPose() {
        return switch (this.special) {
            case NONE -> RiftSharkPose.SWIM;
            case DASH -> this.specialTicks <= DASH_WINDUP ? RiftSharkPose.TELEGRAPH_DASH : RiftSharkPose.DASH;
            case WAVE -> this.specialTicks <= WAVE_CHARGE + 6 ? RiftSharkPose.WAVE_CAST : RiftSharkPose.SWIM;
            case MAELSTROM -> RiftSharkPose.MAELSTROM;
            case FISSURE -> RiftSharkPose.FISSURE;
        };
    }

    private Vec3 center() {
        return this.position().add(0.0, this.getBbHeight() * 0.5, 0.0);
    }

    private void aimAt(LivingEntity target) {
        if (target != null && target.isAlive()) {
            Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(this.center());
            if (to.lengthSqr() > 1.0E-4) {
                this.aimDir = to.normalize();
            }
        }
    }

    private float aimYaw() {
        return (float) Mth.atan2(-this.aimDir.x, this.aimDir.z) * Mth.RAD_TO_DEG;
    }

    private float aimPitch() {
        return (float) -Math.asin(Mth.clamp(this.aimDir.y, -1.0, 1.0)) * Mth.RAD_TO_DEG;
    }

    private void faceAim() {
        float yaw = this.aimYaw();
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
        this.setXRot(this.aimPitch());
    }

    // ------------------------------------------------------------ Shark Dash

    private void tickDash(ServerLevel level, boolean enraged) {
        if (this.specialTicks <= DASH_WINDUP) {
            if (this.specialTicks <= 8) {
                this.aimAt(this.getTarget());
            }
            if (this.specialTicks % 2 == 1) {
                this.sound(level, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.6F + this.specialTicks * 0.09F);
            }
            // aim is locked from here: the ring burst is the "dodge now" cue
            if (this.specialTicks == 9) {
                Vec3 c = this.center();
                this.fxRing(level, c, 5.0F, RIFT_BLUE, 8);
                this.ringParticles(level, c, 4.0);
                this.sound(level, SoundEvents.ELDER_GUARDIAN_HURT, 1.0F, 1.5F);
            }
            return;
        }
        if (this.specialTicks == DASH_WINDUP + 1) {
            this.sound(level, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.4F, 0.75F);
            this.sound(level, SoundEvents.RAVAGER_ROAR, 0.9F, 0.65F);
            this.fxShake(level, this.center(), 1.0F, 10);
        }
        this.setDeltaMovement(this.aimDir.scale(enraged ? 1.32 : 1.15));
        this.hasImpulse = true;
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY() + 0.6, this.getZ(),
                10, 0.9, 0.6, 0.9, 0.12);
        for (LivingEntity victim : this.victims(level, this.getBoundingBox().inflate(0.5))) {
            if (this.hitIds.add(victim.getUUID()) && victim.hurt(this.damageSources().mobAttack(this), 9.0F)) {
                victim.push(this.aimDir.x * 0.9, 0.35, this.aimDir.z * 0.9);
                victim.hurtMarked = true;
                this.sound(level, SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.8F);
            }
        }
        if (this.specialTicks >= DASH_WINDUP + DASH_LUNGE) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.3));
            this.endSpecial();
        }
    }

    // ------------------------------------------------------------ Rift Wave

    private Vec3 waveRight() {
        Vec3 right = new Vec3(-this.aimDir.z, 0.0, this.aimDir.x);
        return right.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
    }

    private Vec3 shardPos(Vec3 right, int i) {
        return this.attackPos.add(right.scale(i * 0.62)).subtract(this.aimDir.scale(i * i * 0.11));
    }

    private void tickWave(ServerLevel level) {
        if (this.specialTicks <= WAVE_CHARGE) {
            if (this.specialTicks <= 8) {
                this.aimAt(this.getTarget());
            }
            Vec3 mouth = this.center().add(this.aimDir.scale(3.5));
            level.sendParticles(ParticleTypes.GLOW, mouth.x, mouth.y, mouth.z, 8, 0.7, 0.7, 0.7, 0.02);
            if (this.specialTicks % 3 == 1) {
                this.sound(level, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.5F + this.specialTicks * 0.08F);
            }
            if (this.specialTicks == WAVE_CHARGE) {
                this.launchWave(level, mouth);
            }
            return;
        }
        this.attackPos = this.attackPos.add(this.aimDir.scale(WAVE_SPEED));
        Vec3 right = this.waveRight();
        Vec3 up = right.cross(this.aimDir).normalize();
        for (int i = -WAVE_HALF; i <= WAVE_HALF; i++) {
            Vec3 p = this.shardPos(right, i);
            this.fx.move(i + WAVE_HALF, p);
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.x, p.y, p.z, 1, 0.15, 0.4, 0.15, 0.05);
        }
        for (LivingEntity victim : this.victims(level, new AABB(this.attackPos, this.attackPos).inflate(4.5))) {
            Vec3 d = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0).subtract(this.attackPos);
            double forward = d.dot(this.aimDir);
            if (forward < -2.2 || forward > 1.2
                    || Math.abs(d.dot(right)) > 2.8 + victim.getBbWidth() * 0.5
                    || Math.abs(d.dot(up)) > 1.0 + victim.getBbHeight() * 0.5
                    || !this.hitIds.add(victim.getUUID())) {
                continue;
            }
            // NOTE: indirect_magic still bypasses armor in vanilla. See the notes before shipping.
            if (victim.hurt(this.damageSources().mobAttack(this), 7.5F)) {
                victim.push(this.aimDir.x * 1.0, 0.35, this.aimDir.z * 1.0);
                victim.hurtMarked = true;
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0));
            }
        }
        if (this.specialTicks >= WAVE_CHARGE + WAVE_TRAVEL) {
            this.endSpecial();
        }
    }

    private void launchWave(ServerLevel level, Vec3 mouth) {
        this.attackPos = mouth;
        Vec3 right = this.waveRight();
        BlockState[] shards = {
                Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                Blocks.AMETHYST_BLOCK.defaultBlockState(),
                Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()
        };
        float yaw = this.aimYaw() * Mth.DEG_TO_RAD;
        float pitch = this.aimPitch() * Mth.DEG_TO_RAD;
        for (int i = -WAVE_HALF; i <= WAVE_HALF; i++) {
            Quaternionf rot = new Quaternionf().rotationY(-yaw).rotateX(pitch)
                    .rotateY((float) -Math.atan(0.355 * i));
            this.fx.add(level, shards[Math.floorMod(i, 3)], this.shardPos(right, i), new Vector3f(), rot,
                    new Vector3f(0.75F, 1.9F - Math.abs(i) * 0.28F, 0.28F), true);
        }
        this.sound(level, SoundEvents.WARDEN_SONIC_BOOM, 1.6F, 0.85F);
        this.sound(level, SoundEvents.TRIDENT_THUNDER.value(), 1.1F, 1.1F);
        this.fxRing(level, mouth, 6.0F, RIFT_BLUE, 12);
        this.fxShake(level, mouth, 1.1F, 12);
    }

    // ------------------------------------------------------------ Abyssal Maelstrom

    private void startMaelstrom(ServerLevel level, LivingEntity target, boolean enraged) {
        this.begin(Special.MAELSTROM, target);
        this.maelstromCooldown = enraged ? 110 : 150;
        this.attackPos = target.position();
        BlockState glass = Blocks.MAGENTA_STAINED_GLASS.defaultBlockState();
        for (int i = 0; i < RING_PLATES; i++) {
            float a = Mth.TWO_PI * i / RING_PLATES;
            Vec3 p = this.attackPos.add(Math.cos(a) * MAELSTROM_RADIUS, 0.1, Math.sin(a) * MAELSTROM_RADIUS);
            this.fx.add(level, glass, p, new Vector3f(), new Quaternionf().rotationY(-a - Mth.HALF_PI),
                    new Vector3f(1.5F, 0.1F, 0.35F), true);
        }
        this.fxRing(level, this.attackPos, (float) MAELSTROM_RADIUS, RIFT_PURPLE, MAELSTROM_WARN);
        this.sound(level, SoundEvents.PORTAL_TRIGGER, 0.6F, 1.5F);
    }

    private void tickMaelstrom(ServerLevel level) {
        if (this.specialTicks <= MAELSTROM_WARN) {
            if (this.specialTicks % 4 == 0) {
                this.ringParticles(level, this.attackPos, MAELSTROM_RADIUS);
                this.soundAt(level, this.attackPos, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F,
                        0.6F + this.specialTicks * 0.05F);
            }
            if (this.specialTicks == MAELSTROM_WARN) {
                BlockState[] plates = {
                        Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                        Blocks.AMETHYST_BLOCK.defaultBlockState(),
                        Blocks.MAGENTA_STAINED_GLASS.defaultBlockState()
                };
                for (int i = 0; i < VORTEX_PLATES; i++) {
                    this.fx.add(level, plates[i % 3], this.attackPos, new Vector3f(), new Quaternionf(),
                            new Vector3f(0.2F, 0.05F, 0.1F), i % 3 == 2);
                }
                this.soundAt(level, this.attackPos, SoundEvents.PORTAL_AMBIENT, 1.2F, 1.4F);
            }
            return;
        }
        int t = this.specialTicks - MAELSTROM_WARN;
        if (t % 2 == 1) {
            for (int i = 0; i < VORTEX_PLATES; i++) {
                float r = 1.2F + ((float) MAELSTROM_RADIUS - 1.8F) * (i + 1) / VORTEX_PLATES;
                float a = i * 2.4F + t * (0.5F - 0.3F * r / (float) MAELSTROM_RADIUS);
                this.fx.morph(RING_PLATES + i,
                        new Vector3f(Mth.cos(a) * r, 0.2F + r * 0.35F, Mth.sin(a) * r),
                        new Quaternionf().rotationY(-a - Mth.HALF_PI).rotateZ(0.35F),
                        new Vector3f(1.2F, 0.12F, 0.55F));
            }
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.attackPos.x, this.attackPos.y + 1.0,
                this.attackPos.z, 12, 2.0, 1.0, 2.0, 0.05);
        for (LivingEntity victim : this.cylinder(level, this.attackPos, MAELSTROM_RADIUS)) {
            Vec3 in = this.attackPos.add(0.0, 1.0, 0.0).subtract(victim.position());
            if (in.horizontalDistanceSqr() > 0.64) {
                this.pull(victim, in.normalize().scale(MAELSTROM_PULL));
            }
        }
        if (t >= MAELSTROM_SPIN) {
            for (LivingEntity victim : this.cylinder(level, this.attackPos, MAELSTROM_RADIUS)) {
                if (victim.hurt(this.damageSources().mobAttack(this), 8.5F)) {
                    Vec3 out = victim.position().subtract(this.attackPos).multiply(1.0, 0.0, 1.0).normalize();
                    victim.push(out.x * 1.1, 0.5, out.z * 1.1);
                    victim.hurtMarked = true;
                }
            }
            this.fxRing(level, this.attackPos, (float) MAELSTROM_RADIUS, RIFT_PURPLE, 10);
            this.fxShake(level, this.attackPos, 1.0F, 10);
            this.soundAt(level, this.attackPos, SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.5F);
            this.soundAt(level, this.attackPos, SoundEvents.WARDEN_SONIC_BOOM, 0.8F, 1.3F);
            this.endSpecial();
        }
    }

    private void pull(LivingEntity victim, Vec3 v) {
        if (victim instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new RiftPullPayload(v.x, v.y, v.z));
        } else {
            victim.push(v.x, v.y, v.z);
            victim.hurtMarked = true;
        }
    }

    // ------------------------------------------------------------ Rift Fissure

    private List<Vec3> fissurePoints() {
        List<Vec3> points = new ArrayList<>();
        points.add(this.attackPos);
        for (int line = 0; line < 3; line++) {
            double a = this.fissureAngle + line * Math.PI * 2.0 / 3.0;
            for (int step = 1; step <= FISSURE_LENGTH; step++) {
                points.add(this.attackPos.add(Math.cos(a) * step, 0.0, Math.sin(a) * step));
            }
        }
        return points;
    }

    private void startFissure(ServerLevel level, LivingEntity target) {
        this.begin(Special.FISSURE, target);
        this.fissureCooldown = 160;
        this.attackPos = target.position();
        this.fissureAngle = this.random.nextDouble() * Math.PI * 2.0;
        BlockState glass = Blocks.MAGENTA_STAINED_GLASS.defaultBlockState();
        List<Vec3> points = this.fissurePoints();
        for (int i = 0; i < points.size(); i++) {
            // local Z of each plate runs along its own line
            double a = this.fissureAngle + Math.max(0, i - 1) / FISSURE_LENGTH * Math.PI * 2.0 / 3.0;
            this.fx.add(level, glass, points.get(i).add(0.0, 0.05, 0.0), new Vector3f(),
                    new Quaternionf().rotationY((float) (Math.PI / 2.0 - a)),
                    new Vector3f(0.9F, 0.1F, 0.95F), true);
        }
        this.sound(level, SoundEvents.EVOKER_PREPARE_SUMMON, 1.2F, 1.4F);
    }

    private void tickFissure(ServerLevel level) {
        List<Vec3> points = this.fissurePoints();
        if (this.specialTicks < FISSURE_WARN && this.specialTicks % 4 == 0) {
            for (Vec3 p : points) {
                level.sendParticles(ParticleTypes.WITCH, p.x, p.y + 0.2, p.z, 1, 0.2, 0.05, 0.2, 0.0);
            }
            this.soundAt(level, this.attackPos, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F,
                    0.7F + this.specialTicks * 0.05F);
        }
        // spawn flat stubs 2 ticks early so clients can interpolate the eruption
        if (this.specialTicks == FISSURE_WARN - 2) {
            BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
            BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
            for (int i = 0; i < points.size(); i++) {
                this.fx.add(level, i % 2 == 0 ? obsidian : amethyst, points.get(i).add(0.0, -0.5, 0.0),
                        new Vector3f(), new Quaternionf(), new Vector3f(0.6F, 0.1F, 0.6F), false);
            }
        }
        if (this.specialTicks == FISSURE_WARN) {
            for (int i = 0; i < points.size(); i++) {
                float h = 2.2F + (i * 7 % 5) * 0.3F;
                this.fx.morph(points.size() + i, new Vector3f(0.0F, h * 0.5F, 0.0F),
                        new Quaternionf().rotationZ((i % 3 - 1) * 0.18F).rotateY(i),
                        new Vector3f(0.6F, h, 0.6F));
            }
            this.eruptFissure(level, points);
        }
        if (this.specialTicks >= FISSURE_WARN + FISSURE_LINGER) {
            this.endSpecial();
        }
    }

    private void eruptFissure(ServerLevel level, List<Vec3> points) {
        AABB area = new AABB(this.attackPos, this.attackPos).inflate(FISSURE_LENGTH + 1.0, 4.0, FISSURE_LENGTH + 1.0);
        for (LivingEntity victim : this.victims(level, area)) {
            double dy = victim.getY() - this.attackPos.y;
            if (dy < -1.8 || dy > 3.0) {
                continue;
            }
            double reach = 0.45 + victim.getBbWidth() * 0.5;
            boolean onLine = false;
            for (int i = 1; i < points.size() && !onLine; i++) {
                // previous point on the same line (the first step of each line starts at the centre)
                Vec3 a = (i - 1) % FISSURE_LENGTH == 0 ? this.attackPos : points.get(i - 1);
                onLine = horizontalDistance(victim.position(), a, points.get(i)) <= reach;
            }
            if (onLine && victim.hurt(this.damageSources().mobAttack(this), 8.0F)) {
                victim.push(0.0, 0.65, 0.0);
                victim.hurtMarked = true;
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0));
            }
        }
        this.soundAt(level, this.attackPos, SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.7F);
        this.soundAt(level, this.attackPos, SoundEvents.TRIDENT_THUNDER.value(), 0.9F, 0.8F);
        this.fxShake(level, this.attackPos, 1.2F, 12);
    }

    private static double horizontalDistance(Vec3 p, Vec3 a, Vec3 b) {
        double abx = b.x - a.x;
        double abz = b.z - a.z;
        double t = Mth.clamp(((p.x - a.x) * abx + (p.z - a.z) * abz) / (abx * abx + abz * abz), 0.0, 1.0);
        double dx = p.x - (a.x + abx * t);
        double dz = p.z - (a.z + abz * t);
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ------------------------------------------------------------ piranhas

    /** At most 2 per cast and 3 alive within 24 blocks. */
    private boolean trySummonPiranhas(ServerLevel level, LivingEntity target, boolean enraged) {
        if (enraged && !this.spawnedEnragePack) {
            this.spawnedEnragePack = true;
            this.piranhaCooldown = 0;
        }
        if (this.piranhaCooldown > 0) {
            return false;
        }
        int alive = level.getEntitiesOfClass(RiftPiranhaEntity.class, this.getBoundingBox().inflate(24.0),
                LivingEntity::isAlive).size();
        int count = Math.min(2, 3 - alive);
        if (count <= 0) {
            this.piranhaCooldown = 20;
            return false;
        }
        this.sound(level, SoundEvents.EVOKER_PREPARE_SUMMON, 1.3F, 0.7F);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY() + 0.6, this.getZ(),
                20, 1.8, 0.8, 1.8, 0.12);
        for (int i = 0; i < count; ++i) {
            RiftPiranhaEntity piranha = (RiftPiranhaEntity) ((EntityType<?>) ModEntities.RIFT_PIRANHA.get()).create(level);
            if (piranha != null) {
                double angle = Math.PI * 2.0 / count * i;
                piranha.moveTo(this.getX() + Math.cos(angle) * 2.8, this.getY() + 0.3,
                        this.getZ() + Math.sin(angle) * 2.8, this.getYRot(), 0.0F);
                piranha.setBossSummoned(true);
                piranha.setTarget(target);
                level.addFreshEntity(piranha);
            }
        }
        this.piranhaCooldown = enraged ? 180 : 260;
        this.recoveryTicks = RECOVERY_TICKS;
        return true;
    }

    // ------------------------------------------------------------ helpers

    private List<LivingEntity> victims(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive()
                && !(e instanceof RiftSharkEntity) && !(e instanceof RiftPiranhaEntity)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e));
    }

    private List<LivingEntity> cylinder(ServerLevel level, Vec3 c, double radius) {
        List<LivingEntity> inside = new ArrayList<>(this.victims(level, new AABB(c, c).inflate(radius, 5.0, radius)));
        inside.removeIf(e -> e.position().subtract(c).horizontalDistanceSqr() > radius * radius);
        return inside;
    }

    private void ringParticles(ServerLevel level, Vec3 c, double radius) {
        for (int i = 0; i < 32; i++) {
            double a = Math.PI * 2.0 * i / 32.0;
            level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * radius, c.y + 0.3,
                    c.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private void fxRing(ServerLevel level, Vec3 p, float radius, int color, int ticks) {
        PacketDistributor.sendToPlayersNear(level, (ServerPlayer) null, p.x, p.y, p.z, 48.0,
                new CombatFxPayload(1, p.x, p.y, p.z, this.getYRot(), color, radius, 0.0F, ticks));
    }

    private void fxShake(ServerLevel level, Vec3 p, float strength, int ticks) {
        PacketDistributor.sendToPlayersNear(level, (ServerPlayer) null, p.x, p.y, p.z, 56.0,
                new CombatFxPayload(2, p.x, p.y, p.z, 0.0F, 0, 0.0F, strength, ticks));
    }

    private void sound(ServerLevel level, SoundEvent event, float volume, float pitch) {
        this.soundAt(level, this.position(), event, volume, pitch);
    }

    private void soundAt(ServerLevel level, Vec3 p, SoundEvent event, float volume, float pitch) {
        level.playSound((Player) null, p.x, p.y, p.z, event, SoundSource.HOSTILE, volume, pitch);
    }

    // ------------------------------------------------------------ audio and loot

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.DROWNED_AMBIENT_WATER;
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.6F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ELDER_GUARDIAN_HURT;
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        super.playHurtSound(source);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.2F);
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.spawnAtLocation(new ItemStack((ItemLike) ModItems.RIFTFANG.get()));
        this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 1 + this.random.nextInt(3)));
        this.spawnAtLocation(new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + this.random.nextInt(3)));
        this.spawnAtLocation(new ItemStack(Items.COD, 2 + this.random.nextInt(2)));
    }
}
