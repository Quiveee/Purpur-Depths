package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.ModItems;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

public class AbyssalMawEntity extends Monster {
    private static final EntityDataAccessor<Integer> DATA_AMBUSH_STATE =
            SynchedEntityData.defineId(AbyssalMawEntity.class, EntityDataSerializers.INT);

    private static final int STATE_HUNTING = 0;
    private static final int STATE_HIDDEN = 1;
    private static final int STATE_ERUPTING = 2;

    private static final String AMBUSH_STATE_TAG = "AmbushState";
    private static final String GRAPPLE_COOLDOWN_TAG = "GrappleCooldown";

    private static final double AMBUSH_TRIGGER_RADIUS = 7.0D;
    private static final double AMBUSH_TRIGGER_RADIUS_SQR = AMBUSH_TRIGGER_RADIUS * AMBUSH_TRIGGER_RADIUS;
    private static final int REEF_SEARCH_RADIUS = 10;
    private static final int ERUPT_TICKS = 18;
    private static final int GRAPPLE_COOLDOWN_TICKS = 70;
    private static final int GRAPPLE_SLOW_TICKS = 80;
    private static final int AMBUSH_RESCAN_INTERVAL = 40;

    private static final Direction[] DEN_DIRECTIONS = {
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP
    };

    private int eruptTicks;
    private int grappleCooldown;
    private int ambushScanCooldown;

