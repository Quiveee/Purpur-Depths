package com.qitb.qitbcommand.entity;

import com.mojang.math.Transformation;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.UUID;

/**
 * Stationary arena tentacle summoned around the Rim of the expanded Rift Kraken Arena.
 * The entity is invisible and anchored to the rim; a chain of non-saved RiftDisplayPart
 * block displays forms the visible, swinging tentacle. Its slam is telegraphed on the
 * ground before impacting nearby players.
 */
public class RiftArenaTentacleEntity extends Monster {

    private static final int PART_COUNT = 7;
    private static final int STATE_IDLE = 0;
    private static final int STATE_WINDUP = 1;
    private static final int STATE_SLAM = 2;
    private static final int STATE_RECOVER = 3;
    private static final int WINDUP_TICKS = 22;
    private static final int SLAM_TICKS = 8;
    private static final int SLAM_IMPACT_TICK = 3;
    private static final int RECOVER_TICKS = 20;
    private static final int HIT_RECOIL_TICKS = 8;
    private static final int DEATH_ANIM_TICKS = 16;
    private static final DustParticleOptions VIOLET_DUST =
            new DustParticleOptions(new Vector3f(0.61F, 0.30F, 1.0F), 1.0F);
    private static final DustParticleOptions RED_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.19F, 0.24F), 1.05F);
    private static final double DETECT_RADIUS = 13.0D;
    private static final double SLAM_RADIUS = 2.8D;
    private static final double HITBOX_HALF_WIDTH = 1.5D;
    private static final double HITBOX_INWARD_REACH = 4.4D;
    private static final double HITBOX_TOP = 4.2D;
    /** Deck surface relative to the rim-ledge anchor (the rim ledge is one block above the deck). */
    private static final double ARENA_DECK_Y = -1.02D;
    private static final double SLAM_TIP_Y = ARENA_DECK_Y + 0.34D;

    private static final Queue<RiftArenaTentacleEntity> PENDING_DISPLAY_DISCARDS = new ArrayDeque<>();

    private final RiftDisplayPart[] parts = new RiftDisplayPart[PART_COUNT];
    private final BlockState[] displayedStates = new BlockState[PART_COUNT];
    private final Vec3[] partCenters = new Vec3[PART_COUNT];
    private boolean displayCleanupQueued;
    private boolean flashActive;
    private int hitRecoilTicks;
    private double hitRecoilSide = 1.0D;

    private UUID ownerKrakenId;
    private boolean homeSet;
    private double homeX;
    private double homeY;
    private double homeZ;
    private double outwardX = 1.0D;
    private double outwardZ = 0.0D;
    private float swayPhase;

    private int attackState = STATE_IDLE;
    private int stateTicks;
    private int cooldown = 18;
    private Vec3 slamDir = new Vec3(1.0D, 0.0D, 0.0D);
    private double slamReach = 5.5D;
    private boolean coordinatedSlam;
    private boolean empowered;

    public RiftArenaTentacleEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setNoGravity(true);
        this.setPersistenceRequired();
        this.setNoAi(true);
        this.setInvisible(true);
        this.swayPhase = this.random.nextFloat() * Mth.TWO_PI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 85.0D)
                .add(Attributes.ARMOR, 4.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    public void setOwnerKrakenId(UUID id) {
        this.ownerKrakenId = id;
    }

    void setEmpowered(boolean empowered) {
        this.empowered = empowered;
    }

    void triggerCoordinatedSlam(ServerLevel sl, Vec3 targetPos, double reachOverride) {
        if (this.isDeadOrDying() || this.isRemoved() || !this.homeSet) {
            return;
        }
        Vec3 delta = targetPos.subtract(this.homeX, this.homeY, this.homeZ);
        double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horiz > 1.0E-3D) {
            this.slamDir = new Vec3(delta.x / horiz, 0.0D, delta.z / horiz);
        } else {
            this.slamDir = new Vec3(-this.outwardX, 0.0D, -this.outwardZ);
        }
        this.slamReach = Mth.clamp(reachOverride > 0.0D ? reachOverride : horiz, 3.0D, 8.5D);
        this.coordinatedSlam = true;
        this.attackState = STATE_WINDUP;
        this.stateTicks = 0;
        this.cooldown = 0;
        sl.playSound(null, this.homeX, this.homeY + 1.0D, this.homeZ,
                SoundEvents.ELDER_GUARDIAN_HURT, SoundSource.HOSTILE, 0.85F, this.empowered ? 0.72F : 0.55F);
        this.spawnTelegraph(sl);
    }

    public UUID getOwnerKrakenId() {
        return this.ownerKrakenId;
    }

    public boolean isOwnedBy(UUID id) {
        return id != null && id.equals(this.ownerKrakenId);
    }

    public void setHomeAnchor(Vec3 pos, double outwardX, double outwardZ) {
        this.homeX = pos.x;
        this.homeY = pos.y;
        this.homeZ = pos.z;
        this.homeSet = true;
        double len = Math.sqrt(outwardX * outwardX + outwardZ * outwardZ);
        if (len > 1.0E-4D) {
            this.outwardX = outwardX / len;
            this.outwardZ = outwardZ / len;
        }
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected AABB makeBoundingBox() {
        if (!this.homeSet) {
            return super.makeBoundingBox();
        }
        double inwardX = -this.outwardX;
        double inwardZ = -this.outwardZ;
        double reachX = this.homeX + inwardX * HITBOX_INWARD_REACH;
        double reachZ = this.homeZ + inwardZ * HITBOX_INWARD_REACH;
        double minX = Math.min(this.homeX, reachX) - HITBOX_HALF_WIDTH;
        double maxX = Math.max(this.homeX, reachX) + HITBOX_HALF_WIDTH;
        double minZ = Math.min(this.homeZ, reachZ) - HITBOX_HALF_WIDTH;
        double maxZ = Math.max(this.homeZ, reachZ) + HITBOX_HALF_WIDTH;
        double minY = this.homeY + ARENA_DECK_Y - 0.05D;
        double maxY = this.homeY + HITBOX_TOP;
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {
        // Rooted to the arena rim.
    }

    @Override
    public void push(Entity entity) {
        // Rooted to the arena rim.
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.ownerKrakenId != null) {
            tag.putUUID("OwnerKraken", this.ownerKrakenId);
        }
        if (this.homeSet) {
            tag.putDouble("HomeX", this.homeX);
            tag.putDouble("HomeY", this.homeY);
            tag.putDouble("HomeZ", this.homeZ);
            tag.putDouble("OutwardX", this.outwardX);
            tag.putDouble("OutwardZ", this.outwardZ);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerKraken")) {
            this.ownerKrakenId = tag.getUUID("OwnerKraken");
        }
        if (tag.contains("HomeX") && tag.contains("HomeY") && tag.contains("HomeZ")) {
            this.homeX = tag.getDouble("HomeX");
            this.homeY = tag.getDouble("HomeY");
            this.homeZ = tag.getDouble("HomeZ");
            this.homeSet = true;
        }
        if (tag.contains("OutwardX") && tag.contains("OutwardZ")) {
            this.outwardX = tag.getDouble("OutwardX");
            this.outwardZ = tag.getDouble("OutwardZ");
        }
        if (this.homeSet) {
            this.setPos(this.homeX, this.homeY, this.homeZ);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel sl) || this.isRemoved()) {
            return;
        }
        this.setAirSupply(this.getMaxAirSupply());
        this.setDeltaMovement(Vec3.ZERO);
        if (this.hitRecoilTicks > 0) {
            this.hitRecoilTicks--;
        }

        if (!this.homeSet) {
            this.setHomeAnchor(this.position(), 1.0D, 0.0D);
        } else if (this.getX() != this.homeX || this.getY() != this.homeY || this.getZ() != this.homeZ) {
            this.setPos(this.homeX, this.homeY, this.homeZ);
        }

        if (this.ownerKrakenId != null) {
            Entity owner = sl.getEntity(this.ownerKrakenId);
            if (owner instanceof RiftKrakenEntity kraken && (!kraken.isAlive() || kraken.isRemoved())) {
                this.discard();
                return;
            }
        }

        if (this.isDeadOrDying()) {
            this.tickDisplay(sl);
            this.tickDeathBurst(sl);
            return;
        }

        this.tickAttack(sl);
        this.tickDisplay(sl);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && this.level() instanceof ServerLevel sl) {
            this.hitRecoilTicks = HIT_RECOIL_TICKS;
            this.hitRecoilSide = this.random.nextBoolean() ? 1.0D : -1.0D;
            Vec3 hitPos = this.pickHitPosition(source);
            sl.sendParticles(RED_DUST, hitPos.x, hitPos.y, hitPos.z,
                    10, 0.45D, 0.55D, 0.45D, 0.02D);
            sl.sendParticles(VIOLET_DUST, hitPos.x, hitPos.y, hitPos.z,
                    12, 0.50D, 0.60D, 0.50D, 0.03D);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, hitPos.x, hitPos.y, hitPos.z,
                    8, 0.35D, 0.45D, 0.35D, 0.05D);
            sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                    SoundEvents.ELDER_GUARDIAN_HURT, SoundSource.HOSTILE, 0.85F, 1.18F);
            sl.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                    SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 0.9F, 1.25F);
        }
        return damaged;
    }

    private Vec3 pickHitPosition(DamageSource source) {
        Entity attacker = source.getDirectEntity();
        Vec3 reference = attacker != null
                ? attacker.position().add(0.0D, attacker.getBbHeight() * 0.5D, 0.0D)
                : new Vec3(this.homeX, this.homeY + 1.0D, this.homeZ);
        Vec3 best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Vec3 center : this.partCenters) {
            if (center == null) {
                continue;
            }
            double distSq = center.distanceToSqr(reference);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = center;
            }
        }
        return best != null ? best : reference;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.queueDisplayCleanup();
        super.remove(reason);
    }

    @Override
    public void onRemovedFromLevel() {
        this.queueDisplayCleanup();
        super.onRemovedFromLevel();
    }

    private void queueDisplayCleanup() {
        if (!this.displayCleanupQueued) {
            this.displayCleanupQueued = true;
            PENDING_DISPLAY_DISCARDS.add(this);
        }
    }

    private void discardDisplays() {
        this.displayCleanupQueued = false;
        for (int i = 0; i < this.parts.length; i++) {
            if (this.parts[i] != null) {
                this.parts[i].discard();
                this.parts[i] = null;
            }
        }
    }

    static void flushPendingDisplayDiscards() {
        RiftArenaTentacleEntity tentacle;
        while ((tentacle = PENDING_DISPLAY_DISCARDS.poll()) != null) {
            tentacle.discardDisplays();
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SQUID_INK, this.homeX, this.homeY + 1.4D, this.homeZ,
                    28, 0.9D, 1.3D, 0.9D, 0.08D);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, this.homeX, this.homeY + 1.2D, this.homeZ,
                    22, 0.7D, 1.1D, 0.7D, 0.12D);
            sl.sendParticles(VIOLET_DUST, this.homeX, this.homeY + 1.2D, this.homeZ,
                    16, 0.65D, 1.0D, 0.65D, 0.03D);
            sl.playSound(null, this.homeX, this.homeY, this.homeZ, SoundEvents.ELDER_GUARDIAN_HURT,
                    SoundSource.HOSTILE, 1.1F, 0.58F);
            sl.playSound(null, this.homeX, this.homeY, this.homeZ, SoundEvents.SQUID_SQUIRT,
                    SoundSource.HOSTILE, 1.15F, 0.55F);
        }
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (!this.level().isClientSide && this.deathTime >= DEATH_ANIM_TICKS && !this.isRemoved()) {
            this.remove(RemovalReason.KILLED);
        }
    }

    private void tickDeathBurst(ServerLevel sl) {
        int step = this.deathTime - 1;
        if (step < 0 || step >= PART_COUNT) {
            return;
        }
        // Cascade from the tip down to the base as the tentacle curls in on itself.
        int segment = PART_COUNT - 1 - step;
        Vec3 center = this.partCenters[segment];
        if (center == null) {
            center = new Vec3(this.homeX, this.homeY + 1.0D, this.homeZ);
        }
        sl.sendParticles(ParticleTypes.SQUID_INK, center.x, center.y, center.z,
                10, 0.35D, 0.35D, 0.35D, 0.08D);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z,
                8, 0.30D, 0.30D, 0.30D, 0.10D);
        sl.sendParticles(VIOLET_DUST, center.x, center.y, center.z,
                8, 0.25D, 0.30D, 0.25D, 0.02D);
        sl.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z,
                3, 0.15D, 0.20D, 0.15D, 0.02D);
        float pitch = 0.55F + step * 0.09F;
        sl.playSound(null, center.x, center.y, center.z,
                SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 0.8F, pitch);
        if (step % 2 == 0) {
            sl.playSound(null, center.x, center.y, center.z,
                    SoundEvents.SQUID_SQUIRT, SoundSource.HOSTILE, 0.7F, 0.6F + step * 0.05F);
        }
    }

    private void tickAttack(ServerLevel sl) {
        if (this.attackState == STATE_IDLE && this.cooldown > 0) {
            this.cooldown--;
        }
        switch (this.attackState) {
            case STATE_IDLE -> {
                if (this.cooldown <= 0 && this.tickCount % 4 == 0) {
                    Player target = this.findTarget(sl);
                    if (target != null) {
                        this.beginSlam(sl, target);
                    }
                }
            }
            case STATE_WINDUP -> {
                this.stateTicks++;
                if (!this.coordinatedSlam && this.stateTicks <= 9) {
                    Player target = this.findTarget(sl);
                    if (target != null) {
                        this.aimAt(target);
                    }
                }
                this.spawnTelegraph(sl);
                if (this.stateTicks % 4 == 1) {
                    float pitch = 0.65F + Math.min(1.0F, this.stateTicks / (float) WINDUP_TICKS) * 0.75F;
                    sl.playSound(null, this.homeX, this.homeY + 1.0D, this.homeZ,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.25F, pitch);
                }
                if (this.stateTicks >= WINDUP_TICKS) {
                    this.attackState = STATE_SLAM;
                    this.stateTicks = 0;
                }
            }
            case STATE_SLAM -> {
                this.stateTicks++;
                if (this.stateTicks == SLAM_IMPACT_TICK) {
                    this.impact(sl);
                }
                if (this.stateTicks >= SLAM_TICKS) {
                    this.attackState = STATE_RECOVER;
                    this.stateTicks = 0;
                }
            }
            case STATE_RECOVER -> {
                this.stateTicks++;
                if (this.stateTicks >= RECOVER_TICKS) {
                    this.attackState = STATE_IDLE;
                    this.stateTicks = 0;
                    this.coordinatedSlam = false;
                    this.cooldown = 28 + this.random.nextInt(24);
                }
            }
            default -> {
                this.attackState = STATE_IDLE;
                this.stateTicks = 0;
            }
        }
    }

    private Player findTarget(ServerLevel sl) {
        Player player = sl.getNearestPlayer(this, DETECT_RADIUS);
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            return null;
        }
        return player;
    }

    private void beginSlam(ServerLevel sl, Player target) {
        this.attackState = STATE_WINDUP;
        this.stateTicks = 0;
        this.cooldown = 0;
        this.aimAt(target);
        sl.playSound(null, this.homeX, this.homeY + 1.0D, this.homeZ,
                SoundEvents.ELDER_GUARDIAN_HURT, SoundSource.HOSTILE, 0.8F, 0.55F);
        this.spawnTelegraph(sl);
    }

    private void aimAt(Player target) {
        Vec3 delta = target.position().subtract(this.homeX, this.homeY, this.homeZ);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontal > 1.0E-3D) {
            this.slamDir = new Vec3(delta.x / horizontal, 0.0D, delta.z / horizontal);
            this.slamReach = Mth.clamp(horizontal, 2.6D, 7.4D);
        }
    }

    private Vec3 impactPoint() {
        return new Vec3(this.homeX + this.slamDir.x * this.slamReach,
                this.homeY + ARENA_DECK_Y + 0.12D,
                this.homeZ + this.slamDir.z * this.slamReach);
    }

    private void spawnTelegraph(ServerLevel sl) {
        Vec3 impact = this.impactPoint();
        int ringPoints = 18;
        boolean bright = this.attackState == STATE_WINDUP
                && this.stateTicks > WINDUP_TICKS - 7;
        for (int i = 0; i < ringPoints; i++) {
            double a = (Math.PI * 2.0D * i) / ringPoints;
            sl.sendParticles(bright ? ParticleTypes.END_ROD : ParticleTypes.WITCH,
                    impact.x + Math.cos(a) * SLAM_RADIUS, impact.y + 0.08D,
                    impact.z + Math.sin(a) * SLAM_RADIUS,
                    1, 0.01D, 0.01D, 0.01D, 0.0D);
        }
        double trailY = this.homeY + ARENA_DECK_Y + 0.14D;
        for (int i = 1; i <= 4; i++) {
            double d = this.slamReach * i / 4.0D;
            double t = i / 4.0D;
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    this.homeX + this.slamDir.x * d, Mth.lerp(t, this.homeY + 0.08D, trailY),
                    this.homeZ + this.slamDir.z * d,
                    1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    private void impact(ServerLevel sl) {
        Vec3 impact = this.impactPoint();
        sl.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.ELDER_GUARDIAN_HURT_LAND, SoundSource.HOSTILE, 1.1F, 0.68F);
        sl.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.2F, 0.72F);
        sl.sendParticles(ParticleTypes.SPLASH, impact.x, impact.y + 0.35D, impact.z,
                26, SLAM_RADIUS * 0.75D, 0.28D, SLAM_RADIUS * 0.75D, 0.16D);
        for (int i = 0; i < 20; i++) {
            double a = (Math.PI * 2.0D * i) / 20.0D;
            sl.sendParticles(ParticleTypes.END_ROD,
                    impact.x + Math.cos(a) * SLAM_RADIUS, impact.y + 0.12D,
                    impact.z + Math.sin(a) * SLAM_RADIUS,
                    1, 0.02D, 0.02D, 0.02D, 0.01D);
        }

        AABB box = new AABB(impact.x - SLAM_RADIUS, this.homeY - 1.5D, impact.z - SLAM_RADIUS,
                impact.x + SLAM_RADIUS, this.homeY + 4.5D, impact.z + SLAM_RADIUS);
        for (Player player : sl.getEntitiesOfClass(Player.class, box)) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
                continue;
            }
            double hd = Math.hypot(player.getX() - impact.x, player.getZ() - impact.z);
            if (hd > SLAM_RADIUS) {
                continue;
            }
            if (player.hurt(this.damageSources().mobAttack(this), 9.0F)) {
                Vec3 push = player.position().subtract(impact).multiply(1.0D, 0.0D, 1.0D);
                if (push.lengthSqr() < 1.0E-4D) {
                    push = this.slamDir.scale(0.8D);
                } else {
                    push = push.normalize().scale(0.9D);
                }
                player.setDeltaMovement(player.getDeltaMovement().add(push.x, 0.35D, push.z));
                player.hurtMarked = true;
            }
        }
    }

    private void tickDisplay(ServerLevel sl) {
        if (!this.homeSet) {
            return;
        }
        double phase = this.tickCount * 0.085D + this.swayPhase;
        double idleReach = 4.6D + 0.5D * Math.sin(phase);
        double idleTipY = -0.28D + 0.35D * Math.sin(phase * 0.8D + 1.1D);
        double idlePeak = 6.4D + 0.3D * Math.sin(phase * 0.6D);
        double idlePeakFwd = 0.90D;
        double idleSide = 1.45D * Math.sin(phase * 0.72D);

        double inwardX = -this.outwardX;
        double inwardZ = -this.outwardZ;

        double dirX;
        double dirZ;
        double reach;
        double tipY;
        double peak;
        double peakFwd;
        double side;
        double tipSide;

        if (this.attackState == STATE_IDLE) {
            dirX = inwardX;
            dirZ = inwardZ;
            reach = idleReach;
            tipY = idleTipY;
            peak = idlePeak;
            peakFwd = idlePeakFwd;
            side = idleSide;
            tipSide = idleSide * 0.55D;
        } else if (this.attackState == STATE_WINDUP) {
            dirX = this.slamDir.x;
            dirZ = this.slamDir.z;
            double p = Mth.clamp(this.stateTicks / (double) WINDUP_TICKS, 0.0D, 1.0D);
            double e = p * p * (3.0D - 2.0D * p);
            reach = Mth.lerp(e, idleReach, -1.8D);
            tipY = Mth.lerp(e, idleTipY, 3.6D);
            peak = Mth.lerp(e, idlePeak, 7.6D);
            peakFwd = Mth.lerp(e, idlePeakFwd, -1.1D);
            side = Math.sin(phase * 2.0D) * (1.0D - e) * 0.45D;
            tipSide = -side * 0.5D;
        } else if (this.attackState == STATE_SLAM) {
            dirX = this.slamDir.x;
            dirZ = this.slamDir.z;
            double p = Mth.clamp((this.stateTicks - 1) / 2.0D, 0.0D, 1.0D);
            double e = p * p * (3.0D - 2.0D * p);
            reach = Mth.lerp(e, -1.8D, this.slamReach + 0.45D);
            tipY = Mth.lerp(e, 3.6D, SLAM_TIP_Y);
            peak = Mth.lerp(e, 7.6D, 4.2D);
            peakFwd = Mth.lerp(e, -1.1D, this.slamReach * 0.35D);
            side = 0.0D;
            tipSide = 0.0D;
        } else {
            dirX = inwardX;
            dirZ = inwardZ;
            double p = Mth.clamp(this.stateTicks / (double) RECOVER_TICKS, 0.0D, 1.0D);
            double e = p * p * (3.0D - 2.0D * p);
            reach = Mth.lerp(e, this.slamReach + 0.45D, idleReach);
            tipY = Mth.lerp(e, SLAM_TIP_Y, idleTipY);
            peak = Mth.lerp(e, 4.2D, idlePeak);
            peakFwd = Mth.lerp(e, this.slamReach * 0.35D, idlePeakFwd);
            side = Mth.lerp(e, 0.0D, idleSide);
            tipSide = Mth.lerp(e, 0.0D, idleSide * 0.55D);
        }

        double deathProgress = this.isDeadOrDying()
                ? Mth.clamp(this.deathTime / (double) DEATH_ANIM_TICKS, 0.0D, 1.0D)
                : 0.0D;
        if (deathProgress > 0.0D) {
            double e = deathProgress * deathProgress * (3.0D - 2.0D * deathProgress);
            double curlSide = Math.sin(this.deathTime * 0.65D + this.swayPhase) * 2.2D * e;
            dirX = inwardX;
            dirZ = inwardZ;
            reach = Mth.lerp(e, 4.6D, 1.2D);
            tipY = Mth.lerp(e, -0.28D, SLAM_TIP_Y);
            peak = Mth.lerp(e, 6.4D, 2.2D);
            peakFwd = Mth.lerp(e, 0.90D, 1.6D);
            side = curlSide;
            tipSide = -curlSide * 1.35D;
        }

        double recoilEnvelope = this.hitRecoilTicks > 0
                ? this.hitRecoilTicks / (double) HIT_RECOIL_TICKS : 0.0D;
        if (recoilEnvelope > 0.0D && deathProgress <= 0.0D) {
            double flinch = Mth.sin((float) recoilEnvelope * Mth.HALF_PI) * this.hitRecoilSide;
            side += flinch * 2.4D;
            tipSide -= flinch * 1.8D;
            peak -= Math.abs(flinch) * 1.1D;
            reach -= Math.abs(flinch) * 0.55D;
        }

        double perpX = -dirZ;
        double perpZ = dirX;
        Vector3f p0 = new Vector3f(0.0F, 0.12F, 0.0F);
        Vector3f p1 = new Vector3f(
                (float) (dirX * peakFwd + perpX * side),
                (float) peak,
                (float) (dirZ * peakFwd + perpZ * side));
        Vector3f p2 = new Vector3f(
                (float) (dirX * reach + perpX * tipSide),
                (float) tipY,
                (float) (dirZ * reach + perpZ * tipSide));

        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState moss = ModBlocks.RIFT_MOSS.get().defaultBlockState();
        BlockState remains = ModBlocks.RIFT_REMAINS.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
        BlockState tendril = ModBlocks.RIFT_TENDRIL.get().defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, true);
        BlockState redFlash = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState violetFlash = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        boolean flashing = this.hitRecoilTicks > 0 || this.isDeadOrDying();
        boolean flashChanged = flashing != this.flashActive;
        this.flashActive = flashing;
        float deathScale = 1.0F - 0.30F * (float) deathProgress;

        Vec3 anchor = new Vec3(this.homeX, this.homeY, this.homeZ);
        Vector3f previous = new Vector3f(p0);
        for (int i = 0; i < PART_COUNT; i++) {
            float t = (i + 1) / (float) PART_COUNT;
            Vector3f next = bezier(p0, p1, p2, t);
            Vector3f mid = new Vector3f(previous).add(next).mul(0.5F);
            Vector3f seg = new Vector3f(next).sub(previous);
            float segLen = Math.max(seg.length(), 0.28F);
            Vector3f unit = seg.lengthSquared() > 1.0E-6F
                    ? new Vector3f(seg).normalize()
                    : new Vector3f(0.0F, 1.0F, 0.0F);
            Quaternionf rot = new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), unit);
            float taper = 1.0F - (i / (float) (PART_COUNT - 1)) * 0.62F;
            float thickness = 1.84F * taper * deathScale;
            Vector3f size = new Vector3f(thickness, segLen + 0.32F, thickness);

            BlockState state;
            boolean glow;
            if (i == PART_COUNT - 2) {
                state = bulb;
                glow = true;
            } else if (i == PART_COUNT - 1) {
                state = tendril;
                glow = true;
            } else if (i % 3 == 0) {
                state = slate;
                glow = false;
            } else if (i % 3 == 1) {
                state = moss;
                glow = false;
            } else {
                state = remains;
                glow = false;
            }
            if (flashing) {
                state = ((this.tickCount / 2) + i) % 2 == 0 ? redFlash : violetFlash;
            }

            Transformation transform = RiftDisplayPart.box(mid, rot, size);
            RiftDisplayPart part = this.parts[i];
            if (part == null || part.isRemoved()) {
                this.parts[i] = RiftDisplayPart.spawn(sl, state, anchor, transform, glow || flashing, 2);
                this.displayedStates[i] = state;
            } else {
                part.setPos(anchor.x, anchor.y, anchor.z);
                if (flashChanged) {
                    part.setBrightnessOverride(glow || flashing ? new Brightness(15, 15) : null);
                }
                if (this.displayedStates[i] != state) {
                    part.setBlockState(state);
                    this.displayedStates[i] = state;
                }
                part.morph(transform);
            }
            this.partCenters[i] = new Vec3(anchor.x + mid.x, anchor.y + mid.y, anchor.z + mid.z);
            previous = next;
        }
    }

    private static Vector3f bezier(Vector3f a, Vector3f b, Vector3f c, float t) {
        float inv = 1.0F - t;
        float w0 = inv * inv;
        float w1 = 2.0F * inv * t;
        float w2 = t * t;
        return new Vector3f(
                a.x * w0 + b.x * w1 + c.x * w2,
                a.y * w0 + b.y * w1 + c.y * w2,
                a.z * w0 + b.z * w1 + c.z * w2);
    }

    @Override
    public Component getName() {
        return Component.literal("Arena Tentacle");
    }
}
