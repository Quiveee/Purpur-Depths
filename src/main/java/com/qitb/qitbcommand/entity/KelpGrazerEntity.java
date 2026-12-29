package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;

import java.util.EnumSet;

public class KelpGrazerEntity extends WaterAnimal {
    private static final EntityDataAccessor<Boolean> DATA_GRAZED =
            SynchedEntityData.defineId(KelpGrazerEntity.class, EntityDataSerializers.BOOLEAN);

    private int grazeCooldown = 200;

    public KelpGrazerEntity(EntityType<? extends WaterAnimal> entityType, Level level) {
        super(entityType, level);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.02F, 0.1F, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return WaterAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 18.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.85D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    public static boolean checkKelpGrazerSpawnRules(
            EntityType<KelpGrazerEntity> type,
            LevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random
    ) {
        if (pos.getY() > level.getSeaLevel() - 1
                || !level.getFluidState(pos).is(FluidTags.WATER)
                || !level.getFluidState(pos.above()).is(FluidTags.WATER)) {
            return false;
        }
        return isNearKelpOrAnemone(level, pos);
    }

    private static boolean isNearKelpOrAnemone(LevelAccessor level, BlockPos origin) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        var anemone = ModBlocks.KELP_ANEMONE.get();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();

        for (int dx = -6; dx <= 6; dx += 2) {
            for (int dz = -6; dz <= 6; dz += 2) {
                for (int dy = -3; dy <= 3; dy++) {
                    cursor.set(ox + dx, oy + dy, oz + dz);
                    var state = level.getBlockState(cursor);
                    if (state.is(anemone) || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GRAZED, false);
    }

    public boolean isGrazed() {
        return this.entityData.get(DATA_GRAZED);
    }

    public void setGrazed(boolean grazed) {
        this.entityData.set(DATA_GRAZED, grazed);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Grazed", this.isGrazed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setGrazed(tag.getBoolean("Grazed"));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new PanicGoal(this, 1.35D));
        this.goalSelector.addGoal(1, new TemptGoal(this, 1.15D, stack -> stack.is(ModItems.EMERALD_PETALS.get()), false));
        this.goalSelector.addGoal(2, new GrazeKelpAnemoneGoal(this));
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 1.0D, 40));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.grazeCooldown > 0) {
            this.grazeCooldown--;
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.COD_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.COD_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COD_DEATH;
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.FISH_SWIM;
    }

    private static class GrazeKelpAnemoneGoal extends Goal {
        private final KelpGrazerEntity grazer;
        private BlockPos targetAnemone;
        private int eatTicks;

        GrazeKelpAnemoneGoal(KelpGrazerEntity grazer) {
            this.grazer = grazer;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (grazer.isGrazed() || grazer.grazeCooldown > 0) {
                return false;
            }
            grazer.grazeCooldown = 400;
            BlockPos origin = grazer.blockPosition();
            BlockPos closest = null;
            double bestDistSq = Double.MAX_VALUE;
            var anemoneBlock = ModBlocks.KELP_ANEMONE.get();

            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -10; dz <= 10; dz++) {
                    for (int dy = -4; dy <= 4; dy++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (grazer.level().getBlockState(pos).is(anemoneBlock)) {
                            double distSq = origin.distSqr(pos);
                            if (distSq < bestDistSq) {
                                bestDistSq = distSq;
                                closest = pos.immutable();
                            }
                        }
                    }
                }
            }
            if (closest != null) {
                this.targetAnemone = closest;
                this.eatTicks = 0;
                return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return targetAnemone != null
                    && !grazer.isGrazed()
                    && grazer.level().getBlockState(targetAnemone).is(ModBlocks.KELP_ANEMONE.get())
                    && eatTicks < 60;
        }

        @Override
        public void start() {
            if (targetAnemone != null) {
                grazer.getNavigation().moveTo(
                        targetAnemone.getX() + 0.5D,
                        targetAnemone.getY() + 0.4D,
                        targetAnemone.getZ() + 0.5D,
                        1.05D
                );
            }
        }

        @Override
        public void tick() {
            if (targetAnemone == null) {
                return;
            }
            double distSq = grazer.distanceToSqr(
                    targetAnemone.getX() + 0.5D,
                    targetAnemone.getY() + 0.4D,
                    targetAnemone.getZ() + 0.5D
            );
            grazer.getLookControl().setLookAt(
                    targetAnemone.getX() + 0.5D,
                    targetAnemone.getY() + 0.4D,
                    targetAnemone.getZ() + 0.5D
            );
            if (distSq <= 4.0D) {
                eatTicks++;
                if (grazer.level() instanceof ServerLevel serverLevel && eatTicks % 10 == 0) {
                    serverLevel.sendParticles(
                            ParticleTypes.BUBBLE,
                            targetAnemone.getX() + 0.5D,
                            targetAnemone.getY() + 0.55D,
                            targetAnemone.getZ() + 0.5D,
                            3,
                            0.18D,
                            0.18D,
                            0.18D,
                            0.02D
                    );
                }
                if (eatTicks >= 40) {
                    grazer.setGrazed(true);
                    grazer.playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.7F, 1.15F);
                    if (grazer.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                ParticleTypes.HAPPY_VILLAGER,
                                grazer.getX(),
                                grazer.getY() + 0.35D,
                                grazer.getZ(),
                                5,
                                0.25D,
                                0.2D,
                                0.25D,
                                0.02D
                        );
                    }
                    stop();
                }
            }
        }

        @Override
        public void stop() {
            this.targetAnemone = null;
            this.eatTicks = 0;
        }
    }
}
