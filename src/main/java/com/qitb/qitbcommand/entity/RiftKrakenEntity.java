package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModConfig;
import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.ModSounds;
import com.qitb.qitbcommand.RiftAltarBlock;
import com.qitb.qitbcommand.TrenchPylonEvents;
import com.qitb.qitbcommand.network.CombatFxPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import com.qitb.qitbcommand.worldgen.RiftKrakenArenaSavedData;
import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

/**
 * Anchored Desolate Rifts boss summoned exclusively at a Rift Altar using a Rift Core.
 *  - Firmly tethered to its Rift Altar at the center of the arena
 *  - Phase 1 (100%–50% HP, Purple bar) & Phase 2 Unleashed (<50% HP, Red bar)
 *  - Abilities:
 *      1. Tentacle Lash (telegraphed radial whip slam)
 *      2. Abyssal Pull (tentacle tether yank + Slowness)
 *      3. Rift Bolt Barrage (volley of 3/5 homing-tipped void orbs)
 *      4. Void Maelstrom (swirling altar vortex ending in an implosion)
 *      5. Abyssal Slam (high rise + double expanding shockwave ring)
 *      6. Rift Swarm Call (Phase 2: summons up to 3 Rift Piranhas, capped at 4 nearby)
 *      7. Ink Shroud (60% damage reduction + Darkness aura)
 *  - Trench Pylon Counter: active Trench Pylons within 22 blocks pierce Ink Shroud,
 *    interrupt Void Maelstrom, expose glowing weak points (+50% damage), and stagger!
 *  - Completed 4-pedestal Pylon Ring: weakens Ink Shroud / Darkness pressure, grants
 *    +15% damage against the Kraken, and periodically buffs players inside the arena.
 */
public class RiftKrakenEntity extends Monster {

    public static final int ATTACK_NONE = 0;
    public static final int ATTACK_LASH = 1;
    public static final int ATTACK_PULL = 2;
    public static final int ATTACK_BARRAGE = 3;
    public static final int ATTACK_MAELSTROM = 4;
    public static final int ATTACK_SLAM = 5;
    public static final int ATTACK_SUMMON = 6;

    private static final double ANCHOR_HOVER_Y = 3.4D;
    private static final double MAX_HORIZONTAL_DRIFT = 8.5D;
    private static final double MAX_VERTICAL_DRIFT = 5.5D;
    private static final double ARENA_RADIUS = RiftKrakenArenaSavedData.ARENA_RADIUS;
    private static final int ARENA_TENTACLE_COUNT = 6;
    private static final int INTRO_DURATION_TICKS = 40;
    private static final int DEATH_SEQUENCE_TICKS = 30;
    private static final float PHASE_THREE_THRESHOLD = 0.15F;
    private static final int FINAL_IMPLOSION_DURATION_TICKS = 400;
    private static final double FINAL_IMPLOSION_RADIUS = ARENA_RADIUS + 4.0D;
    private static final float FINAL_IMPLOSION_MAX_DAMAGE = 36.0F;
    private static final float FINAL_IMPLOSION_MIN_DAMAGE = 18.0F;
    private static final int FX_PURPLE = 0x9B4DFF;
    private static final int FX_CRIMSON = 0xFF3878;
    private static final int FX_CYAN = 0x6EF5EB;
    private static final Queue<RiftKrakenEntity> PENDING_DISPLAY_DISCARDS = new ArrayDeque<>();
    // Layered Sabre-style void palette
    private static final DustParticleOptions PURPLE_DUST =
            new DustParticleOptions(new Vector3f(0.61F, 0.30F, 1.0F), 1.0F);
    private static final DustParticleOptions DEEP_DUST =
            new DustParticleOptions(new Vector3f(0.37F, 0.20F, 0.56F), 0.8F);
    private static final DustParticleOptions AIR_DUST =
            new DustParticleOptions(new Vector3f(0.94F, 0.82F, 1.0F), 1.2F);