    public AbyssalMawEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 0.0f);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.06f, 0.1f, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 38.0)
                .add(Attributes.ATTACK_DAMAGE, 6.5)
                .add(Attributes.MOVEMENT_SPEED, 1.45)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AMBUSH_STATE, STATE_HUNTING);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MawGrappleAttackGoal());
        this.goalSelector.addGoal(2, new RandomSwimmingGoal(this, 0.9, 18));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    public boolean isHiddenInReef() {
        return this.entityData.get(DATA_AMBUSH_STATE) == STATE_HIDDEN;
    }

    public boolean isErupting() {
        return this.entityData.get(DATA_AMBUSH_STATE) == STATE_ERUPTING;
    }

    private int getAmbushState() {
        return this.entityData.get(DATA_AMBUSH_STATE);
    }

    private void setAmbushState(int state) {
        this.entityData.set(DATA_AMBUSH_STATE, state);
        this.setInvisible(state == STATE_HIDDEN);
        this.setNoAi(state != STATE_HUNTING);
        this.setNoGravity(state == STATE_HIDDEN);
        if (state == STATE_HIDDEN) {
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(AMBUSH_STATE_TAG, this.getAmbushState());
        tag.putInt(GRAPPLE_COOLDOWN_TAG, this.grappleCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int savedState = tag.contains(AMBUSH_STATE_TAG) ? tag.getInt(AMBUSH_STATE_TAG) : STATE_HUNTING;
        if (savedState != STATE_HIDDEN) {
            savedState = STATE_HUNTING;
        }
        this.setAmbushState(savedState);
        this.grappleCooldown = Math.max(0, tag.getInt(GRAPPLE_COOLDOWN_TAG));
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            this.tickAmbush(serverLevel);
        }
        super.tick();
    }

    private void tickAmbush(ServerLevel level) {
        if (this.grappleCooldown > 0) {
            this.grappleCooldown--;
        }
        if (this.ambushScanCooldown > 0) {
            this.ambushScanCooldown--;
        }

        int state = this.getAmbushState();
        if (state == STATE_HIDDEN) {
            this.setDeltaMovement(Vec3.ZERO);
            if (this.tickCount % 10 == 0) {
                level.sendParticles(ParticleTypes.BUBBLE,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 1.1D,
                        this.getY() + 0.35D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 1.1D,
                        2, 0.1D, 0.15D, 0.1D, 0.02D);
            }
            Player passing = this.findPassingPlayer(level);
            if (passing != null) {
                this.erupt(passing);
            }
            return;
        }

        if (state == STATE_ERUPTING) {
            if (this.eruptTicks > 0) {
                this.eruptTicks--;
                LivingEntity target = this.getTarget();
                if (target != null && target.isAlive() && this.eruptTicks > ERUPT_TICKS - 12) {
                    Vec3 toTarget = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                            .subtract(this.position().add(0.0D, this.getBbHeight() * 0.5D, 0.0D));
                    if (toTarget.lengthSqr() > 0.01D) {
                        Vec3 dir = toTarget.normalize();
                        this.setDeltaMovement(this.getDeltaMovement().scale(0.65D).add(dir.scale(0.14D)));
                    }
                }
            } else {
                this.setAmbushState(STATE_HUNTING);
            }
            return;
        }

        LivingEntity target = this.getTarget();
        if ((target == null || !target.isAlive()) && this.ambushScanCooldown <= 0) {
            this.ambushScanCooldown = AMBUSH_RESCAN_INTERVAL;
            this.tryEnterAmbush(level, true);
        }
    }

    @Nullable
    private Player findPassingPlayer(ServerLevel level) {
        Player nearest = null;
        double bestDist = AMBUSH_TRIGGER_RADIUS_SQR;
        for (Player player : level.getEntitiesOfClass(Player.class,
                this.getBoundingBox().inflate(AMBUSH_TRIGGER_RADIUS),
                p -> p.isAlive()
                        && !p.isCreative()
                        && !p.isSpectator()
                        && Math.abs(p.getY() - this.getY()) <= 4.5D)) {
            double dist = player.distanceToSqr(this);
            if (dist <= bestDist) {
                bestDist = dist;
                nearest = player;
            }
        }
        return nearest;
    }

    private boolean tryEnterAmbush(ServerLevel level, boolean relocate) {
        BlockPos den = this.findReefDen(level);
        if (den == null) {
            return false;
        }
        if (relocate) {
            this.setPos(den.getX() + 0.5D, den.getY() + 0.05D, den.getZ() + 0.5D);
            this.setDeltaMovement(Vec3.ZERO);
            this.getNavigation().stop();
        }
        this.setTarget(null);
        this.eruptTicks = 0;
        this.setAmbushState(STATE_HIDDEN);
        return true;
    }

    @Nullable
    private BlockPos findReefDen(ServerLevel level) {
        BlockPos origin = this.blockPosition();
        BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int radiusSqr = REEF_SEARCH_RADIUS * REEF_SEARCH_RADIUS;

        for (int dx = -REEF_SEARCH_RADIUS; dx <= REEF_SEARCH_RADIUS; dx++) {
            for (int dz = -REEF_SEARCH_RADIUS; dz <= REEF_SEARCH_RADIUS; dz++) {
                if (dx * dx + dz * dz > radiusSqr) {
                    continue;
                }
                for (int dy = -4; dy <= 4; dy++) {
                    scan.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (!level.hasChunkAt(scan) || !isReefBlock(level.getBlockState(scan))) {
                        continue;
                    }
                    for (Direction direction : DEN_DIRECTIONS) {
                        BlockPos candidate = scan.relative(direction);
                        if (!isWaterSpace(level, candidate)) {
                            continue;
                        }
                        double dist = origin.distSqr(candidate);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = candidate.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    private static boolean isReefBlock(BlockState state) {
        return state.is(BlockTags.CORALS)
                || state.is(BlockTags.WALL_CORALS)
                || state.is(Blocks.PRISMARINE)
                || state.is(Blocks.PRISMARINE_BRICKS)
                || state.is(Blocks.DARK_PRISMARINE)
                || state.is(Blocks.SEA_LANTERN)
                || state.is(Blocks.SEA_PICKLE)
                || state.is(ModBlocks.GLOW_ANEMONE.get())
                || state.is(ModBlocks.CRIMSON_ANEMONE.get())
                || state.is(ModBlocks.RIFT_ANEMONE.get())
                || state.is(ModBlocks.KELP_ANEMONE.get());
    }

    private static boolean isWaterSpace(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER)
                && level.getFluidState(pos.above()).is(FluidTags.WATER)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    private void erupt(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level)
                || this.getAmbushState() != STATE_HIDDEN) {
            return;
        }
        this.setAmbushState(STATE_ERUPTING);
        this.eruptTicks = ERUPT_TICKS;
        this.grappleCooldown = 0;
        this.ambushScanCooldown = ERUPT_TICKS + 30;
        this.setTarget(target);

        Vec3 toTarget = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                .subtract(this.position().add(0.0D, this.getBbHeight() * 0.5D, 0.0D));
        if (toTarget.lengthSqr() > 1.0E-4D) {
            Vec3 dir = toTarget.normalize();
            this.setDeltaMovement(dir.x * 0.7D, dir.y * 0.35D + 0.18D, dir.z * 0.7D);
        }
        this.hurtMarked = true;
        this.hasImpulse = true;

        level.playSound(null, this.blockPosition(), SoundEvents.RAVAGER_ROAR,
                SoundSource.HOSTILE, 0.5F, 0.7F);
        level.playSound(null, this.blockPosition(), SoundEvents.SQUID_SQUIRT,
                SoundSource.HOSTILE, 0.45F, 0.55F);
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.4D, this.getZ(),
                36, 1.2D, 0.6D, 1.2D, 0.2D);
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.5D, this.getZ(),
                24, 1.0D, 0.5D, 1.0D, 0.05D);
        level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 0.4D, this.getZ(),
                18, 0.8D, 0.4D, 0.8D, 0.08D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && this.getAmbushState() == STATE_HIDDEN) {
            if (source.getEntity() instanceof LivingEntity attacker && attacker.isAlive()) {
                this.erupt(attacker);
            } else {
                this.setAmbushState(STATE_HUNTING);
            }
        }
        return super.hurt(source, amount);
    }

    private void tryGrapple(LivingEntity target) {
        if (this.grappleCooldown > 0) {
            return;
        }
        this.grappleCooldown = GRAPPLE_COOLDOWN_TICKS;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, GRAPPLE_SLOW_TICKS, 2), this);
        target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, GRAPPLE_SLOW_TICKS, 1), this);

        Vec3 pull = this.position().subtract(target.position());
        if (pull.lengthSqr() > 1.0E-4D) {
            pull = pull.normalize();
            target.setDeltaMovement(target.getDeltaMovement().add(pull.x * 0.55D, 0.08D, pull.z * 0.55D));
            target.hurtMarked = true;
        }
        if (this.level() instanceof ServerLevel level) {
            level.playSound(null, target.blockPosition(), SoundEvents.SQUID_SQUIRT,
                    SoundSource.HOSTILE, 0.35F, 0.5F);
            level.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getEyeY(), target.getZ(),
                    12, 0.35D, 0.35D, 0.35D, 0.06D);
            level.sendParticles(ParticleTypes.BUBBLE, target.getX(), target.getEyeY(), target.getZ(),
                    8, 0.3D, 0.3D, 0.3D, 0.04D);
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isHiddenInReef()) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(travelVector);
    }

    @Override
    public void baseTick() {
        int air = this.getAirSupply();
        super.baseTick();
        if (this.isAlive() && this.isInWater()) {
            this.setAirSupply(300);
        } else {
            this.setAirSupply(air);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.isHiddenInReef() && this.level().isClientSide && this.random.nextInt(7) == 0) {
            this.level().addParticle(
                    ParticleTypes.FLAME,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.5,
                    this.getY() + 0.85,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.5,
                    0.0, 0.015, 0.0
            );
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.spawnAtLocation(new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + this.random.nextInt(2)));
        this.spawnAtLocation(new ItemStack(Items.GLOW_INK_SAC, 1 + this.random.nextInt(2)));
        float r = this.random.nextFloat();
        if (r < 0.15f) {
            this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_CHARM.get()));
        } else if (r < 0.35f) {
            this.spawnAtLocation(new ItemStack(ModItems.CAPTAINS_LOG.get()));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.isHiddenInReef() || this.isErupting() ? null : SoundEvents.DROWNED_AMBIENT_WATER;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GUARDIAN_DEATH;
    }

    private final class MawGrappleAttackGoal extends MeleeAttackGoal {
        MawGrappleAttackGoal() {
            super(AbyssalMawEntity.this, 1.45D, false);
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (AbyssalMawEntity.this.isHiddenInReef()) {
                return;
            }
            if (this.canPerformAttack(target)) {
                this.resetAttackCooldown();
                this.mob.swing(InteractionHand.MAIN_HAND);
                if (this.mob.doHurtTarget(target)) {
                    AbyssalMawEntity.this.tryGrapple(target);
                }
            }
        }
    }
}
