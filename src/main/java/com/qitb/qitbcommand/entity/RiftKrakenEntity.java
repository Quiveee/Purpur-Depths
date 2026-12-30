package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Anchored Desolate Rifts boss guarding the Kraken Vault Key:
 *  - High HP (320), purple boss bar turning red below 50%
 *  - Tentacle Lash (close-mid AoE whip) & Abyssal Pull (pulls distant swimmers in)
 *  - Ink Shroud phase: 60% damage reduction + brief Darkness aura
 *  - Trench Pylon Counter: active Trench Pylons within 22 blocks pierce the
 *    shroud, expose glowing weak points (+50% damage taken), and stagger wind-ups!
 */
public class RiftKrakenEntity extends Monster {

    private static final EntityDataAccessor<Boolean> SHROUDED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EXPOSED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_ANIM =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.literal("Rift Kraken"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
    );

    private BlockPos anchorPos = null;
    private int attackCooldown = 50;
    private int shroudTimer = 0;
    private int staggerTicks = 0;

    public RiftKrakenEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 320.0D)
                .add(Attributes.ATTACK_DAMAGE, 11.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 36.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.14D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHROUDED, false);
        builder.define(EXPOSED, false);
        builder.define(ATTACK_ANIM, 0);
    }

    public boolean isShrouded() {
        return this.entityData.get(SHROUDED);
    }

    public boolean isExposed() {
        return this.entityData.get(EXPOSED);
    }

    public int getAttackAnim() {
        return this.entityData.get(ATTACK_ANIM);
    }

    public void setAnchorPos(BlockPos pos) {
        this.anchorPos = pos.immutable();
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
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.anchorPos != null) {
            tag.putLong("AnchorPos", this.anchorPos.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorPos")) {
            this.anchorPos = BlockPos.of(tag.getLong("AnchorPos"));
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float finalAmount = amount;
        if (this.isExposed()) {
            // Active Trench Pylon pierced the ink shroud — bonus weak-point damage!
            finalAmount *= 1.5F;
        } else if (this.isShrouded()) {
            // Protected by ink shroud unless countered by an active Trench Pylon
            finalAmount *= 0.4F;
        }
        return super.hurt(source, finalAmount);
    }

    @Override
    public void tick() {
        super.tick();
        this.setAirSupply(this.getMaxAirSupply());

        if (this.anchorPos == null && !this.level().isClientSide) {
            this.anchorPos = this.blockPosition();
        }

        // Keep boss softly anchored near the center of its floating arena
        if (this.anchorPos != null && !this.level().isClientSide) {
            Vec3 anchorCenter = Vec3.atCenterOf(this.anchorPos).add(0, 2.2D, 0);
            Vec3 toAnchor = anchorCenter.subtract(this.position());
            if (toAnchor.lengthSqr() > 4.0D) {
                this.setDeltaMovement(this.getDeltaMovement().add(toAnchor.normalize().scale(0.06D)));
            } else {
                // Gentle underwater bob
                this.setDeltaMovement(this.getDeltaMovement().x * 0.7D,
                        Math.sin(this.tickCount * 0.08D) * 0.02D,
                        this.getDeltaMovement().z * 0.7D);
            }
        }

        if (this.level() instanceof ServerLevel sl) {
            float hpPct = this.getHealth() / this.getMaxHealth();
            this.bossEvent.setProgress(hpPct);
            this.bossEvent.setColor(hpPct < 0.5F ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);

            // Check Trench Pylon counter every 15 ticks
            if (this.tickCount % 15 == 0) {
                boolean countered = TrenchPylonSavedData.hasActivePylonWithin(sl, this.blockPosition(), 22.0D);
                if (countered) {
                    if (this.isShrouded()) {
                        this.entityData.set(SHROUDED, false);
                        this.staggerTicks = 60;
                        sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                                SoundSource.HOSTILE, 1.2F, 0.75F);
                        sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 2.0D, this.getZ(),
                                35, 1.8D, 1.4D, 1.8D, 0.08D);
                    }
                    this.entityData.set(EXPOSED, true);
                } else {
                    this.entityData.set(EXPOSED, false);
                }
            }

            if (this.getAttackAnim() > 0) {
                this.entityData.set(ATTACK_ANIM, this.getAttackAnim() - 1);
            }

            if (this.staggerTicks > 0) {
                this.staggerTicks--;
                if (this.tickCount % 6 == 0) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.8D, this.getZ(),
                            6, 1.2D, 0.8D, 1.2D, 0.05D);
                }
                return;
            }

            // Ink Shroud phase cycle
            if (this.shroudTimer > 0) {
                this.shroudTimer--;
                if (this.tickCount % 4 == 0) {
                    sl.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 1.5D, this.getZ(),
                            10, 2.5D, 1.5D, 2.5D, 0.05D);
                }
                if (this.shroudTimer == 0) {
                    this.entityData.set(SHROUDED, false);
                }
            } else if (!this.isExposed() && this.tickCount % 260 == 0 && hpPct < 0.85F) {
                this.entityData.set(SHROUDED, true);
                this.shroudTimer = 140;
                sl.playSound(null, this.blockPosition(), SoundEvents.SQUID_SQUIRT,
                        SoundSource.HOSTILE, 1.4F, 0.55F);
                AABB inkBox = this.getBoundingBox().inflate(18.0D);
                for (Player p : sl.getEntitiesOfClass(Player.class, inkBox)) {
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0));
                }
            }

            // Tentacle Attacks
            if (this.attackCooldown > 0) {
                this.attackCooldown--;
            } else {
                Player target = sl.getNearestPlayer(this, 18.0D);
                if (target != null && !target.isCreative() && !target.isSpectator()) {
                    double dist = target.distanceTo(this);
                    this.entityData.set(ATTACK_ANIM, 20);
                    if (dist <= 9.5D) {
                        // Tentacle Lash AoE slam
                        sl.playSound(null, this.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE,
                                SoundSource.HOSTILE, 0.9F, 0.6F);
                        sl.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.0D, this.getZ(),
                                40, 4.0D, 0.8D, 4.0D, 0.2D);
                        for (LivingEntity e : sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(9.5D))) {
                            if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                            e.hurt(this.damageSources().mobAttack(this), this.isExposed() ? 7.0F : 11.0F);
                            Vec3 kb = e.position().subtract(this.position()).normalize().scale(0.9D);
                            e.setDeltaMovement(e.getDeltaMovement().add(kb.x, 0.35D, kb.z));
                            e.hurtMarked = true;
                        }
                        this.attackCooldown = this.isExposed() ? 80 : 55;
                    } else {
                        // Abyssal Pull tentacle yank
                        sl.playSound(null, target.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE,
                                SoundSource.HOSTILE, 1.2F, 0.55F);
                        sl.sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + 1.0D, target.getZ(),
                                18, 0.5D, 0.5D, 0.5D, 0.08D);
                        Vec3 pull = this.position().subtract(target.position()).normalize().scale(1.1D);
                        target.setDeltaMovement(target.getDeltaMovement().add(pull.x, 0.15D, pull.z));
                        target.hurtMarked = true;
                        target.hurt(this.damageSources().mobAttack(this), 6.0F);
                        this.attackCooldown = 70;
                    }
                } else {
                    this.attackCooldown = 30;
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // Guaranteed Kraken Vault Key to unlock the sealed Overgrown Rift Vault
        this.spawnAtLocation(new ItemStack(ModItems.KRAKEN_VAULT_KEY.get(), 1));
        this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 1 + this.random.nextInt(2)));
        this.spawnAtLocation(new ItemStack(ModItems.RIAFTANT_ORE.get(), 3 + this.random.nextInt(4)));
    }
}
