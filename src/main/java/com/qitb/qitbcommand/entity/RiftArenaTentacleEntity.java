package com.qitb.qitbcommand.entity;

import com.mojang.math.Transformation;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
    private static final double DETECT_RADIUS = 13.0D;
    private static final double SLAM_RADIUS = 2.8D;

    private static final Queue<RiftArenaTentacleEntity> PENDING_DISPLAY_DISCARDS = new ArrayDeque<>();

    private final RiftDisplayPart[] parts = new RiftDisplayPart[PART_COUNT];
    private boolean displayCleanupQueued;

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
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        this.setAirSupply(this.getMaxAirSupply());
        this.setDeltaMovement(Vec3.ZERO);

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
            return;
        }

        this.tickAttack(sl);
        this.tickDisplay(sl);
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
            sl.playSound(null, this.homeX, this.homeY, this.homeZ, SoundEvents.ELDER_GUARDIAN_HURT,
                    SoundSource.HOSTILE, 1.1F, 0.58F);
        }
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (!this.level().isClientSide && this.deathTime >= 12 && !this.isRemoved()) {
            this.remove(RemovalReason.KILLED);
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
                if (this.stateTicks <= 9) {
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
                this.homeY + 0.12D,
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
        for (int i = 1; i <= 4; i++) {
            double d = this.slamReach * i / 4.0D;
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    this.homeX + this.slamDir.x * d, this.homeY + 0.16D,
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
        double idleReach = 1.55D + 0.35D * Math.sin(phase);
        double idleTipY = 1.05D + 0.35D * Math.sin(phase * 0.8D + 1.1D);
        double idlePeak = 4.4D + 0.25D * Math.sin(phase * 0.6D);
        double idlePeakFwd = 0.80D;
        double idleSide = 0.85D * Math.sin(phase * 0.72D);

        double dirX;
        double dirZ;
        double reach;
        double tipY;
        double peak;
        double peakFwd;
        double side;
        double tipSide;

        if (this.attackState == STATE_IDLE) {
            dirX = this.outwardX;
            dirZ = this.outwardZ;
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
            reach = Mth.lerp(e, 1.4D, -1.7D);
            tipY = Mth.lerp(e, 1.0D, 2.8D);
            peak = Mth.lerp(e, 4.4D, 5.7D);
            peakFwd = Mth.lerp(e, 0.6D, -0.7D);
            side = Math.sin(phase * 2.0D) * (1.0D - e) * 0.3D;
            tipSide = -side * 0.5D;
        } else if (this.attackState == STATE_SLAM) {
            dirX = this.slamDir.x;
            dirZ = this.slamDir.z;
            double p = Mth.clamp((this.stateTicks - 1) / 2.0D, 0.0D, 1.0D);
            double e = p * p * (3.0D - 2.0D * p);
            reach = Mth.lerp(e, -1.7D, this.slamReach + 0.35D);
            tipY = Mth.lerp(e, 2.8D, 0.25D);
            peak = Mth.lerp(e, 5.7D, 3.25D);
            peakFwd = Mth.lerp(e, -0.7D, this.slamReach * 0.45D);
            side = 0.0D;
            tipSide = 0.0D;
        } else {
            dirX = this.outwardX;
            dirZ = this.outwardZ;
            double p = Mth.clamp(this.stateTicks / (double) RECOVER_TICKS, 0.0D, 1.0D);
            double e = p * p * (3.0D - 2.0D * p);
            reach = Mth.lerp(e, this.slamReach + 0.35D, idleReach);
            tipY = Mth.lerp(e, 0.25D, idleTipY);
            peak = Mth.lerp(e, 3.25D, idlePeak);
            peakFwd = Mth.lerp(e, this.slamReach * 0.45D, idlePeakFwd);
            side = Mth.lerp(e, 0.0D, idleSide);
            tipSide = Mth.lerp(e, 0.0D, idleSide * 0.55D);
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

        Vec3 anchor = new Vec3(this.homeX, this.homeY, this.homeZ);
        Vector3f previous = new Vector3f(p0);
        for (int i = 0; i < PART_COUNT; i++) {
            float t = (i + 1) / (float) PART_COUNT;
            Vector3f next = bezier(p0, p1, p2, t);
            Vector3f mid = new Vector3f(previous).add(next).mul(0.5F);
            Vector3f seg = new Vector3f(next).sub(previous);
            float segLen = Math.max(seg.length(), 0.14F);
            Vector3f unit = seg.lengthSquared() > 1.0E-6F
                    ? new Vector3f(seg).normalize()
                    : new Vector3f(0.0F, 1.0F, 0.0F);
            Quaternionf rot = new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), unit);
            float taper = 1.0F - (i / (float) (PART_COUNT - 1)) * 0.62F;
            float thickness = 0.92F * taper;
            Vector3f size = new Vector3f(thickness, segLen + 0.16F, thickness);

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

            Transformation transform = RiftDisplayPart.box(mid, rot, size);
            RiftDisplayPart part = this.parts[i];
            if (part == null || part.isRemoved()) {
                this.parts[i] = RiftDisplayPart.spawn(sl, state, anchor, transform, glow, 2);
            } else {
                part.setPos(anchor.x, anchor.y, anchor.z);
                part.morph(transform);
            }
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
