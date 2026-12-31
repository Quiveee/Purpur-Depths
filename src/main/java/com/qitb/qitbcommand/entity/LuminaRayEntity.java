package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.worldgen.RiftKrakenArenaSavedData;
import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

public class LuminaRayEntity extends WaterAnimal {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));

    private static final double HOSTILE_DETECT_RADIUS = 24.0D;
    private static final double GUIDE_PLAYER_RADIUS = 16.0D;
    private static final double GUIDE_ARRIVAL_RADIUS = 24.0D;
    private static final double GUIDE_SEARCH_RADIUS = 4000.0D;
    private static final int HOSTILE_SCAN_INTERVAL = 10;
    private static final int HOSTILE_GLOW_TICKS = 50;
    private static final int GUIDE_TARGET_REFRESH_TICKS = 100;
    private static final int GUIDE_BIOME_REFRESH_TICKS = 1200;
    private static final double GUIDE_LOCAL_STRUCTURE_RADIUS = 1024.0D;

    private static final int TARGET_NONE = 0;
    private static final int TARGET_BIOME = 1;
    private static final int TARGET_ANCHOR = 2;
    private static final int TARGET_VAULT = 3;

    @Nullable
    private BlockPos guideTarget;
    private int guideTargetType;
    private int guideTargetRefreshCooldown;
    private boolean hostileAlert;

    public LuminaRayEntity(EntityType<? extends WaterAnimal> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.04f, 0.1f, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return WaterAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 1.35)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new PanicGoal(this, 1.6));
        this.goalSelector.addGoal(1, new GuidePlayersGoal());
        this.goalSelector.addGoal(2, new RandomSwimmingGoal(this, 1.0, 20));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            if (this.isInWater() && this.random.nextInt(9) == 0) {
                this.level().addParticle(
                        ParticleTypes.GLOW,
                        this.getX() + (this.random.nextDouble() - 0.5) * 1.4,
                        this.getY() + 0.15 + (this.random.nextDouble() - 0.5) * 0.25,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 1.4,
                        0.0, 0.02, 0.0
                );
            }
        } else if (this.level() instanceof ServerLevel serverLevel && this.isAlive()) {
            this.tickPassiveMechanic(serverLevel);
        }
    }

    private void tickPassiveMechanic(ServerLevel level) {
        if (this.guideTargetRefreshCooldown > 0) {
            this.guideTargetRefreshCooldown--;
        }
        if (this.tickCount % HOSTILE_SCAN_INTERVAL != 0) {
            return;
        }

        List<LivingEntity> hostiles = level.getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(HOSTILE_DETECT_RADIUS),
                e -> e.isAlive()
                        && e instanceof Enemy
                        && e.distanceToSqr(this) <= HOSTILE_DETECT_RADIUS * HOSTILE_DETECT_RADIUS);
        this.hostileAlert = !hostiles.isEmpty();
        if (this.hostileAlert) {
            this.brightenNearbyHostiles(level, hostiles);
            return;
        }

        Player nearby = this.findNearbyGuidablePlayer(level);
        if (nearby == null) {
            return;
        }
        if (this.guideTarget == null || this.guideTargetRefreshCooldown <= 0) {
            this.refreshGuideTarget(level, nearby.blockPosition());
        }
        if (this.guideTarget != null && !this.hasArrived(nearby)) {
            this.emitGuideTrail(level);
        }
    }

    private void brightenNearbyHostiles(ServerLevel level, List<LivingEntity> hostiles) {
        for (LivingEntity hostile : hostiles) {
            hostile.addEffect(new MobEffectInstance(MobEffects.GLOWING, HOSTILE_GLOW_TICKS,
                    0, false, false, false));
            double y = hostile.getY() + hostile.getBbHeight() * 0.5D;
            level.sendParticles(ParticleTypes.GLOW, hostile.getX(), y, hostile.getZ(),
                    5, 0.45D, 0.45D, 0.45D, 0.02D);
            level.sendParticles(ParticleTypes.END_ROD, hostile.getX(), y + 0.25D, hostile.getZ(),
                    2, 0.25D, 0.25D, 0.25D, 0.01D);
        }
        if (this.tickCount % 40 == 0) {
            level.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.NEUTRAL, 0.7F, 1.45F);
        }
    }

    private void refreshGuideTarget(ServerLevel level, BlockPos origin) {
        BlockPos bestPos = null;
        int bestType = TARGET_NONE;
        double bestDist = GUIDE_SEARCH_RADIUS * GUIDE_SEARCH_RADIUS;

        BlockPos vault = RiftVaultSavedData.get(level).findNearest(origin, GUIDE_SEARCH_RADIUS);
        if (vault != null) {
            double dist = origin.distSqr(vault);
            if (dist <= bestDist) {
                bestDist = dist;
                bestPos = vault;
                bestType = TARGET_VAULT;
            }
        }

        BlockPos arena = RiftKrakenArenaSavedData.get(level).findNearest(origin, GUIDE_SEARCH_RADIUS);
        if (arena != null) {
            double dist = origin.distSqr(arena);
            if (dist <= bestDist) {
                bestDist = dist;
                bestPos = arena;
                bestType = TARGET_ANCHOR;
            }
        }

        for (BlockPos pylon : TrenchPylonSavedData.get(level).getAll()) {
            double dist = origin.distSqr(pylon);
            if (dist <= bestDist) {
                bestDist = dist;
                bestPos = pylon;
                bestType = TARGET_ANCHOR;
            }
        }

        // Biome sampling is much heavier than SavedData lookups, so only run it when
        // no recorded anchor/vault is close enough, and cache the result for longer.
        boolean biomeSearchWorthwhile = bestPos == null
                || bestDist > GUIDE_LOCAL_STRUCTURE_RADIUS * GUIDE_LOCAL_STRUCTURE_RADIUS;
        if (biomeSearchWorthwhile && !level.getBiome(origin).is(DESOLATE_RIFTS)) {
            var found = level.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 3200, 96, 64);
            if (found != null) {
                BlockPos biomePos = found.getFirst();
                double dist = origin.distSqr(biomePos);
                if (dist <= bestDist) {
                    bestDist = dist;
                    bestPos = biomePos;
                    bestType = TARGET_BIOME;
                }
            }
        }

        this.guideTarget = bestPos;
        this.guideTargetType = bestType;
        this.guideTargetRefreshCooldown = bestType == TARGET_BIOME
                ? GUIDE_BIOME_REFRESH_TICKS
                : GUIDE_TARGET_REFRESH_TICKS;
    }

    private void emitGuideTrail(ServerLevel level) {
        if (this.guideTarget == null) {
            return;
        }
        Vec3 origin = this.position().add(0.0D, this.getBbHeight() * 0.5D, 0.0D);
        Vec3 direction = Vec3.atCenterOf(this.guideTarget).subtract(origin);
        if (direction.lengthSqr() < 0.04D) {
            return;
        }
        direction = direction.normalize();
        for (int i = 1; i <= 4; i++) {
            Vec3 point = origin.add(direction.scale(1.1D * i));
            level.sendParticles(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                    point.x, point.y, point.z, 1, 0.04D, 0.04D, 0.04D, 0.0D);
        }
        if (this.tickCount % 50 == 0) {
            level.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.NEUTRAL, 0.45F, 1.7F);
        }
    }

    @Nullable
    private Player findNearbyGuidablePlayer(ServerLevel level) {
        Player nearest = null;
        double bestDist = GUIDE_PLAYER_RADIUS * GUIDE_PLAYER_RADIUS;
        for (Player player : level.getEntitiesOfClass(Player.class,
                this.getBoundingBox().inflate(GUIDE_PLAYER_RADIUS),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            double dist = player.distanceToSqr(this);
            if (dist <= bestDist) {
                bestDist = dist;
                nearest = player;
            }
        }
        return nearest;
    }

    private boolean hasArrived(Player player) {
        return this.guideTarget == null
                || player.position().distanceToSqr(Vec3.atCenterOf(this.guideTarget))
                <= GUIDE_ARRIVAL_RADIUS * GUIDE_ARRIVAL_RADIUS;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        this.spawnAtLocation(new ItemStack(Items.PRISMARINE_CRYSTALS, 1 + this.random.nextInt(2)));
        if (this.random.nextFloat() < 0.35f) {
            this.spawnAtLocation(new ItemStack(Items.GLOW_INK_SAC, 1));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.DOLPHIN_AMBIENT_WATER;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.DOLPHIN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DOLPHIN_DEATH;
    }

    public static boolean checkRaySpawnRules(EntityType<LuminaRayEntity> type, LevelAccessor level,
                                             MobSpawnType reason, BlockPos pos, RandomSource random) {
        return WaterAnimal.checkSurfaceWaterAnimalSpawnRules(type, level, reason, pos, random);
    }

    private final class GuidePlayersGoal extends Goal {
        @Nullable
        private Player player;
        private int repathCooldown;

        GuidePlayersGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (hostileAlert || guideTarget == null
                    || !(LuminaRayEntity.this.level() instanceof ServerLevel level)) {
                return false;
            }
            Player nearby = findNearbyGuidablePlayer(level);
            if (nearby == null || hasArrived(nearby)) {
                return false;
            }
            this.player = nearby;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.player != null
                    && this.player.isAlive()
                    && !this.player.isCreative()
                    && !this.player.isSpectator()
                    && !hostileAlert
                    && guideTarget != null
                    && !hasArrived(this.player)
                    && this.player.distanceToSqr(LuminaRayEntity.this)
                    <= GUIDE_PLAYER_RADIUS * GUIDE_PLAYER_RADIUS;
        }

        @Override
        public void start() {
            this.repathCooldown = 0;
        }

        @Override
        public void stop() {
            this.player = null;
            LuminaRayEntity.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.player == null || guideTarget == null) {
                return;
            }
            if (--this.repathCooldown > 0) {
                return;
            }
            this.repathCooldown = 10;

            Vec3 destination = Vec3.atCenterOf(guideTarget);
            Vec3 playerCenter = this.player.position().add(0.0D, this.player.getBbHeight() * 0.5D, 0.0D);
            Vec3 toTarget = destination.subtract(playerCenter);
            if (toTarget.lengthSqr() < 0.01D) {
                return;
            }
            Vec3 direction = toTarget.normalize();
            Vec3 leadPos;
            if (LuminaRayEntity.this.distanceToSqr(this.player) > 14.0D * 14.0D) {
                leadPos = this.player.position().add(0.0D, 0.5D, 0.0D);
            } else {
                double horizontal = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
                double leadDistance = Mth.clamp(horizontal * 0.35D, 2.5D, 5.0D);
                leadPos = this.player.position().add(
                        direction.x * leadDistance,
                        0.5D + direction.y * 1.5D,
                        direction.z * leadDistance
                );
            }
            LuminaRayEntity.this.getNavigation().moveTo(leadPos.x, leadPos.y, leadPos.z, 1.25D);
            LuminaRayEntity.this.getLookControl().setLookAt(
                    destination.x, destination.y, destination.z);
        }
    }
}
