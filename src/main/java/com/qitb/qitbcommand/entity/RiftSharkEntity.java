package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModEntities;

import com.qitb.qitbcommand.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.qitb.qitbcommand.network.CombatFxPayload;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RiftSharkEntity extends Monster {

    private final ServerBossEvent bossEvent;

    private int dashCooldown = 40;
    private int dashActiveTicks = 0;
    private Vec3 dashDir = Vec3.ZERO;
    private final Set<UUID> dashHitIds = new HashSet<>();

    private int waveCooldown = 80;
    private int waveActiveTicks = 0;
    private Vec3 wavePos = Vec3.ZERO;
    private Vec3 waveDir = Vec3.ZERO;
    private final Set<UUID> waveHitIds = new HashSet<>();

    private int piranhaCooldown = 140;
    private boolean spawnedEnragePack = false;

    public RiftSharkEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.03F, 0.12F, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
        this.xpReward = 45;
        this.bossEvent = new ServerBossEvent(
                this.getDisplayName(),
                BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_10
        );
        this.bossEvent.setDarkenScreen(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return WaterAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 120.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 2.15D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75D);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.45D, true));
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 1.1D, 15));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected int decreaseAirSupply(int currentAir) {
        return currentAir;
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            this.moveRelative(this.getSpeed(), travelVector);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9D));
        } else {
            super.travel(travelVector);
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

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        float hpRatio = Math.max(0.0F, Math.min(1.0F, this.getHealth() / this.getMaxHealth()));
        this.bossEvent.setProgress(hpRatio);
        this.bossEvent.setName(this.getDisplayName());

        boolean enraged = hpRatio < 0.5F;

        if (this.dashCooldown > 0) this.dashCooldown--;
        if (this.waveCooldown > 0) this.waveCooldown--;
        if (this.piranhaCooldown > 0) this.piranhaCooldown--;
        if (this.getAirSupply() < this.getMaxAirSupply()) {
            this.setAirSupply(this.getMaxAirSupply());
        }

        LivingEntity target = this.getTarget();

        if (target != null && target.isAlive()) {
            double dist = this.distanceTo(target);

            // Summon Rift Piranha servants (immediate pack at Phase 2, or periodic reinforcement)
            if (enraged && !this.spawnedEnragePack) {
                this.spawnedEnragePack = true;
                summonPiranhaPack(serverLevel, target, 3);
                this.piranhaCooldown = 260;
            } else if (this.piranhaCooldown <= 0) {
                int nearby = serverLevel.getEntitiesOfClass(RiftPiranhaEntity.class, this.getBoundingBox().inflate(24.0D)).size();
                if (nearby < 4) {
                    summonPiranhaPack(serverLevel, target, 2);
                }
                this.piranhaCooldown = enraged ? 220 : 320;
            }

            // Long-range Warden/Trident-style advancing wave (12-34 blocks)
            if (this.waveActiveTicks <= 0 && this.waveCooldown <= 0 && dist >= 12.0D && dist <= 34.0D) {
                startRiftWave(serverLevel, target, enraged);
            }
            // Mid-range Cleaver-style lunge dash (5-16 blocks)
            else if (this.dashActiveTicks <= 0 && this.dashCooldown <= 0 && dist >= 5.0D && dist <= 16.0D) {
                startSharkDash(serverLevel, target, enraged);
            }
        }

        if (this.dashActiveTicks > 0) {
            tickSharkDash(serverLevel);
        }

        if (this.waveActiveTicks > 0) {
            tickRiftWave(serverLevel);
        }
    }

    private void startSharkDash(ServerLevel level, LivingEntity target, boolean enraged) {
        Vec3 from = this.getEyePosition();
        Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 dir = to.subtract(from).normalize();

        this.dashDir = dir;
        this.dashActiveTicks = 12;
        this.dashCooldown = enraged ? 65 : 95;
        this.dashHitIds.clear();

        this.getLookControl().setLookAt(target, 60.0F, 60.0F);
        this.setDeltaMovement(dir.scale(enraged ? 1.8D : 1.55D));
        this.hasImpulse = true;

        level.playSound(null, this.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 1.4F, 0.75F);
        level.playSound(null, this.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.9F, 0.65F);

        PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY() + 1.0, this.getZ(), 48.0,
                new CombatFxPayload(1, this.getX(), this.getY() + 1.0, this.getZ(), this.getYRot(),
                        0x3FA9FF, 5.0f, 0.0f, 10));
        PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY() + 1.0, this.getZ(), 56.0,
                new CombatFxPayload(2, this.getX(), this.getY() + 1.0, this.getZ(), 0.0f, 0, 0.0f, 1.0f, 10));
    }

    private void tickSharkDash(ServerLevel level) {
        this.dashActiveTicks--;
        this.setDeltaMovement(this.dashDir.scale(1.25D));
        this.hasImpulse = true;

        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                this.getX(), this.getY() + 0.6D, this.getZ(),
                10, 0.5D, 0.4D, 0.5D, 0.12D);
        level.sendParticles(ParticleTypes.SPLASH,
                this.getX(), this.getY() + 0.5D, this.getZ(),
                6, 0.4D, 0.3D, 0.4D, 0.1D);

        AABB hitBox = this.getBoundingBox().inflate(0.9D);
        List<LivingEntity> victims = level.getEntitiesOfClass(
                LivingEntity.class, hitBox,
                e -> e != this && !(e instanceof RiftSharkEntity) && !this.dashHitIds.contains(e.getUUID())
        );

        for (LivingEntity victim : victims) {
            this.dashHitIds.add(victim.getUUID());
            victim.hurt(this.damageSources().mobAttack(this), 14.0F);
            victim.push(this.dashDir.x * 0.9D, 0.35D, this.dashDir.z * 0.9D);
            victim.hurtMarked = true;
            level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.2F, 0.8F);
        }
    }

    private void startRiftWave(ServerLevel level, LivingEntity target, boolean enraged) {
        Vec3 start = this.getEyePosition();
        Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        this.waveDir = to.subtract(start).normalize();
        this.wavePos = start.add(this.waveDir.scale(1.8D));
        this.waveActiveTicks = 22;
        this.waveCooldown = enraged ? 85 : 120;
        this.waveHitIds.clear();

        this.getLookControl().setLookAt(target, 60.0F, 60.0F);
        level.playSound(null, this.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.6F, 0.85F);
        level.playSound(null, this.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.1F, 1.1F);

        PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY() + 1.0, this.getZ(), 48.0,
                new CombatFxPayload(1, this.getX(), this.getY() + 1.0, this.getZ(), this.getYRot(),
                        0x3FA9FF, 6.0f, 0.0f, 12));
        PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY() + 1.0, this.getZ(), 56.0,
                new CombatFxPayload(2, this.getX(), this.getY() + 1.0, this.getZ(), 0.0f, 0, 0.0f, 1.1f, 12));
    }

    private void tickRiftWave(ServerLevel level) {
        this.waveActiveTicks--;
        this.wavePos = this.wavePos.add(this.waveDir.scale(1.65D));

        Vec3 right = new Vec3(-this.waveDir.z, 0.0D, this.waveDir.x);
        if (right.lengthSqr() < 1.0E-4D) {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            right = right.normalize();
        }

        // Wide wave front (trident tide + warden sonic ring feel)
        if (this.waveActiveTicks % 2 == 0) {
            level.sendParticles(ParticleTypes.SONIC_BOOM,
                    this.wavePos.x, this.wavePos.y, this.wavePos.z,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        for (int i = -2; i <= 2; i++) {
            Vec3 p = this.wavePos.add(right.scale(i * 0.85D));
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.x, p.y, p.z, 3, 0.15D, 0.65D, 0.15D, 0.08D);
            level.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 3, 0.2D, 0.5D, 0.2D, 0.06D);
            level.sendParticles(ParticleTypes.GLOW, p.x, p.y, p.z, 1, 0.15D, 0.4D, 0.15D, 0.02D);
        }

        AABB waveBox = new AABB(this.wavePos, this.wavePos).inflate(2.4D, 2.0D, 2.4D);
        List<LivingEntity> victims = level.getEntitiesOfClass(
                LivingEntity.class, waveBox,
                e -> e != this && !(e instanceof RiftSharkEntity) && !this.waveHitIds.contains(e.getUUID())
        );

        for (LivingEntity victim : victims) {
            this.waveHitIds.add(victim.getUUID());
            victim.hurt(this.damageSources().sonicBoom(this), 10.0F);
            victim.push(this.waveDir.x * 1.15D, 0.4D, this.waveDir.z * 1.15D);
            victim.hurtMarked = true;
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        }
    }

    private void summonPiranhaPack(ServerLevel level, LivingEntity target, int count) {
        level.playSound(null, this.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.3F, 0.7F);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY() + 0.6D, this.getZ(), 20, 1.8D, 0.8D, 1.8D, 0.12D);
        for (int i = 0; i < count; i++) {
            RiftPiranhaEntity piranha = ModEntities.RIFT_PIRANHA.get().create(level);
            if (piranha != null) {
                double angle = (Math.PI * 2.0D / count) * i;
                piranha.moveTo(
                        this.getX() + Math.cos(angle) * 2.8D,
                        this.getY() + 0.3D,
                        this.getZ() + Math.sin(angle) * 2.8D,
                        this.getYRot(), 0.0F
                );
                piranha.setTarget(target);
                level.addFreshEntity(piranha);
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.DROWNED_AMBIENT_WATER;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ELDER_GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.RIFTFANG.get()));
        this.spawnAtLocation(new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + this.random.nextInt(3)));
        this.spawnAtLocation(new ItemStack(Items.COD, 2 + this.random.nextInt(2)));
    }

}