    private static final EntityDataAccessor<Boolean> SHROUDED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EXPOSED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ENRAGED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_ANIM =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ATTACK_TYPE =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.qitbcommand.rift_kraken"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
    );
    private final ServerBossEvent rimTentacleBossEvent = new ServerBossEvent(
            Component.translatable("bossbar.qitbcommand.rim_tentacles"),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_6
    );

    private BlockPos anchorPos = null;
    private int attackCooldown = 50;
    private int shroudTimer = 0;
    private int shroudCooldown = 140;
    private boolean arenaPylonRingActive = false;
    private int staggerTicks = 0;
    private int phaseTransitionDone = 0;
    private boolean phaseThreeTriggered = false;
    private int finalImplosionTicks = 0;
    private boolean finalImplosionFired = false;
    private int lastAttackType = ATTACK_NONE;

    // Active channeled abilities
    private int pendingLashTicks = 0;
    private int maelstromTicks = 0;
    private int slamTicks = 0;
    private double slamRingRadius = 0.0D;
    private int barrageShotsLeft = 0;
    private int barrageDelay = 0;
    private int summonCooldown = 200;

    // Lightweight server-side tracked rift projectiles
    private final List<RiftOrb> activeOrbs = new ArrayList<>();

    // Summoned arena rim tentacles that shield the Kraken while any remain alive
    private final List<UUID> tentacleIds = new ArrayList<>();
    private boolean displayCleanupQueued;
    private boolean removeTentaclesOnCleanup;
    private int aliveTentacleCount;
    private int previousAliveTentacles;
    private int introTicks;
    private int coordinatedCooldown = 95;
    private int waveTicksRemaining;
    private int waveIndex;
    private boolean useWaveNext = true;

    private static final class RiftOrb {
        Vec3 pos;
        Vec3 vel;
        int age;
        final int maxAge;

        RiftOrb(Vec3 pos, Vec3 vel, int maxAge) {
            this.pos = pos;
            this.vel = vel;
            this.maxAge = maxAge;
        }
    }

    public RiftKrakenEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 350;
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.setNoAi(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 380.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.ARMOR, 9.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.14D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHROUDED, false);
        builder.define(EXPOSED, false);
        builder.define(ENRAGED, false);
        builder.define(ATTACK_ANIM, 0);
        builder.define(ATTACK_TYPE, ATTACK_NONE);
    }

    public boolean isShrouded() {
        return this.entityData.get(SHROUDED);
    }

    public boolean isExposed() {
        return this.entityData.get(EXPOSED);
    }

    public boolean isEnraged() {
        return this.entityData.get(ENRAGED);
    }

    public int getAttackAnim() {
        return this.entityData.get(ATTACK_ANIM);
    }

    public int getAttackType() {
        return this.entityData.get(ATTACK_TYPE);
    }

    public void setAnchorPos(BlockPos pos) {
        this.anchorPos = pos.immutable();
    }

    public BlockPos getAnchorPos() {
        return this.anchorPos;
    }

    public void beginSummonIntro() {
        this.introTicks = INTRO_DURATION_TICKS;
        this.attackCooldown = 30;
    }

    private static void sendCombatFx(ServerLevel sl, int fxType, double x, double y, double z,
                                     float yaw, int color, float scale, float intensity, int duration) {
        PacketDistributor.sendToPlayersNear(sl, null, x, y, z, 52.0D,
                new CombatFxPayload(fxType, x, y, z, yaw, color, scale, intensity, duration));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        // Add the blue rim-tentacle bar first so it stacks above the main Kraken bar.
        this.rimTentacleBossEvent.addPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.rimTentacleBossEvent.removePlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.anchorPos != null) {
            tag.putLong("AnchorPos", this.anchorPos.asLong());
        }
        tag.putBoolean("Enraged", this.isEnraged());
        tag.putBoolean("PhaseThreeTriggered", this.phaseThreeTriggered);
        tag.putInt("FinalImplosionTicks", this.finalImplosionTicks);
        tag.putBoolean("FinalImplosionFired", this.finalImplosionFired);
        if (!this.tentacleIds.isEmpty()) {
            ListTag tentacleList = new ListTag();
            for (UUID id : this.tentacleIds) {
                tentacleList.add(StringTag.valueOf(id.toString()));
            }
            tag.put("TentacleIds", tentacleList);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorPos")) {
            this.anchorPos = BlockPos.of(tag.getLong("AnchorPos"));
        }
        if (tag.getBoolean("Enraged")) {
            this.entityData.set(ENRAGED, true);
            this.phaseTransitionDone = 1;
        }
        this.phaseThreeTriggered = tag.getBoolean("PhaseThreeTriggered");
        this.finalImplosionTicks = Math.max(0, tag.getInt("FinalImplosionTicks"));
        this.finalImplosionFired = tag.getBoolean("FinalImplosionFired");
        if (this.phaseThreeTriggered) {
            this.entityData.set(ENRAGED, true);
            this.phaseTransitionDone = 1;
        }
        this.tentacleIds.clear();
        ListTag tentacleList = tag.getList("TentacleIds", Tag.TAG_STRING);
        for (int i = 0; i < tentacleList.size(); i++) {
            try {
                this.tentacleIds.add(UUID.fromString(((StringTag) tentacleList.get(i)).getAsString()));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed saved IDs; missing IDs are skipped when recomputing the shield.
            }
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide && this.phaseThreeTriggered && this.finalImplosionTicks > 0 && !this.finalImplosionFired) {
            this.cancelFinalImplosion();
        }
        super.die(source);
        if (!this.level().isClientSide) {
            this.removeAllBossBarPlayers();
            this.queueDisplayCleanup(true);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) {
            this.finalImplosionTicks = 0;
            this.removeAllBossBarPlayers();
        }
        boolean destroyed = reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED;
        this.queueDisplayCleanup(destroyed);
        if (destroyed
                && this.level() instanceof ServerLevel sl
                && this.anchorPos != null) {
            RiftAltarBlock.deactivateAt(sl, this.anchorPos);
        }
        super.remove(reason);
    }

    /** Chunk unload and dimension change skip remove(), but both end up here. */
    @Override
    public void onRemovedFromLevel() {
        if (!this.level().isClientSide) {
            this.removeAllBossBarPlayers();
        }
        this.queueDisplayCleanup(false);
        super.onRemovedFromLevel();
    }

    /**
     * Tentacle and display cleanup is deferred to ServerTickEvent.Post, matching
     * RiftSharkEntity, because discarding display entities synchronously during remove()
     * can mutate the entity section while the chunk is still streaming.
     */
    private void queueDisplayCleanup(boolean removeTentacles) {
        if (removeTentacles) {
            this.removeTentaclesOnCleanup = true;
        }
        if (!this.displayCleanupQueued) {
            this.displayCleanupQueued = true;
            PENDING_DISPLAY_DISCARDS.add(this);
        }
    }

    static void flushPendingDisplayDiscards() {
        RiftKrakenEntity kraken;
        while ((kraken = PENDING_DISPLAY_DISCARDS.poll()) != null) {
            kraken.discardQueuedDisplays();
        }
    }

    private void discardQueuedDisplays() {
        this.displayCleanupQueued = false;
        boolean removeTentacles = this.removeTentaclesOnCleanup;
        this.removeTentaclesOnCleanup = false;
        this.removeAllBossBarPlayers();
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        if (removeTentacles) {
            this.discardTrackedTentacles(sl);
            this.tentacleIds.clear();
            this.aliveTentacleCount = 0;
        }
    }

    private void updateRimTentacleBossBar() {
        this.rimTentacleBossEvent.setProgress(Mth.clamp(
                this.aliveTentacleCount / (float) ARENA_TENTACLE_COUNT, 0.0F, 1.0F));
        if (this.aliveTentacleCount > 0) {
            this.rimTentacleBossEvent.setVisible(true);
            for (ServerPlayer player : this.bossEvent.getPlayers()) {
                this.rimTentacleBossEvent.addPlayer(player);
            }
        } else {
            this.rimTentacleBossEvent.setVisible(false);
            this.rimTentacleBossEvent.removeAllPlayers();
        }
    }

    private void removeAllBossBarPlayers() {
        this.rimTentacleBossEvent.setVisible(false);
        this.rimTentacleBossEvent.removeAllPlayers();
        this.bossEvent.removeAllPlayers();
    }

    private void discardTrackedTentacles(ServerLevel sl) {
        for (UUID id : new ArrayList<>(this.tentacleIds)) {
            Entity entity = sl.getEntity(id);
            if (entity instanceof RiftArenaTentacleEntity tentacle) {
                tentacle.discard();
            }
        }
        BlockPos center = this.anchorPos != null ? this.anchorPos : this.blockPosition();
        AABB search = new AABB(center).inflate(ARENA_RADIUS + 8.0D, 18.0D, ARENA_RADIUS + 8.0D);
        for (RiftArenaTentacleEntity tentacle : sl.getEntitiesOfClass(RiftArenaTentacleEntity.class, search,
                t -> this.getUUID().equals(t.getOwnerKrakenId()))) {
            tentacle.discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean ringActive = false;
        if (this.level() instanceof ServerLevel sl) {
            if (this.introTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return false;
            }
            if (this.introTicks == 0) {
                this.ensureArenaTentacles(sl);
            }
            if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && this.refreshTentacleShield(sl)) {
                this.playShieldCue(sl, source);
                return false;
            }
            ringActive = this.updateArenaPylonRing(sl);
        }
        float finalAmount = amount;
        if (this.isExposed()) {
            finalAmount *= 1.5F;
        } else if (this.isShrouded()) {
            finalAmount *= ringActive ? 0.5F : 0.4F;
        }
        if (ringActive) {
            finalAmount *= 1.15F;
        }
        return super.hurt(source, finalAmount);
    }

    public int getAliveTentacleCount() {
        return this.aliveTentacleCount;
    }

    private void ensureArenaTentacles(ServerLevel sl) {
        if (this.phaseThreeTriggered || this.anchorPos == null || !this.tentacleIds.isEmpty()) {
            return;
        }
        double centerX = this.anchorPos.getX() + 0.5D;
        double centerZ = this.anchorPos.getZ() + 0.5D;
        int baseY = this.anchorPos.getY();
        double ringRadius = RiftKrakenArenaSavedData.ARENA_TENTACLE_RING_RADIUS;
        int spawned = 0;
        for (int i = 0; i < ARENA_TENTACLE_COUNT; i++) {
            if (this.spawnSingleRimTentacle(sl, i, centerX, centerZ, baseY, ringRadius, false)) {
                spawned++;
            }
        }
        if (spawned > 0) {
            sl.playSound(null, this.anchorPos, SoundEvents.EVOKER_PREPARE_SUMMON,
                    SoundSource.HOSTILE, 1.4F, 0.58F);
        }
    }

    private boolean spawnSingleRimTentacle(ServerLevel sl, int slotIndex, double centerX, double centerZ,
                                           int baseY, double ringRadius, boolean empowered) {
        double angle = (Math.PI * 2.0D * slotIndex) / ARENA_TENTACLE_COUNT + Math.PI / 6.0D;
        double outX = Math.cos(angle);
        double outZ = Math.sin(angle);
        Vec3 anchor = this.findTentacleAnchor(sl, centerX, centerZ, outX, outZ, ringRadius, baseY);
        RiftArenaTentacleEntity tentacle = ModEntities.RIFT_ARENA_TENTACLE.get().create(sl);
        if (tentacle == null) {
            return false;
        }
        tentacle.setOwnerKrakenId(this.getUUID());
        tentacle.setHomeAnchor(anchor, outX, outZ);
        tentacle.setEmpowered(empowered);
        tentacle.moveTo(anchor.x, anchor.y, anchor.z, this.getYRot(), 0.0F);
        if (sl.addFreshEntity(tentacle)) {
            this.tentacleIds.add(tentacle.getUUID());
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, anchor.x, anchor.y + 0.7D, anchor.z,
                    8, 0.55D, 1.2D, 0.55D, 0.10D);
            sl.sendParticles(ParticleTypes.SPLASH, anchor.x, anchor.y + 0.8D, anchor.z,
                    6, 0.65D, 1.0D, 0.65D, 0.14D);
            sendCombatFx(sl, 1, anchor.x, anchor.y + 0.25D, anchor.z, 0.0F,
                    empowered ? FX_CRIMSON : FX_PURPLE, 4.2F, 0.0F, 12);
            return true;
        }
        return false;
    }

    private Vec3 findTentacleAnchor(ServerLevel sl, double centerX, double centerZ,
                                    double dirX, double dirZ, double targetRadius, int baseY) {
        for (double radius = targetRadius; radius >= 4.0D; radius -= 0.5D) {
            double x = centerX + dirX * radius;
            double z = centerZ + dirZ * radius;
            for (int dy = 2; dy >= -4; dy--) {
                BlockPos pos = BlockPos.containing(x, baseY + dy, z);
                BlockState state = sl.getBlockState(pos);
                if (!state.getCollisionShape(sl, pos).isEmpty()) {
                    return new Vec3(x, pos.getY() + 1.0D + 0.02D, z);
                }
            }
        }
        return new Vec3(centerX + dirX * targetRadius, baseY + 0.02D, centerZ + dirZ * targetRadius);
    }

    /** Recomputes the number of living tracked tentacles by UUID; missing/unloaded IDs never count. */
    private boolean refreshTentacleShield(ServerLevel sl) {
        int alive = 0;
        for (UUID id : this.tentacleIds) {
            Entity entity = sl.getEntity(id);
            if (entity instanceof RiftArenaTentacleEntity tentacle
                    && tentacle.isOwnedBy(this.getUUID())
                    && !tentacle.isRemoved()
                    && tentacle.isAlive()) {
                alive++;
            }
        }
        this.aliveTentacleCount = alive;
        return alive > 0;
    }

    private void playShieldCue(ServerLevel sl, DamageSource source) {
        double centerY = this.getY() + this.getBbHeight() * 0.55D;
        for (int i = 0; i < 12; i++) {
            double angle = (Math.PI * 2.0D * i) / 12.0D;
            sl.sendParticles(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
                    this.getX() + Math.cos(angle) * 2.7D,
                    centerY + Math.sin(angle * 2.0D) * 0.45D,
                    this.getZ() + Math.sin(angle) * 2.7D,
                    1, 0.02D, 0.02D, 0.02D, 0.01D);
        }
        Entity attacker = source.getDirectEntity();
        Vec3 hit = attacker != null
                ? attacker.position().add(0.0D, attacker.getBbHeight() * 0.5D, 0.0D)
                : new Vec3(this.getX(), centerY, this.getZ());
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, hit.x, hit.y, hit.z,
                8, 0.35D, 0.35D, 0.35D, 0.06D);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), centerY, this.getZ(),
                8, 1.8D, 1.4D, 1.8D, 0.08D);
        sendCombatFx(sl, 1, this.getX(), centerY, this.getZ(), this.getYRot(),
                this.isEnraged() ? FX_CRIMSON : FX_CYAN, 3.2F, 0.0F, 10);
        sl.playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK,
                SoundSource.HOSTILE, 1.25F, 0.72F);
        sl.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 1.0F, 1.35F);
    }

    private void setAttackState(int type, int duration) {
        this.entityData.set(ATTACK_TYPE, type);
        this.entityData.set(ATTACK_ANIM, duration);
    }

    @Override
    public void tick() {
        super.tick();
        this.setAirSupply(this.getMaxAirSupply());
        this.setNoGravity(true);

        if (this.anchorPos == null && !this.level().isClientSide) {
            this.anchorPos = this.blockPosition();
        }

        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        if (this.isDeadOrDying() || this.isRemoved()) {
            this.removeAllBossBarPlayers();
            return;
        }

        // Summon the six arena rim tentacles once, and recompute the shield by UUID every tick
        if (this.introTicks > 0) {
            int elapsed = INTRO_DURATION_TICKS - this.introTicks;
            this.introTicks--;
            double ax = this.anchorPos.getX() + 0.5D;
            double az = this.anchorPos.getZ() + 0.5D;
            double progress = elapsed / (double) INTRO_DURATION_TICKS;
            double riseY = Mth.lerp(progress, this.anchorPos.getY() + 1.4D, this.anchorPos.getY() + ANCHOR_HOVER_Y);
            this.setPos(ax, riseY, az);
            this.setDeltaMovement(Vec3.ZERO);
            double spiralAngle = elapsed * 0.42D;
            double spiralR = 1.6D + progress * 3.8D;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    ax + Math.cos(spiralAngle) * spiralR, riseY - 0.6D + progress * 2.2D,
                    az + Math.sin(spiralAngle) * spiralR, 2, 0.12D, 0.15D, 0.12D, 0.03D);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    ax - Math.cos(spiralAngle) * spiralR, riseY - 0.4D + progress * 2.0D,
                    az - Math.sin(spiralAngle) * spiralR, 2, 0.16D, 0.18D, 0.16D, 0.04D);
            if (elapsed > 0 && elapsed % 5 == 0 && (elapsed / 5) <= ARENA_TENTACLE_COUNT) {
                int slot = (elapsed / 5) - 1;
                this.spawnSingleRimTentacle(sl, slot, ax, az, this.anchorPos.getY(),
                        RiftKrakenArenaSavedData.ARENA_TENTACLE_RING_RADIUS, false);
                sl.playSound(null, this.anchorPos, SoundEvents.EVOKER_PREPARE_SUMMON,
                        SoundSource.HOSTILE, 1.0F, 0.55F + slot * 0.07F);
            }
            if (this.introTicks == 0) {
                sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_ROAR,
                        SoundSource.HOSTILE, 1.5F, 0.62F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_ROAR.get(),
                        SoundSource.HOSTILE, 1.15F, 0.72F);
                sendCombatFx(sl, 1, ax, riseY, az, this.getYRot(), FX_PURPLE, 11.0F, 0.0F, 18);
                sendCombatFx(sl, 2, ax, riseY, az, 0.0F, 0, 0.0F, 0.7F, 14);
            }
            this.refreshTentacleShield(sl);
            this.previousAliveTentacles = this.aliveTentacleCount;
            this.updateRimTentacleBossBar();
            return;
        }

        this.ensureArenaTentacles(sl);
        BlockPos arenaCenter = this.resolveArenaCenter(sl);
        if (arenaCenter != null && this.introTicks == 0 && !this.isDeadOrDying() && !this.isRemoved()) {
            double cx = arenaCenter.getX() + 0.5D;
            double cz = arenaCenter.getZ() + 0.5D;
            AABB checkBox = new AABB(cx - ARENA_RADIUS - 6.0D, arenaCenter.getY() - 15.0D, cz - ARENA_RADIUS - 6.0D,
                    cx + ARENA_RADIUS + 6.0D, arenaCenter.getY() + 25.0D, cz + ARENA_RADIUS + 6.0D);
            for (ServerPlayer player : sl.getEntitiesOfClass(ServerPlayer.class, checkBox)) {
                if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
                    continue;
                }
                double dist = Math.hypot(player.getX() - cx, player.getZ() - cz);
                if (dist > ARENA_RADIUS) {
                    Vec3 centerVec = new Vec3(cx, player.getY(), cz);
                    Vec3 away = player.position().subtract(centerVec);
                    Vec3 inward = away.lengthSqr() > 1.0E-4D ? away.normalize().scale(-0.45D) : new Vec3(-0.45D, 0.0D, 0.0D);
                    player.setDeltaMovement(player.getDeltaMovement().add(inward.x, 0.12D, inward.z));
                    player.hurtMarked = true;
                    if (this.tickCount % 20 == 0) {
                        player.displayClientMessage(Component.literal("§b✦ The Abyssal Void barrier seals the arena!"), true);
                        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0D, player.getZ(),
                                6, 0.4D, 0.6D, 0.4D, 0.08D);
                        sendCombatFx(sl, 1, player.getX(), player.getY() + 1.0D, player.getZ(),
                                0.0F, FX_CYAN, 3.5F, 0.0F, 10);
                    }
                }
            }
        }
        this.refreshTentacleShield(sl);
        if (this.previousAliveTentacles > 0 && this.aliveTentacleCount == 0 && !this.phaseThreeTriggered) {
            this.staggerTicks = Math.max(this.staggerTicks, 55);
            this.pendingLashTicks = 0;
            this.slamTicks = 0;
            this.maelstromTicks = 0;
            this.barrageShotsLeft = 0;
            this.waveTicksRemaining = 0;
            this.setAttackState(ATTACK_NONE, 0);
            sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.HOSTILE, 1.4F, 0.68F);
            sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_ROAR.get(),
                    SoundSource.HOSTILE, 1.15F, 0.9F);
            sendCombatFx(sl, 1, this.getX(), this.getY() + 1.5D, this.getZ(),
                    this.getYRot(), FX_CYAN, 10.5F, 0.0F, 16);
            sendCombatFx(sl, 2, this.getX(), this.getY() + 1.5D, this.getZ(),
                    0.0F, 0, 0.0F, 0.65F, 12);
        }
        this.previousAliveTentacles = this.aliveTentacleCount;
        this.updateRimTentacleBossBar();
        this.tickCoordinatedTentacles(sl);

        // 1. Strict anchoring to the Rift Altar center
        this.tickAnchor(sl);

        // 2. Boss bar, Phase 2 & Phase 3 transitions
        float hpPct = this.getHealth() / this.getMaxHealth();
        this.bossEvent.setProgress(Mth.clamp(hpPct, 0.0F, 1.0F));
        boolean enraged = hpPct < 0.5F;
        if (!this.phaseThreeTriggered && hpPct <= PHASE_THREE_THRESHOLD) {
            if (this.phaseTransitionDone == 0) {
                this.phaseTransitionDone = 1;
                this.entityData.set(ENRAGED, true);
            }
            this.enterPhaseThree(sl);
        } else if (!this.phaseThreeTriggered) {
            if (enraged && this.phaseTransitionDone == 0) {
                this.phaseTransitionDone = 1;
                this.entityData.set(ENRAGED, true);
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                this.bossEvent.setName(Component.translatable("bossbar.qitbcommand.rift_kraken.unleashed"));
                this.triggerPhaseTwoBurst(sl);
            } else if (enraged) {
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                this.bossEvent.setName(Component.translatable("bossbar.qitbcommand.rift_kraken.unleashed"));
            } else {
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
                this.bossEvent.setName(Component.translatable("entity.qitbcommand.rift_kraken"));
            }
        }

        if (this.phaseThreeTriggered) {
            this.tickFinalImplosion(sl);
        }

        // 3. Smoothly face nearest player so model eyes/mandibles track the fight
        Player nearest = sl.getNearestPlayer(this, 36.0D);
        if (nearest != null) {
            double dx = nearest.getX() - this.getX();
            double dz = nearest.getZ() - this.getZ();
            float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            float nextYaw = rotLerp(this.getYRot(), desiredYaw, 6.0F);
            this.setYRot(nextYaw);
            this.setYBodyRot(nextYaw);
            this.setYHeadRot(nextYaw);
        }

        // 4. Tick active Rift Orb projectiles even during stagger
        this.tickRiftOrbs(sl);

        // 5. Check Trench Pylon counter every 15 ticks
        if (this.tickCount % 15 == 0) {
            this.updateArenaPylonRing(sl);
            boolean countered = TrenchPylonSavedData.hasActivePylonWithin(sl, this.blockPosition(), ARENA_RADIUS + 4.0D);
            if (countered) {
                boolean interrupted = false;
                if (this.isShrouded()) {
                    this.entityData.set(SHROUDED, false);
                    this.shroudTimer = 0;
                    interrupted = true;
                }
                if (this.maelstromTicks > 0) {
                    this.maelstromTicks = 0;
                    interrupted = true;
                }
                if (interrupted) {
                    this.staggerTicks = 65;
                    this.pendingLashTicks = 0;
                    this.slamTicks = 0;
                    this.barrageShotsLeft = 0;
                    this.setAttackState(ATTACK_NONE, 0);
                    sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                            SoundSource.HOSTILE, 1.3F, 0.72F);
                    sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 2.0D, this.getZ(),
                            40, 2.0D, 1.6D, 2.0D, 0.1D);
                }
                this.entityData.set(EXPOSED, true);
            } else {
                this.entityData.set(EXPOSED, false);
            }
        }

        if (this.arenaPylonRingActive && this.tickCount % 80 == 0) {
            this.grantArenaRingBuffs(sl);
        }

        if (this.getAttackAnim() > 0) {
            int remaining = this.getAttackAnim() - 1;
            this.entityData.set(ATTACK_ANIM, remaining);
            if (remaining == 0) {
                this.entityData.set(ATTACK_TYPE, ATTACK_NONE);
            }
        }

        if (this.staggerTicks > 0) {
            this.staggerTicks--;
            if (this.tickCount % 5 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.8D, this.getZ(),
                        4, 1.4D, 1.0D, 1.4D, 0.05D);
            }
            return;
        }

        // 6. Ink Shroud phase cycle
        if (this.shroudCooldown > 0) {
            this.shroudCooldown--;
        }
        if (this.shroudTimer > 0) {
            this.shroudTimer--;
            if (this.tickCount % 4 == 0) {
                sl.sendParticles(DEEP_DUST, this.getX(), this.getY() + 1.6D, this.getZ(),
                        6, 2.4D, 1.6D, 2.4D, 0.02D);
                sl.sendParticles(PURPLE_DUST, this.getX(), this.getY() + 1.5D, this.getZ(),
                        4, 2.8D, 1.7D, 2.8D, 0.01D);
            }
            if (this.shroudTimer == 0) {
                this.entityData.set(SHROUDED, false);
                this.shroudCooldown = (enraged ? 220 : 300)
                        + (this.arenaPylonRingActive ? 60 : 0);
            }
        } else if (!this.isExposed() && this.shroudCooldown == 0 && hpPct < 0.85F
                && this.maelstromTicks == 0 && this.slamTicks == 0) {
            this.entityData.set(SHROUDED, true);
            this.shroudTimer = this.arenaPylonRingActive ? 95 : 140;
            sl.playSound(null, this.blockPosition(), SoundEvents.SQUID_SQUIRT,
                    SoundSource.HOSTILE, 1.4F, 0.52F);
            sendCombatFx(sl, 1, this.getX(), this.getY() + 1.5D, this.getZ(),
                    this.getYRot(), FX_PURPLE, 5.5F, 0.0F, 14);
            sendCombatFx(sl, 2, this.getX(), this.getY() + 1.5D, this.getZ(),
                    0.0F, 0, 0.0F, 0.35F, 10);
            AABB inkBox = this.getBoundingBox().inflate(18.0D);
            int darknessTicks = this.arenaPylonRingActive ? 55 : 95;
            for (Player p : sl.getEntitiesOfClass(Player.class, inkBox)) {
                if (!p.isCreative() && !p.isSpectator()) {
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, darknessTicks, 0));
                }
            }
        }

        if (this.summonCooldown > 0) {
            this.summonCooldown--;
        }

        // 7. Tick active channeled attacks
        if (this.tickChanneledAbilities(sl, enraged)) {
            return;
        }

        // 8. Select next attack
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
            return;
        }

        Player target = sl.getNearestPlayer(this, ARENA_RADIUS + 6.0D);
        if (target == null || target.isCreative() || target.isSpectator()) {
            this.attackCooldown = 25;
            return;
        }

        this.chooseAndStartAttack(sl, target, enraged);
    }

    private boolean updateArenaPylonRing(ServerLevel sl) {
        BlockPos center = this.resolveArenaCenter(sl);
        this.arenaPylonRingActive = center != null
                && TrenchPylonEvents.isArenaRingComplete(sl, center);
        return this.arenaPylonRingActive;
    }

    private BlockPos resolveArenaCenter(ServerLevel sl) {
        if (this.anchorPos == null) {
            return null;
        }
        BlockPos best = null;
        double bestDistSq = 64.0D;
        for (BlockPos arenaCenter : RiftKrakenArenaSavedData.get(sl).getAll()) {
            double dx = arenaCenter.getX() - this.anchorPos.getX();
            double dz = arenaCenter.getZ() - this.anchorPos.getZ();
            double distSq = dx * dx + dz * dz;
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                best = arenaCenter;
            }
        }
        if (best != null) {
            return best;
        }
        return new BlockPos(this.anchorPos.getX(), this.anchorPos.getY() - 1, this.anchorPos.getZ());
    }

    private void grantArenaRingBuffs(ServerLevel sl) {
        BlockPos center = this.resolveArenaCenter(sl);
        if (center == null) {
            return;
        }
        double cx = center.getX() + 0.5D;
        double cz = center.getZ() + 0.5D;
        double radius = ARENA_RADIUS + 2.0D;
        AABB ringBox = new AABB(
                cx - radius, center.getY() - 12.0D, cz - radius,
                cx + radius, center.getY() + 20.0D, cz + radius);
        for (Player player : sl.getEntitiesOfClass(Player.class, ringBox)) {
            if (player.isCreative() || player.isSpectator()) {
                continue;
            }
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 140, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 200, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 90, 0, true, false, true));
        }
    }

    private void tickAnchor(ServerLevel sl) {
        if (this.anchorPos == null) return;

        double bob = Math.sin(this.tickCount * 0.08D) * 0.35D;
        double liftOffset = this.slamTicks > 18 ? 3.0D : (this.slamTicks > 0 ? -0.9D : 0.0D);
        Vec3 targetAnchor = Vec3.atCenterOf(this.anchorPos).add(0.0D, ANCHOR_HOVER_Y + bob + liftOffset, 0.0D);
        Vec3 toAnchor = targetAnchor.subtract(this.position());

        double horizDistSq = toAnchor.x * toAnchor.x + toAnchor.z * toAnchor.z;
        if (horizDistSq > MAX_HORIZONTAL_DRIFT * MAX_HORIZONTAL_DRIFT || Math.abs(toAnchor.y) > MAX_VERTICAL_DRIFT) {
            // Hard leash back above the Rift Altar
            this.setPos(targetAnchor.x, Math.max(this.anchorPos.getY() + 2.0D, targetAnchor.y), targetAnchor.z);
            this.setDeltaMovement(Vec3.ZERO);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 1.4D, this.getZ(),
                    6, 1.0D, 1.0D, 1.0D, 0.08D);
        } else {
            Vec3 desiredVel = toAnchor.scale(0.14D);
            this.setDeltaMovement(this.getDeltaMovement().scale(0.55D).add(desiredVel));
        }

        // Prevent dipping into the altar block itself
        if (this.getY() < this.anchorPos.getY() + 2.0D) {
            this.setPos(this.getX(), this.anchorPos.getY() + 2.0D, this.getZ());
        }

        // Ambient visual tether between the Rift Altar and the Kraken
        if (this.tickCount % 6 == 0) {
            double ax = this.anchorPos.getX() + 0.5D;
            double ay = this.anchorPos.getY() + 1.05D;
            double az = this.anchorPos.getZ() + 0.5D;
            for (int i = 0; i < 4; i++) {
                double t = (i + this.random.nextDouble()) / 4.0D;
                sl.sendParticles(this.isEnraged() ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.REVERSE_PORTAL,
                        Mth.lerp(t, ax, this.getX()),
                        Mth.lerp(t, ay, this.getY() + 0.8D),
                        Mth.lerp(t, az, this.getZ()),
                        1, 0.08D, 0.08D, 0.08D, 0.02D);
            }
        }
    }

    private void triggerPhaseTwoBurst(ServerLevel sl) {
        sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.6F, 0.65F);
        sl.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.0F, 0.55F);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 1.8D, this.getZ(),
                1, 0.5D, 0.5D, 0.5D, 0.0D);
        sl.sendParticles(PURPLE_DUST, this.getX(), this.getY() + 1.8D, this.getZ(),
                20, 2.8D, 2.0D, 2.8D, 0.04D);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 1.8D, this.getZ(),
                12, 2.4D, 1.8D, 2.4D, 0.10D);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.8D, this.getZ(),
                16, 2.5D, 2.0D, 2.5D, 0.12D);
        sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_ENRAGE.get(),
                SoundSource.HOSTILE, 1.2F, 0.7F);
        sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_TENTACLE_SLAM.get(),
                SoundSource.HOSTILE, 1.0F, 0.55F);
        spawnVoidRing(sl, this.getX(), this.getY() + 0.8D, this.getZ(), 5.0D, this.tickCount * 0.4D, true);
        spawnSlashArc(sl, this.getX(), this.getY() + 1.6D, this.getZ(), 5.4D,
                this.tickCount * 0.35D, Math.PI * 1.6D);
        spawnVoidBurst(sl, this.getX(), this.getY() + 1.8D, this.getZ(), 3.2D, 1.8F);
        sendCombatFx(sl, 1, this.getX(), this.getY() + 1.4D, this.getZ(),
                this.getYRot(), FX_CRIMSON, 12.0F, 0.0F, 18);
        sendCombatFx(sl, 0, this.getX(), this.getY() + 1.6D, this.getZ(),
                this.getYRot(), FX_CRIMSON, 7.5F, 0.0F, 12);
        sendCombatFx(sl, 2, this.getX(), this.getY() + 1.6D, this.getZ(),
                0.0F, 0, 0.0F, 0.85F, 16);
        if (this.anchorPos != null) {
            this.discardTrackedTentacles(sl);
            this.tentacleIds.clear();
            double ax = this.anchorPos.getX() + 0.5D;
            double az = this.anchorPos.getZ() + 0.5D;
            for (int slot = 0; slot < ARENA_TENTACLE_COUNT; slot += 2) {
                this.spawnSingleRimTentacle(sl, slot, ax, az, this.anchorPos.getY(),
                        RiftKrakenArenaSavedData.ARENA_TENTACLE_RING_RADIUS, true);
            }
            this.refreshTentacleShield(sl);
            this.previousAliveTentacles = this.aliveTentacleCount;
            this.updateRimTentacleBossBar();
        }
        this.attackCooldown = 35;
        AABB box = this.getBoundingBox().inflate(13.0D);
        for (Player p : sl.getEntitiesOfClass(Player.class, box)) {
            if (p.isCreative() || p.isSpectator()) continue;
            Vec3 kb = p.position().subtract(this.position()).normalize().scale(1.15D);
            p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.35D, kb.z));
            p.hurtMarked = true;
            p.displayClientMessage(Component.literal("§c✦ The Rift Kraken tears open the void!"), true);
        }
    }

    private void enterPhaseThree(ServerLevel sl) {
        this.phaseThreeTriggered = true;
        this.finalImplosionFired = false;
        this.finalImplosionTicks = FINAL_IMPLOSION_DURATION_TICKS;
        this.waveTicksRemaining = 0;

        // Dismiss remaining active arena rim tentacles so the climax is a pure burn phase
        this.dismissRemainingTentacles(sl);
        this.tentacleIds.clear();
        this.aliveTentacleCount = 0;
        this.previousAliveTentacles = 0;
        this.updateRimTentacleBossBar();

        int secondsLeft = (int) Math.ceil(this.finalImplosionTicks / 20.0D);
        this.bossEvent.setColor(BossEvent.BossBarColor.PINK);
        this.bossEvent.setName(Component.translatable("bossbar.qitbcommand.rift_kraken.final_implosion", secondsLeft));

        double cx = this.anchorPos != null ? this.anchorPos.getX() + 0.5D : this.getX();
        double cy = this.anchorPos != null ? this.anchorPos.getY() + 1.8D : this.getY() + 1.6D;
        double cz = this.anchorPos != null ? this.anchorPos.getZ() + 0.5D : this.getZ();

        sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.8F, 0.5F);
        sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_ENRAGE.get(), SoundSource.HOSTILE, 1.5F, 0.55F);
        sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.4F, 0.55F);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 1, 0.6D, 0.6D, 0.6D, 0.0D);
        spawnVoidRing(sl, cx, cy - 0.6D, cz, 7.0D, this.tickCount * 0.45D, true);
        spawnVoidBurst(sl, cx, cy, cz, 3.6D, 2.2F);
        sendCombatFx(sl, 0, cx, cy + 0.2D, cz, this.getYRot(), FX_CRIMSON, 7.5F, 12.0F, 12);
        sendCombatFx(sl, 1, cx, cy, cz, this.getYRot(), FX_CRIMSON, 13.5F, 0.0F, 22);
        sendCombatFx(sl, 2, cx, cy, cz, 0.0F, 0, 0.0F, 0.9F, 18);

        this.attackCooldown = Math.min(this.attackCooldown, 20);

        AABB arenaBox = new AABB(cx - FINAL_IMPLOSION_RADIUS, cy - 12.0D, cz - FINAL_IMPLOSION_RADIUS,
                cx + FINAL_IMPLOSION_RADIUS, cy + 16.0D, cz + FINAL_IMPLOSION_RADIUS);
        for (Player p : sl.getEntitiesOfClass(Player.class, arenaBox)) {
            if (p.isCreative() || p.isSpectator()) continue;
            Vec3 away = p.position().subtract(cx, p.getY(), cz);
            Vec3 kb = away.lengthSqr() > 1.0E-4D ? away.normalize().scale(1.25D) : new Vec3(0.0D, 0.0D, 1.25D);
            p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.35D, kb.z));
            p.hurtMarked = true;
            p.displayClientMessage(Component.translatable("message.qitbcommand.rift_kraken.phase_three"), true);
        }
    }

    private void dismissRemainingTentacles(ServerLevel sl) {
        for (UUID id : new ArrayList<>(this.tentacleIds)) {
            Entity entity = sl.getEntity(id);
            if (entity instanceof RiftArenaTentacleEntity tentacle && !tentacle.isRemoved()) {
                spawnVoidBurst(sl, tentacle.getX(), tentacle.getY() + 1.2D, tentacle.getZ(), 1.4D, 1.0F);
                tentacle.discard();
            }
        }
        BlockPos center = this.anchorPos != null ? this.anchorPos : this.blockPosition();
        AABB search = new AABB(center).inflate(ARENA_RADIUS + 8.0D, 18.0D, ARENA_RADIUS + 8.0D);
        for (RiftArenaTentacleEntity tentacle : sl.getEntitiesOfClass(RiftArenaTentacleEntity.class, search,
                t -> this.getUUID().equals(t.getOwnerKrakenId()))) {
            spawnVoidBurst(sl, tentacle.getX(), tentacle.getY() + 1.2D, tentacle.getZ(), 1.4D, 1.0F);
            tentacle.discard();
        }
    }

    private void tickFinalImplosion(ServerLevel sl) {
        if (this.finalImplosionFired || this.finalImplosionTicks <= 0) {
            this.bossEvent.setColor(BossEvent.BossBarColor.RED);
            this.bossEvent.setName(Component.translatable("bossbar.qitbcommand.rift_kraken.phase_three"));
            return;
        }

        this.finalImplosionTicks--;
        int secondsLeft = (int) Math.ceil(this.finalImplosionTicks / 20.0D);
        this.bossEvent.setName(Component.translatable("bossbar.qitbcommand.rift_kraken.final_implosion", secondsLeft));
        if (this.finalImplosionTicks <= 100) {
            this.bossEvent.setColor((this.finalImplosionTicks / 4) % 2 == 0
                    ? BossEvent.BossBarColor.WHITE
                    : BossEvent.BossBarColor.RED);
        } else {
            this.bossEvent.setColor(BossEvent.BossBarColor.PINK);
        }

        float urgency = 1.0F - (this.finalImplosionTicks / (float) FINAL_IMPLOSION_DURATION_TICKS);
        double cx = this.anchorPos != null ? this.anchorPos.getX() + 0.5D : this.getX();
        double cy = this.anchorPos != null ? this.anchorPos.getY() + 2.2D : this.getY() + 1.6D;
        double cz = this.anchorPos != null ? this.anchorPos.getZ() + 0.5D : this.getZ();

        // Escalating contracting ring and inward vortex telegraph
        int particleInterval = Math.max(2, (int) Mth.lerp(urgency, 10.0F, 2.0F));
        if (this.finalImplosionTicks % particleInterval == 0) {
            double ringR = Mth.lerp(urgency, ARENA_RADIUS * 0.85D, 2.4D);
            double spin = this.tickCount * (0.2D + urgency * 0.35D);
            spawnParticleRing(sl, urgency > 0.7F ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.REVERSE_PORTAL,
                    cx, cy - 0.3D, cz, ringR, 18);
            spawnParticleArc(sl, PURPLE_DUST, cx, cy, cz, ringR * 0.92D, 8, spin, Math.PI * 1.25D);
            spawnParticleArc(sl, AIR_DUST, cx, cy + 0.4D, cz, Math.max(1.5D, ringR * 0.55D), 6, -spin, Math.PI);
            if (this.finalImplosionTicks <= 100) {
                sl.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 5, 1.8D, 1.6D, 1.8D, 0.10D);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 5, 2.0D, 1.8D, 2.0D, 0.12D);
            }
            if (this.finalImplosionTicks % 10 == 0) {
                sendCombatFx(sl, 1, cx, cy - 0.2D, cz, this.getYRot(),
                        urgency > 0.65F ? FX_CRIMSON : FX_PURPLE, (float) Math.max(4.0D, ringR), 0.0F, 10);
            }
        }

        // Escalating pulse audio cues
        int soundInterval = this.finalImplosionTicks <= 40 ? 5
                : (this.finalImplosionTicks <= 100 ? 10
                : (this.finalImplosionTicks <= 200 ? 20 : 40));
        if (this.finalImplosionTicks > 0 && this.finalImplosionTicks % soundInterval == 0) {
            float pitch = 0.55F + urgency * 1.15F;
            sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.HOSTILE, 1.4F + urgency * 0.4F, pitch);
            sl.playSound(null, this.blockPosition(), SoundEvents.CONDUIT_AMBIENT_SHORT,
                    SoundSource.HOSTILE, 1.1F + urgency * 0.4F, pitch);
            if (this.finalImplosionTicks <= 60) {
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_MAELSTROM.get(),
                        SoundSource.HOSTILE, 1.0F, 0.7F + urgency * 0.5F);
            }
        }

        if (this.finalImplosionTicks == 0) {
            this.triggerFinalVoidImplosion(sl, cx, cy, cz);
        }
    }

    private void triggerFinalVoidImplosion(ServerLevel sl, double cx, double cy, double cz) {
        this.finalImplosionFired = true;
        this.finalImplosionTicks = 0;
        this.bossEvent.setColor(BossEvent.BossBarColor.RED);
        this.bossEvent.setName(Component.translatable("bossbar.qitbcommand.rift_kraken.phase_three"));

        // Heavy arena-wide void implosion VFX & audio (no block destruction)
        sl.playSound(null, cx, cy, cz, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.0F, 0.48F);
        sl.playSound(null, cx, cy, cz, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.8F, 0.5F);
        sl.playSound(null, cx, cy, cz, ModSounds.KRAKEN_MAELSTROM.get(), SoundSource.HOSTILE, 1.8F, 0.55F);
        sl.playSound(null, cx, cy, cz, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.6F, 0.6F);

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 2, 2.2D, 1.6D, 2.2D, 0.0D);
        sl.sendParticles(PURPLE_DUST, cx, cy, cz, 28, 6.0D, 3.2D, 6.0D, 0.05D);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, cx, cy, cz, 24, 7.0D, 3.5D, 7.0D, 0.20D);
        spawnParticleRing(sl, PURPLE_DUST, cx, cy, cz, 12.0D, 24);
        spawnParticleRing(sl, DEEP_DUST, cx, cy - 0.4D, cz, 18.0D, 16);
        spawnVoidRing(sl, cx, cy - 0.5D, cz, 10.0D, this.tickCount * 0.4D, true);
        spawnVoidRing(sl, cx, cy - 0.3D, cz, 18.0D, -this.tickCount * 0.3D, true);
        spawnVoidBurst(sl, cx, cy, cz, 6.5D, 3.2F);
        sendCombatFx(sl, 0, cx, cy + 0.4D, cz, this.getYRot(), FX_CRIMSON, 14.0F, 14.0F, 14);
        sendCombatFx(sl, 1, cx, cy, cz, this.getYRot(), FX_CRIMSON, (float) ARENA_RADIUS, 0.0F, 26);
        sendCombatFx(sl, 1, cx, cy - 0.2D, cz, this.getYRot(), FX_CYAN, 10.0F, 0.0F, 20);
        sendCombatFx(sl, 2, cx, cy, cz, 0.0F, 0, 0.0F, 1.0F, 24);

        AABB blastBox = new AABB(
                cx - FINAL_IMPLOSION_RADIUS, cy - 12.0D, cz - FINAL_IMPLOSION_RADIUS,
                cx + FINAL_IMPLOSION_RADIUS, cy + 16.0D, cz + FINAL_IMPLOSION_RADIUS
        );
        for (Player p : sl.getEntitiesOfClass(Player.class, blastBox)) {
            if (p.isCreative() || p.isSpectator()) continue;
            double dist = p.position().distanceTo(new Vec3(cx, cy, cz));
            if (dist > FINAL_IMPLOSION_RADIUS) continue;
            float falloff = Mth.clamp((float) ((dist - 14.0D) / (FINAL_IMPLOSION_RADIUS - 14.0D)), 0.0F, 1.0F);
            float damage = Mth.lerp(falloff, FINAL_IMPLOSION_MAX_DAMAGE, FINAL_IMPLOSION_MIN_DAMAGE);
            p.hurt(this.damageSources().indirectMagic(this, this), damage);
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,
                    this.arenaPylonRingActive ? 60 : 100, 0));
            p.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
            Vec3 away = p.position().subtract(cx, cy, cz);
            Vec3 kb = away.lengthSqr() > 1.0E-4D ? away.normalize().scale(1.65D) : new Vec3(0.0D, 0.0D, 1.65D);
            p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.55D, kb.z));
            p.hurtMarked = true;
            p.displayClientMessage(Component.translatable("message.qitbcommand.rift_kraken.implosion_detonated"), true);
        }

        // The implosion destroys the Kraken without death loot; discard() bypasses die()/dropCustomDeathLoot().
        this.discard();
    }

    private void cancelFinalImplosion() {
        this.finalImplosionTicks = 0;
        if (this.level() instanceof ServerLevel sl) {
            double cx = this.anchorPos != null ? this.anchorPos.getX() + 0.5D : this.getX();
            double cy = this.anchorPos != null ? this.anchorPos.getY() + 1.8D : this.getY() + 1.6D;
            double cz = this.anchorPos != null ? this.anchorPos.getZ() + 0.5D : this.getZ();
            sl.playSound(null, cx, cy, cz, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.2F, 1.15F);
            sl.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 14, 2.5D, 2.0D, 2.5D, 0.08D);
            sendCombatFx(sl, 1, cx, cy, cz, this.getYRot(), FX_CYAN, 5.0F, 0.0F, 12);
            Component msg = Component.translatable("message.qitbcommand.rift_kraken.implosion_cancelled");
            for (ServerPlayer player : this.bossEvent.getPlayers()) {
                player.displayClientMessage(msg, true);
            }
        }
    }

    private boolean tickChanneledAbilities(ServerLevel sl, boolean enraged) {
        // Telegraphed Tentacle Lash wind-up -> impact
        if (this.pendingLashTicks > 0) {
            this.pendingLashTicks--;
            double radius = 9.8D;
            if (this.pendingLashTicks % 3 == 0) {
                double windR = radius * (1.0D - this.pendingLashTicks / 16.0D);
                double spin = this.tickCount * 0.22D;
                spawnParticleRing(sl, ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.6D, this.getZ(), windR, 10);
                spawnParticleArc(sl, PURPLE_DUST, this.getX(), this.getY() + 0.75D, this.getZ(), windR * 0.9D,
                        8, spin, Math.PI * 1.2D);
                spawnParticleArc(sl, DEEP_DUST, this.getX(), this.getY() + 0.5D, this.getZ(), windR * 1.05D,
                        6, spin + Math.PI, Math.PI * 0.9D);
            }
            if (this.pendingLashTicks == 0) {
                sl.playSound(null, this.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE,
                        SoundSource.HOSTILE, 0.95F, enraged ? 0.8F : 0.6F);
                sl.playSound(null, this.blockPosition(), ModSounds.SABRE_UNDERWATER_HIT.get(),
                        SoundSource.HOSTILE, 1.1F, 0.72F);
                sl.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.0D, this.getZ(),
                        20, 4.5D, 0.9D, 4.5D, 0.18D);
                spawnVoidRing(sl, this.getX(), this.getY() + 0.5D, this.getZ(), radius, this.tickCount * 0.3D, enraged);
                spawnSlashArc(sl, this.getX(), this.getY() + 0.85D, this.getZ(), radius * 0.92D,
                        this.tickCount * 0.4D, Math.PI * 1.35D);
                spawnVoidBurst(sl, this.getX(), this.getY() + 1.0D, this.getZ(), radius * 0.5D, 1.2F);
                sendCombatFx(sl, 0, this.getX(), this.getY() + 1.0D, this.getZ(),
                        this.getYRot(), enraged ? FX_CRIMSON : FX_PURPLE, (float) radius, 0.0F, 10);
                sendCombatFx(sl, 1, this.getX(), this.getY() + 0.6D, this.getZ(),
                        this.getYRot(), enraged ? FX_CRIMSON : FX_PURPLE, (float) radius, 0.0F, 14);
                sendCombatFx(sl, 2, this.getX(), this.getY() + 1.0D, this.getZ(),
                        0.0F, 0, 0.0F, enraged ? 0.55F : 0.4F, 10);
                for (Player p : sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(radius))) {
                    if (p.isCreative() || p.isSpectator()) continue;
                    p.hurt(this.damageSources().mobAttack(this), this.isExposed() ? 7.0F : (enraged ? 13.0F : 11.0F));
                    Vec3 kb = p.position().subtract(this.position()).normalize().scale(1.05D);
                    p.setDeltaMovement(p.getDeltaMovement().add(kb.x, 0.38D, kb.z));
                    p.hurtMarked = true;
                }
                this.attackCooldown = this.isExposed() ? 70 : (enraged ? 40 : 52);
            }
            return true;
        }

        // Rift Bolt Barrage
        if (this.barrageShotsLeft > 0) {
            if (this.barrageDelay > 0) {
                this.barrageDelay--;
            } else {
                Player target = sl.getNearestPlayer(this, ARENA_RADIUS + 8.0D);
                if (target != null && !target.isCreative() && !target.isSpectator()) {
                    this.fireRiftOrb(sl, target, enraged);
                }
                this.barrageShotsLeft--;
                this.barrageDelay = enraged ? 9 : 12;
                if (this.barrageShotsLeft == 0) {
                    this.attackCooldown = enraged ? 48 : 65;
                }
            }
            return true;
        }

        // Void Maelstrom (swirling pull vortex + implosion climax)
        if (this.maelstromTicks > 0) {
            this.maelstromTicks--;
            double cx = this.anchorPos != null ? this.anchorPos.getX() + 0.5D : this.getX();
            double cy = this.anchorPos != null ? this.anchorPos.getY() + 2.0D : this.getY();
            double cz = this.anchorPos != null ? this.anchorPos.getZ() + 0.5D : this.getZ();

            // Rotating spiral rings with layered void dust
            double baseAngle = this.tickCount * 0.28D;
            double ringR = 2.0D + (this.maelstromTicks / 70.0D) * 9.5D;
            for (int arm = 0; arm < 3; arm++) {
                double ang = baseAngle + arm * (Math.PI * 2.0D / 3.0D);
                if (this.tickCount % 2 == 0) {
                    sl.sendParticles(ParticleTypes.REVERSE_PORTAL,
                            cx + Math.cos(ang) * ringR, cy + Math.sin(this.tickCount * 0.2D + arm) * 0.8D, cz + Math.sin(ang) * ringR,
                            1, 0.20D, 0.20D, 0.20D, 0.04D);
                }
                sl.sendParticles(PURPLE_DUST,
                        cx + Math.cos(ang + 0.25D) * ringR * 0.96D, cy + 0.25D, cz + Math.sin(ang + 0.25D) * ringR * 0.96D,
                        1, 0.16D, 0.20D, 0.16D, 0.0D);
                sl.sendParticles(DEEP_DUST,
                        cx + Math.cos(ang - 0.22D) * ringR * 0.9D, cy - 0.15D, cz + Math.sin(ang - 0.22D) * ringR * 0.9D,
                        1, 0.14D, 0.16D, 0.14D, 0.0D);
                sl.sendParticles(AIR_DUST,
                        cx + Math.cos(ang + 0.5D) * ringR * 0.62D, cy + 0.55D, cz + Math.sin(ang + 0.5D) * ringR * 0.62D,
                        1, 0.05D, 0.05D, 0.05D, 0.0D);
                if (this.tickCount % 3 == 0) {
                    sl.sendParticles(ParticleTypes.BUBBLE_POP,
                            cx + Math.cos(ang + 0.4D) * (ringR * 0.65D), cy + 0.5D, cz + Math.sin(ang + 0.4D) * (ringR * 0.65D),
                            1, 0.2D, 0.2D, 0.2D, 0.03D);
                }
            }
            if (this.maelstromTicks % 4 == 0) {
                spawnSlashArc(sl, cx, cy + 0.15D, cz, ringR * 0.98D, baseAngle * 1.6D, Math.PI * 0.8D);
            }

            if (this.maelstromTicks % 14 == 0) {
                float pitch = 0.6F + (1.0F - this.maelstromTicks / 70.0F) * 0.9F;
                sl.playSound(null, this.blockPosition(), SoundEvents.CONDUIT_AMBIENT_SHORT,
                        SoundSource.HOSTILE, 1.3F, pitch);
            }

            // Spiraling inward suction on nearby players
            AABB vortexBox = new AABB(cx - 17.0D, cy - 6.0D, cz - 17.0D, cx + 17.0D, cy + 10.0D, cz + 17.0D);
            for (Player p : sl.getEntitiesOfClass(Player.class, vortexBox)) {
                if (p.isCreative() || p.isSpectator()) continue;
                Vec3 toCenter = new Vec3(cx - p.getX(), (cy + 0.5D) - p.getY(), cz - p.getZ());
                double dist = toCenter.length();
                if (dist > 1.2D && dist < 17.0D) {
                    Vec3 radial = toCenter.normalize();
                    Vec3 tangent = new Vec3(-radial.z, 0.0D, radial.x);
                    double strength = enraged ? 0.095D : 0.072D;
                    p.setDeltaMovement(p.getDeltaMovement().add(radial.scale(strength)).add(tangent.scale(0.055D)));
                    p.hurtMarked = true;
                }
            }

            // Climax implosion!
            if (this.maelstromTicks == 0) {
                sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM,
                        SoundSource.HOSTILE, 1.2F, 0.68F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_MAELSTROM.get(),
                        SoundSource.HOSTILE, 1.05F, 0.82F);
                sl.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                        SoundSource.HOSTILE, 0.9F, 0.7F);
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy + 0.5D, cz, 1, 0.6D, 0.6D, 0.6D, 0.0D);
                sl.sendParticles(PURPLE_DUST, cx, cy + 0.5D, cz, 18, 3.2D, 1.8D, 3.2D, 0.03D);
                spawnVoidRing(sl, cx, cy + 0.2D, cz, 7.5D, this.tickCount * 0.3D, enraged);
                spawnVoidBurst(sl, cx, cy + 0.5D, cz, 4.0D, 2.4F);
                sendCombatFx(sl, 0, cx, cy + 0.4D, cz, this.getYRot(),
                        enraged ? FX_CRIMSON : FX_PURPLE, 6.8F, 10.0F, 12);
                sendCombatFx(sl, 1, cx, cy + 0.3D, cz, this.getYRot(),
                        enraged ? FX_CRIMSON : FX_PURPLE, 9.5F, 0.0F, 16);
                sendCombatFx(sl, 2, cx, cy + 0.3D, cz, 0.0F, 0, 0.0F, 0.75F, 12);
                spawnParticleRing(sl, ParticleTypes.SWEEP_ATTACK, cx, cy + 0.4D, cz, 2.2D, 4);
                for (Player p : sl.getEntitiesOfClass(Player.class, new AABB(cx - 8.5D, cy - 4.0D, cz - 8.5D, cx + 8.5D, cy + 6.0D, cz + 8.5D))) {
                    if (p.isCreative() || p.isSpectator()) continue;
                    p.hurt(this.damageSources().magic(), enraged ? 16.0F : 13.0F);
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                    Vec3 out = p.position().subtract(cx, cy, cz).normalize().scale(1.3D);
                    p.setDeltaMovement(p.getDeltaMovement().add(out.x, 0.45D, out.z));
                    p.hurtMarked = true;
                }
                this.attackCooldown = enraged ? 55 : 75;
            }
            return true;
        }

        // Abyssal Slam (leap up -> double expanding shockwave ring!)
        if (this.slamTicks > 0) {
            this.slamTicks--;
            double cx = this.anchorPos != null ? this.anchorPos.getX() + 0.5D : this.getX();
            double cy = this.anchorPos != null ? this.anchorPos.getY() + 1.35D : this.getY();
            double cz = this.anchorPos != null ? this.anchorPos.getZ() + 0.5D : this.getZ();

            if (this.slamTicks > 18) {
                // Telegraph: contracting ring & upward surge
                if (this.slamTicks % 3 == 0) {
                    double r = 3.0D + (this.slamTicks - 18) * 0.45D;
                    spawnParticleRing(sl, enraged ? ParticleTypes.CRIMSON_SPORE : PURPLE_DUST, cx, cy, cz, r, 14);
                    spawnParticleArc(sl, PURPLE_DUST, cx, cy + 0.1D, cz, r * 0.95D, 8,
                            this.tickCount * 0.25D, Math.PI * 1.2D);
                    spawnParticleArc(sl, DEEP_DUST, cx, cy - 0.05D, cz, r * 1.02D, 6,
                            -this.tickCount * 0.22D, Math.PI);
                }
            } else if (this.slamTicks == 18) {
                // Impact!
                this.slamRingRadius = 2.0D;
                sl.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                        SoundSource.HOSTILE, 1.35F, 0.62F);
                sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT,
                        SoundSource.HOSTILE, 1.1F, 0.6F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_TENTACLE_SLAM.get(),
                        SoundSource.HOSTILE, 1.1F, 0.7F);
                sl.sendParticles(ParticleTypes.SPLASH, cx, cy + 0.5D, cz, 24, 3.0D, 0.8D, 3.0D, 0.18D);
                spawnVoidRing(sl, cx, cy + 0.15D, cz, 3.4D, this.tickCount * 0.3D, enraged);
                spawnSlashArc(sl, cx, cy + 0.4D, cz, 3.9D, this.tickCount * 0.35D, Math.PI * 1.5D);
                spawnVoidBurst(sl, cx, cy + 0.45D, cz, 2.6D, 1.4F);
                sendCombatFx(sl, 1, cx, cy + 0.25D, cz, this.getYRot(),
                        enraged ? FX_CRIMSON : FX_PURPLE, 11.0F, 0.0F, 18);
                sendCombatFx(sl, 2, cx, cy + 0.25D, cz, 0.0F, 0, 0.0F, 0.65F, 12);
            } else {
                // Expanding shockwave ring damaging players on the deck
                double prevR = this.slamRingRadius;
                this.slamRingRadius += enraged ? 0.85D : 0.68D;
                double ringSpin = this.tickCount * 0.32D;
                spawnParticleRing(sl, this.isEnraged() ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.END_ROD,
                        cx, cy + 0.15D, cz, this.slamRingRadius, 20);
                spawnParticleRing(sl, DEEP_DUST, cx, cy + 0.35D, cz, this.slamRingRadius * 0.72D, 10);
                spawnParticleArc(sl, PURPLE_DUST, cx, cy + 0.22D, cz, this.slamRingRadius, 12,
                        ringSpin, Math.PI * 1.25D);
                spawnParticleArc(sl, DEEP_DUST, cx, cy + 0.05D, cz, this.slamRingRadius * 0.88D, 8,
                        ringSpin + Math.PI, Math.PI);
                spawnParticleArc(sl, AIR_DUST, cx, cy + 0.42D, cz, this.slamRingRadius * 1.02D, 6,
                        ringSpin + Math.PI * 0.5D, Math.PI * 0.6D);

                AABB waveBox = new AABB(cx - this.slamRingRadius - 1.5D, cy - 2.0D, cz - this.slamRingRadius - 1.5D,
                        cx + this.slamRingRadius + 1.5D, cy + 3.5D, cz + this.slamRingRadius + 1.5D);
                for (Player p : sl.getEntitiesOfClass(Player.class, waveBox)) {
                    if (p.isCreative() || p.isSpectator()) continue;
                    double hd = Math.hypot(p.getX() - cx, p.getZ() - cz);
                    if (hd >= prevR - 0.8D && hd <= this.slamRingRadius + 0.8D && p.getY() <= cy + 2.8D) {
                        p.hurt(this.damageSources().mobAttack(this), enraged ? 12.0F : 9.0F);
                        p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 0));
                        p.setDeltaMovement(p.getDeltaMovement().add(0.0D, 0.55D, 0.0D));
                        p.hurtMarked = true;
                    }
                }

                if (this.slamTicks == 0) {
                    this.attackCooldown = enraged ? 45 : 65;
                }
            }
            return true;
        }

        return false;
    }

    private void chooseAndStartAttack(ServerLevel sl, Player target, boolean enraged) {
        double dist = target.distanceTo(this);
        int chosen = ATTACK_NONE;

        // Phase 2 Rift Swarm Call when cap allows
        if (enraged && this.summonCooldown == 0 && this.countNearbyPiranhas(sl) < 2) {
            chosen = ATTACK_SUMMON;
        } else {
            // Weighted selection based on range without repeating the last attack
            int roll = this.random.nextInt(100);
            if (dist <= 9.5D) {
                if (roll < 36) chosen = ATTACK_LASH;
                else if (roll < 64) chosen = ATTACK_SLAM;
                else if (roll < 84) chosen = ATTACK_MAELSTROM;
                else chosen = ATTACK_BARRAGE;
            } else {
                if (roll < 35) chosen = ATTACK_BARRAGE;
                else if (roll < 65) chosen = ATTACK_PULL;
                else if (roll < 85) chosen = ATTACK_MAELSTROM;
                else chosen = ATTACK_SLAM;
            }
            if (chosen == this.lastAttackType) {
                chosen = (dist <= 9.5D) ? (chosen == ATTACK_SLAM ? ATTACK_LASH : ATTACK_SLAM)
                        : (chosen == ATTACK_BARRAGE ? ATTACK_PULL : ATTACK_BARRAGE);
            }
        }

        this.lastAttackType = chosen;

        switch (chosen) {
            case ATTACK_LASH -> {
                this.pendingLashTicks = 14;
                this.setAttackState(ATTACK_LASH, 28);
                sl.playSound(null, this.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE,
                        SoundSource.HOSTILE, 1.1F, 0.6F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_TENTACLE_SLAM.get(),
                        SoundSource.HOSTILE, 0.85F, 0.6F);
                sendCombatFx(sl, 0, this.getX(), this.getY() + 1.2D, this.getZ(),
                        this.getYRot(), enraged ? FX_CRIMSON : FX_PURPLE, 7.5F, 0.0F, 14);
            }
            case ATTACK_PULL -> {
                this.setAttackState(ATTACK_PULL, 24);
                sl.playSound(null, target.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                        SoundSource.HOSTILE, 1.2F, 0.65F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_MAELSTROM.get(),
                        SoundSource.HOSTILE, 1.0F, 0.72F);
                // Particle tether: violet core, deep dust sheath, air beads and bubbles
                for (int i = 0; i < 12; i++) {
                    double t = i / 11.0D;
                    double x = Mth.lerp(t, this.getX(), target.getX());
                    double y = Mth.lerp(t, this.getY() + 1.4D, target.getY() + 1.0D);
                    double z = Mth.lerp(t, this.getZ(), target.getZ());
                    sl.sendParticles(ParticleTypes.WITCH, x, y, z, 1, 0.08D, 0.08D, 0.08D, 0.03D);
                    sl.sendParticles(PURPLE_DUST, x, y, z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
                    sl.sendParticles(DEEP_DUST, x, y - 0.05D, z, 1, 0.06D, 0.06D, 0.06D, 0.0D);
                    if (i % 2 == 0) {
                        sl.sendParticles(AIR_DUST, x, y + 0.05D, z, 1, 0.03D, 0.03D, 0.03D, 0.0D);
                    }
                    if (i > 8) {
                        sl.sendParticles(ParticleTypes.BUBBLE_POP, x, y, z, 1, 0.06D, 0.06D, 0.06D, 0.0D);
                    }
                }
                Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
                spawnVoidBurst(sl, targetCenter.x, targetCenter.y, targetCenter.z, 1.2D, 0.8F);
                sendCombatFx(sl, 3, this.getX(), this.getY() + 1.4D, this.getZ(),
                        this.getYRot(), enraged ? FX_CRIMSON : FX_CYAN,
                        (float) Math.min(18.0D, target.distanceTo(this)), this.getXRot(), 12);
                sendCombatFx(sl, 1, targetCenter.x, targetCenter.y, targetCenter.z,
                        0.0F, enraged ? FX_CRIMSON : FX_PURPLE, 2.6F, 0.0F, 10);
                Vec3 pull = this.position().subtract(target.position()).normalize().scale(enraged ? 1.35D : 1.15D);
                target.setDeltaMovement(target.getDeltaMovement().add(pull.x, 0.2D, pull.z));
                target.hurtMarked = true;
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 1));
                target.hurt(this.damageSources().mobAttack(this), enraged ? 8.0F : 6.0F);
                this.attackCooldown = enraged ? 48 : 65;
            }
            case ATTACK_BARRAGE -> {
                this.barrageShotsLeft = enraged ? 5 : 3;
                this.barrageDelay = 6;
                this.setAttackState(ATTACK_BARRAGE, this.barrageShotsLeft * (enraged ? 10 : 13) + 12);
                sl.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.HOSTILE, 1.3F, 1.4F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_ROAR.get(),
                        SoundSource.HOSTILE, 0.8F, 0.8F);
                sendCombatFx(sl, 1, this.getX(), this.getY() + 1.5D, this.getZ(),
                        this.getYRot(), FX_CYAN, 6.0F, 0.0F, 14);
            }
            case ATTACK_MAELSTROM -> {
                this.maelstromTicks = 70;
                this.setAttackState(ATTACK_MAELSTROM, 74);
                sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                        SoundSource.HOSTILE, 1.4F, 0.5F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_MAELSTROM.get(),
                        SoundSource.HOSTILE, 1.2F, 0.62F);
                sendCombatFx(sl, 1, this.getX(), this.getY() + 1.6D, this.getZ(),
                        this.getYRot(), FX_PURPLE, 12.0F, 0.0F, 24);
                sendCombatFx(sl, 2, this.getX(), this.getY() + 1.6D, this.getZ(),
                        0.0F, 0, 0.0F, 0.8F, 18);
                target.displayClientMessage(Component.literal("§d✦ Void Maelstrom — Break free or power a Trench Pylon!"), true);
            }
            case ATTACK_SLAM -> {
                this.slamTicks = 36;
                this.slamRingRadius = 0.0D;
                this.setAttackState(ATTACK_SLAM, 40);
                sl.playSound(null, this.blockPosition(), SoundEvents.WARDEN_ROAR,
                        SoundSource.HOSTILE, 1.4F, 0.65F);
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_TENTACLE_SLAM.get(),
                        SoundSource.HOSTILE, 0.9F, 0.55F);
                sendCombatFx(sl, 1, this.getX(), this.getY() + 1.3D, this.getZ(),
                        this.getYRot(), FX_CRIMSON, 10.0F, 0.0F, 20);
                sendCombatFx(sl, 2, this.getX(), this.getY() + 1.3D, this.getZ(),
                        0.0F, 0, 0.0F, 0.9F, 16);
            }
            case ATTACK_SUMMON -> {
                this.summonCooldown = 360;
                this.setAttackState(ATTACK_SUMMON, 30);
                sl.playSound(null, this.blockPosition(), SoundEvents.EVOKER_CAST_SPELL,
                        SoundSource.HOSTILE, 1.3F, 0.72F);
                sendCombatFx(sl, 14, this.getX(), this.getY() + 1.4D, this.getZ(),
                        this.getYRot(), FX_CRIMSON, 8.0F, 0.0F, 18);
                this.spawnRiftPiranhas(sl);
                this.attackCooldown = 60;
            }
            default -> this.attackCooldown = 30;
        }
    }

    private void fireRiftOrb(ServerLevel sl, Player target, boolean enraged) {
        Vec3 mouth = this.position().add(0.0D, 1.35D, 0.0D);
        Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(mouth).normalize();
        // Slight fan spread so consecutive orbs look menacing
        double spreadX = (this.random.nextDouble() - 0.5D) * 0.14D;
        double spreadY = (this.random.nextDouble() - 0.5D) * 0.08D;
        double spreadZ = (this.random.nextDouble() - 0.5D) * 0.14D;
        Vec3 vel = aim.add(spreadX, spreadY, spreadZ).normalize().scale(enraged ? 0.62D : 0.5D);
        this.activeOrbs.add(new RiftOrb(mouth.add(vel.scale(1.8D)), vel, 75));

        sl.playSound(null, this.blockPosition(), SoundEvents.SHULKER_SHOOT,
                SoundSource.HOSTILE, 0.95F, 0.72F + this.random.nextFloat() * 0.3F);
        sl.playSound(null, mouth.x, mouth.y, mouth.z, ModSounds.KRAKEN_ROAR.get(),
                SoundSource.HOSTILE, 0.55F, 1.0F + this.random.nextFloat() * 0.25F);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, mouth.x, mouth.y, mouth.z,
                5, 0.25D, 0.25D, 0.25D, 0.06D);
        sl.sendParticles(PURPLE_DUST, mouth.x, mouth.y, mouth.z,
                4, 0.2D, 0.2D, 0.2D, 0.0D);
        sl.sendParticles(DEEP_DUST, mouth.x, mouth.y, mouth.z,
                3, 0.18D, 0.18D, 0.18D, 0.0D);
        float orbYaw = (float) (Mth.atan2(vel.z, vel.x) * (180.0D / Math.PI)) - 90.0F;
        sendCombatFx(sl, 0, mouth.x, mouth.y, mouth.z, orbYaw,
                enraged ? FX_CRIMSON : FX_PURPLE, 2.4F, 0.0F, 8);
    }

    private void tickRiftOrbs(ServerLevel sl) {
        if (this.activeOrbs.isEmpty()) return;

        Player target = sl.getNearestPlayer(this, 32.0D);
        Iterator<RiftOrb> it = this.activeOrbs.iterator();
        while (it.hasNext()) {
            RiftOrb orb = it.next();
            orb.age++;

            // Gentle homing curve during the first 35 ticks
            if (target != null && !target.isCreative() && !target.isSpectator() && orb.age <= 35) {
                Vec3 toTarget = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(orb.pos).normalize();
                double speed = orb.vel.length();
                orb.vel = orb.vel.normalize().scale(0.92D).add(toTarget.scale(0.08D)).normalize().scale(speed);
            }

            orb.pos = orb.pos.add(orb.vel);
            sl.sendParticles(PURPLE_DUST, orb.pos.x, orb.pos.y, orb.pos.z,
                    1, 0.06D, 0.06D, 0.06D, 0.0D);
            if (orb.age % 2 == 0) {
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, orb.pos.x, orb.pos.y, orb.pos.z,
                        1, 0.05D, 0.05D, 0.05D, 0.02D);
                sl.sendParticles(ParticleTypes.END_ROD, orb.pos.x, orb.pos.y, orb.pos.z,
                        1, 0.04D, 0.04D, 0.04D, 0.005D);
            }
            if (orb.age % 3 == 0) {
                sl.sendParticles(DEEP_DUST, orb.pos.x, orb.pos.y, orb.pos.z,
                        1, 0.05D, 0.05D, 0.05D, 0.0D);
            }

            boolean hit = false;
            BlockPos bp = BlockPos.containing(orb.pos);
            if (!sl.getBlockState(bp).getCollisionShape(sl, bp).isEmpty()) {
                hit = true;
            } else {
                AABB hitBox = new AABB(orb.pos, orb.pos).inflate(0.85D);
                for (Player p : sl.getEntitiesOfClass(Player.class, hitBox)) {
                    if (p.isCreative() || p.isSpectator()) continue;
                    p.hurt(this.damageSources().indirectMagic(this, this), this.isEnraged() ? 9.0F : 7.0F);
                    p.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                    hit = true;
                    break;
                }
            }

            if (hit || orb.age >= orb.maxAge) {
                sl.sendParticles(ParticleTypes.WITCH, orb.pos.x, orb.pos.y, orb.pos.z,
                        6, 0.35D, 0.35D, 0.35D, 0.06D);
                spawnVoidBurst(sl, orb.pos.x, orb.pos.y, orb.pos.z, 1.0D, 0.75F);
                sendCombatFx(sl, 4, orb.pos.x, orb.pos.y, orb.pos.z,
                        this.getYRot(), this.isEnraged() ? FX_CRIMSON : FX_PURPLE, 1.8F, 0.0F, 7);
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, orb.pos.x, orb.pos.y, orb.pos.z,
                        1, 0.1D, 0.1D, 0.1D, 0.0D);
                sl.playSound(null, bp, SoundEvents.AMETHYST_CLUSTER_BREAK,
                        SoundSource.HOSTILE, 0.8F, 0.65F);
                sl.playSound(null, bp, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,
                        SoundSource.HOSTILE, 0.75F, 1.0F + this.random.nextFloat() * 0.35F);
                it.remove();
            }
        }
    }

    private int countNearbyPiranhas(ServerLevel sl) {
        AABB box = new AABB(this.anchorPos != null ? this.anchorPos : this.blockPosition()).inflate(28.0D);
        return sl.getEntitiesOfClass(RiftPiranhaEntity.class, box, p -> p.isAlive()).size();
    }

    private void spawnRiftPiranhas(ServerLevel sl) {
        int existing = this.countNearbyPiranhas(sl);
        int toSpawn = Math.min(3, Math.max(0, 4 - existing));
        if (toSpawn <= 0) return;

        sl.playSound(null, this.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON,
                SoundSource.HOSTILE, 1.3F, 0.6F);
        sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_MAELSTROM.get(),
                SoundSource.HOSTILE, 0.9F, 0.85F);
        BlockPos origin = this.anchorPos != null ? this.anchorPos : this.blockPosition();
        double ox = origin.getX() + 0.5D;
        double oy = origin.getY() + 2.0D;
        double oz = origin.getZ() + 0.5D;
        sendCombatFx(sl, 1, ox, oy, oz, this.getYRot(), FX_CRIMSON, 5.0F, 0.0F, 14);
        sendCombatFx(sl, 2, ox, oy, oz, 0.0F, 0, 0.0F, 0.3F, 10);
        for (int i = 0; i < toSpawn; i++) {
            double ang = this.random.nextDouble() * Math.PI * 2.0D;
            double sx = origin.getX() + 0.5D + Math.cos(ang) * 8.5D;
            double sy = origin.getY() + 2.0D + this.random.nextDouble() * 1.5D;
            double sz = origin.getZ() + 0.5D + Math.sin(ang) * 8.5D;
            RiftPiranhaEntity piranha = ModEntities.RIFT_PIRANHA.get().create(sl);
            if (piranha != null) {
                piranha.moveTo(sx, sy, sz, this.random.nextFloat() * 360.0F, 0.0F);
                sl.addFreshEntity(piranha);
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, sx, sy + 0.3D, sz,
                        8, 0.45D, 0.45D, 0.45D, 0.10D);
                spawnVoidBurst(sl, sx, sy + 0.3D, sz, 0.9D, 0.7F);
                sendCombatFx(sl, 1, sx, sy + 0.3D, sz, this.getYRot(),
                        FX_CRIMSON, 2.4F, 0.0F, 10);
            }
        }
    }

    private static void spawnParticleRing(ServerLevel sl, net.minecraft.core.particles.ParticleOptions particle,
                                          double cx, double cy, double cz, double radius, int count) {
        spawnParticleArc(sl, particle, cx, cy, cz, radius, count, 0.0D, Math.PI * 2.0D);
    }

    private static void spawnParticleArc(ServerLevel sl, net.minecraft.core.particles.ParticleOptions particle,
                                         double cx, double cy, double cz, double radius, int count,
                                         double startAngle, double sweep) {
        for (int i = 0; i < count; i++) {
            double ang = startAngle + (sweep * i) / count;
            sl.sendParticles(particle, cx + Math.cos(ang) * radius, cy, cz + Math.sin(ang) * radius,
                    1, 0.04D, 0.04D, 0.04D, 0.01D);
        }
    }

    /** Layered dust/portal ring matching the Void-Trench Sabre's void look. */
    private static void spawnVoidRing(ServerLevel sl, double cx, double cy, double cz, double radius,
                                      double rotation, boolean enraged) {
        spawnParticleRing(sl, enraged ? ParticleTypes.CRIMSON_SPORE : PURPLE_DUST, cx, cy, cz, radius, 16);
        spawnParticleRing(sl, DEEP_DUST, cx, cy - 0.08D, cz, radius * 0.82D, 10);
        spawnParticleArc(sl, ParticleTypes.END_ROD, cx, cy + 0.12D, cz, radius * 1.04D, 6,
                rotation, Math.PI * 0.9D);
        spawnParticleArc(sl, ParticleTypes.REVERSE_PORTAL, cx, cy + 0.05D, cz, radius * 0.92D, 6,
                rotation + Math.PI, Math.PI * 0.7D);
    }

    /** Slash crescent: bright outer arc plus a thin inner trail. */
    private static void spawnSlashArc(ServerLevel sl, double cx, double cy, double cz, double radius,
                                      double rotation, double sweep) {
        spawnParticleArc(sl, ParticleTypes.SWEEP_ATTACK, cx, cy, cz, radius, 4, rotation, sweep);
        spawnParticleArc(sl, PURPLE_DUST, cx, cy + 0.08D, cz, radius * 0.94D, 12, rotation, sweep);
        spawnParticleArc(sl, DEEP_DUST, cx, cy - 0.06D, cz, radius * 0.78D, 8, rotation, sweep);
        spawnParticleArc(sl, AIR_DUST, cx, cy + 0.16D, cz, radius * 1.02D, 6, rotation, sweep);
    }

    /** Focused void burst echoing the Sabre's Void Execution hit. */
    private static void spawnVoidBurst(ServerLevel sl, double x, double y, double z, double spread, float power) {
        sl.sendParticles(PURPLE_DUST, x, y, z, Math.max(4, (int) (8 * power)), spread * 0.5D, spread * 0.4D, spread * 0.5D, 0.02D);
        sl.sendParticles(DEEP_DUST, x, y, z, Math.max(3, (int) (6 * power)), spread * 0.55D, spread * 0.35D, spread * 0.55D, 0.01D);
        sl.sendParticles(AIR_DUST, x, y, z, Math.max(2, (int) (5 * power)), spread * 0.35D, spread * 0.35D, spread * 0.35D, 0.0D);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, Math.max(3, (int) (8 * power)), spread * 0.4D, spread * 0.45D, spread * 0.4D, 0.10D);
    }

    private void tickCoordinatedTentacles(ServerLevel sl) {
        if (this.aliveTentacleCount <= 0 || this.tentacleIds.isEmpty()) {
            return;
        }
        if (this.waveTicksRemaining > 0) {
            this.waveTicksRemaining--;
            if (this.waveTicksRemaining % 5 == 0 && this.waveIndex < this.tentacleIds.size()) {
                Entity e = sl.getEntity(this.tentacleIds.get(this.waveIndex++));
                if (e instanceof RiftArenaTentacleEntity tentacle && tentacle.isAlive()) {
                    Vec3 center = this.anchorPos != null
                            ? Vec3.atCenterOf(this.anchorPos)
                            : this.position();
                    tentacle.triggerCoordinatedSlam(sl, center, 7.6D);
                }
            }
            return;
        }
        if (this.coordinatedCooldown > 0) {
            this.coordinatedCooldown--;
            return;
        }
        Player target = sl.getNearestPlayer(this, ARENA_RADIUS + 6.0D);
        if (target == null || target.isCreative() || target.isSpectator()) {
            this.coordinatedCooldown = 30;
            return;
        }
        if (this.useWaveNext) {
            this.waveIndex = 0;
            this.waveTicksRemaining = this.tentacleIds.size() * 5;
        } else {
            int count = this.tentacleIds.size();
            int first = this.random.nextInt(count);
            int opposite = (first + Math.max(1, count / 2)) % count;
            for (int idx : new int[]{first, opposite}) {
                Entity e = sl.getEntity(this.tentacleIds.get(idx));
                if (e instanceof RiftArenaTentacleEntity tentacle && tentacle.isAlive()) {
                    tentacle.triggerCoordinatedSlam(sl, target.position(), 7.8D);
                }
            }
        }
        this.useWaveNext = !this.useWaveNext;
        this.coordinatedCooldown = this.isEnraged() ? 95 : 130;
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (this.level() instanceof ServerLevel sl) {
            double ax = this.anchorPos != null ? this.anchorPos.getX() + 0.5D : this.getX();
            double ay = this.anchorPos != null ? this.anchorPos.getY() + 1.0D : this.getY();
            double az = this.anchorPos != null ? this.anchorPos.getZ() + 0.5D : this.getZ();

            if (this.deathTime == 1) {
                sl.setWeatherParameters(0, 12000, true, true);
                sl.playSound(null, ax, ay, az, ModSounds.RIFT_QUAKE.value(), SoundSource.AMBIENT, 3.0F, 0.75F);
                sl.playSound(null, ax, ay, az, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 4.0F, 0.6F);
            }

            if (this.deathTime % 4 == 0) {
                float shakeIntensity = Math.max(0.4F, 2.8F * (1.0F - (float) this.deathTime / DEATH_SEQUENCE_TICKS));
                sendCombatFx(sl, 2, ax, ay, az, 0.0F, 0, 0.0F, shakeIntensity, 15);
                sl.playSound(null, ax, ay, az, SoundEvents.RESPAWN_ANCHOR_AMBIENT, SoundSource.AMBIENT, 1.2F, 0.45F);
                if (this.deathTime % 8 == 0) {
                    sl.playSound(null, ax, ay, az, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 3.0F, 0.7F);
                    double angle = sl.random.nextDouble() * Math.PI * 2.0D;
                    double dist = sl.random.nextDouble() * (ARENA_RADIUS - 4.0D);
                    double bx = ax + Math.cos(angle) * dist;
                    double bz = az + Math.sin(angle) * dist;
                    int surfaceY = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, (int)bx, (int)bz);
                    sendCombatFx(sl, 16, bx, surfaceY, bz, 0.0F, 0x0FA8B8, 1.5F, 35.0F, 25);
                }
            }

            sl.sendParticles(ParticleTypes.END_ROD, ax, ay + this.deathTime * 0.35D, az,
                    5, 0.25D, 0.45D, 0.25D, 0.04D);
            if (this.deathTime % 4 == 0) {
                spawnVoidBurst(sl, this.getX(), this.getY() + 1.5D, this.getZ(), 2.4D, 1.1F);
            }
            if (this.deathTime == DEATH_SEQUENCE_TICKS - 1) {
                sl.playSound(null, this.blockPosition(), ModSounds.KRAKEN_ROAR.get(),
                        SoundSource.HOSTILE, 1.5F, 0.62F);
                sl.playSound(null, this.blockPosition(), SoundEvents.WITHER_DEATH,
                        SoundSource.HOSTILE, 1.25F, 0.72F);
                sl.playSound(null, this.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                        SoundSource.WEATHER, 5.0F, 0.5F);
                sendCombatFx(sl, 1, ax, ay + 1.0D, az, this.getYRot(), FX_CYAN, 14.0F, 0.0F, 20);
                sendCombatFx(sl, 2, ax, ay + 1.0D, az, 0.0F, 0, 0.0F, 1.2F, 18);
            }
            if (this.deathTime >= DEATH_SEQUENCE_TICKS && !this.isRemoved()) {
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    private static float rotLerp(float current, float target, float maxDelta) {
        float diff = Mth.wrapDegrees(target - current);
        return current + Mth.clamp(diff, -maxDelta, maxDelta);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (ModConfig.perPlayerVaultLoot.get()) {
            RiftVaultSavedData vaultData = RiftVaultSavedData.get(level);
            RiftVaultSavedData.VaultEntry entry = vaultData.findNearestEntry(this.blockPosition(), 32.0D);
            AABB rewardBox = this.getBoundingBox().inflate(32.0D);
            boolean awardedAny = false;
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, rewardBox)) {
                if (player.isSpectator()) continue;
                if (entry != null) {
                    if (entry.claimedBossPlayers().contains(player.getUUID())) {
                        continue;
                    }
                    entry.claimedBossPlayers().add(player.getUUID());
                    awardedAny = true;
                }
                giveKrakenBossLoot(level, player);
            }
            if (entry != null && awardedAny) {
                vaultData.setDirty();
            }
            if (entry == null) {
                this.spawnAtLocation(new ItemStack(ModItems.KRAKEN_VAULT_KEY.get(), 1));
                this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 2 + this.random.nextInt(2)));
                this.spawnAtLocation(new ItemStack(ModItems.RIAFTANT_ORE.get(), 4 + this.random.nextInt(4)));
            }
        } else {
            this.spawnAtLocation(new ItemStack(ModItems.KRAKEN_VAULT_KEY.get(), 1));
            this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 2 + this.random.nextInt(2)));
            this.spawnAtLocation(new ItemStack(ModItems.RIAFTANT_ORE.get(), 4 + this.random.nextInt(4)));
        }
    }

    private static void giveKrakenBossLoot(ServerLevel level, ServerPlayer player) {
        RandomSource r = level.getRandom();
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(ModItems.KRAKEN_VAULT_KEY.get(), 1));
        loot.add(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 2 + r.nextInt(2)));
        loot.add(new ItemStack(ModItems.RIAFTANT_ORE.get(), 4 + r.nextInt(4)));
        for (ItemStack stack : loot) {
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        player.displayClientMessage(Component.literal("§5✦ Rift Kraken Slain — Abyssal Reward Claimed!"), true);
    }
}
