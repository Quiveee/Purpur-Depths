package com.qitb.qitbcommand.entity;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class RiftPiranhaEntity extends Monster {
    private static final String BOSS_SUMMONED_TAG = "BossSummoned";
    private static final double SWARM_ALERT_RADIUS = 12.0D;
    private static final double SWARM_ALERT_RADIUS_SQR = SWARM_ALERT_RADIUS * SWARM_ALERT_RADIUS;
    private static final float FEEDING_FRENZY_HEALTH_RATIO = 0.5F;
    private static final int NORMAL_BITE_COOLDOWN = 20;
    private static final int FRENZY_BITE_COOLDOWN = 13;
    private static final ResourceLocation FRENZY_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath("qitbcommand", "piranha_frenzy_speed");
    private static final AttributeModifier FRENZY_SPEED_MODIFIER =
            new AttributeModifier(FRENZY_SPEED_ID, 0.22D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final DustParticleOptions FRENZY_BLOOD_PARTICLE =
            new DustParticleOptions(new Vector3f(0.85F, 0.12F, 0.16F), 0.75F);

    private boolean bossSummoned;
    private boolean feedingFrenzy;
    private boolean alertingSwarm;

    public RiftPiranhaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothSwimmingMoveControl(this, 90, 14, 0.04F, 0.14F, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 14);
        this.xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.ATTACK_DAMAGE, 4.5D)
                .add(Attributes.MOVEMENT_SPEED, 1.9D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.1D);
    }

    public boolean isBossSummoned() {
        return this.bossSummoned;
    }

    public void setBossSummoned(boolean bossSummoned) {
        this.bossSummoned = bossSummoned;
        if (bossSummoned) {
            this.setFeedingFrenzy(false);
        }
    }

    public boolean isFeedingFrenzy() {
        return this.feedingFrenzy;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new PiranhaAttackGoal());
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 1.15D, 12));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        if (!this.level().isClientSide
                && !this.bossSummoned
                && target instanceof Player player
                && player.isAlive()
                && !player.isSpectator()) {
            this.alertNearbySwarm(player);
        }
    }

    private void alertNearbySwarm(Player player) {
        if (this.alertingSwarm) {
            return;
        }
        this.alertingSwarm = true;
        try {
            AABB alertBox = this.getBoundingBox().inflate(SWARM_ALERT_RADIUS);
            List<RiftPiranhaEntity> nearby = this.level().getEntitiesOfClass(
                    RiftPiranhaEntity.class,
                    alertBox,
                    piranha -> piranha != this
                            && piranha.isAlive()
                            && !piranha.bossSummoned
                            && piranha.getTarget() != player
            );
            for (RiftPiranhaEntity piranha : nearby) {
                if (this.distanceToSqr(piranha) <= SWARM_ALERT_RADIUS_SQR) {
                    piranha.alertingSwarm = true;
                    try {
                        piranha.setTarget(player);
                    } finally {
                        piranha.alertingSwarm = false;
                    }
                }
            }
        } finally {
            this.alertingSwarm = false;
        }
    }

    private void updateFeedingFrenzy() {
        boolean shouldFrenzy = false;
        if (!this.bossSummoned && this.getTarget() instanceof Player player && player.isAlive()) {
            shouldFrenzy = player.getHealth() <= player.getMaxHealth() * FEEDING_FRENZY_HEALTH_RATIO;
        }
        this.setFeedingFrenzy(shouldFrenzy);

        if (this.feedingFrenzy
                && this.isInWaterOrBubble()
                && this.tickCount % 4 == 0
                && this.level() instanceof ServerLevel serverLevel) {
            double x = this.getX();
            double y = this.getY() + this.getBbHeight() * 0.5D;
            double z = this.getZ();
            serverLevel.sendParticles(FRENZY_BLOOD_PARTICLE, x, y, z, 2, 0.25D, 0.18D, 0.25D, 0.01D);
            serverLevel.sendParticles(ParticleTypes.BUBBLE, x, y, z, 1, 0.2D, 0.15D, 0.2D, 0.02D);
        }
    }

    private void setFeedingFrenzy(boolean active) {
        this.feedingFrenzy = active;
        AttributeInstance speedAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) {
            return;
        }
        if (active) {
            if (!speedAttr.hasModifier(FRENZY_SPEED_ID)) {
                speedAttr.addTransientModifier(FRENZY_SPEED_MODIFIER);
            }
        } else if (speedAttr.hasModifier(FRENZY_SPEED_ID)) {
            speedAttr.removeModifier(FRENZY_SPEED_ID);
        }
    }

    @Override
    protected int decreaseAirSupply(int currentAir) {
        return currentAir;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.getAirSupply() < this.getMaxAirSupply()) {
            this.setAirSupply(this.getMaxAirSupply());
        }
        this.updateFeedingFrenzy();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean(BOSS_SUMMONED_TAG, this.bossSummoned);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.bossSummoned = compound.getBoolean(BOSS_SUMMONED_TAG);
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            this.moveRelative(this.getSpeed(), travelVector);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.88D));
        } else {
            super.travel(travelVector);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.COD_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COD_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COD_DEATH;
    }

    private class PiranhaAttackGoal extends MeleeAttackGoal {
        private int biteCooldown;

        PiranhaAttackGoal() {
            super(RiftPiranhaEntity.this, 1.55D, true);
        }

        @Override
        public void start() {
            super.start();
            this.biteCooldown = 0;
        }

        @Override
        public void stop() {
            super.stop();
            this.biteCooldown = 0;
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (this.biteCooldown > 0) {
                this.biteCooldown--;
                return;
            }
            if (this.canPerformAttack(target)) {
                this.mob.swing(InteractionHand.MAIN_HAND);
                this.mob.doHurtTarget(target);
                int interval = RiftPiranhaEntity.this.feedingFrenzy
                        ? FRENZY_BITE_COOLDOWN
                        : NORMAL_BITE_COOLDOWN;
                this.biteCooldown = this.adjustedTickDelay(interval);
            }
        }
    }
}
