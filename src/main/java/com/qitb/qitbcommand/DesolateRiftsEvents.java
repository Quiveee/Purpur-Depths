package com.qitb.qitbcommand;

import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Server-side companion to {@link com.qitb.qitbcommand.client.DesolateRiftsAtmosphere}.
 * Cycles periodic rift events for players submerged in the desolate_rifts biome.
 */
public final class DesolateRiftsEvents {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));

    private static final int EVENT_INTERVAL_TICKS = 900;
    private static final int EARTHQUAKE_DURATION_TICKS = 120;
    private static final int EARTHQUAKE_STEP_TICKS = 10;
    private static final int VOID_PULSE_COUNT = 7;
    private static final int VOID_PULSE_INTERVAL_TICKS = 20;
    private static final int VOID_PULSE_RINGS_PER_PULSE = 3;
    private static final int VOID_PULSE_RING_STEP_TICKS = 2;
    private static final int VOID_PULSE_RING_EXPAND_TICKS = 30;
    private static final int VOID_PULSE_FADE_EXPAND_TICKS = 46;
    private static final int VOID_PULSE_RING_STAGGER_TICKS = 2;
    private static final int VOID_PULSE_DARKNESS_TICKS = 72;
    private static final int VOID_PULSE_GLOWING_TICKS = 80;
    private static final int VOID_PULSE_TOTAL_TICKS =
            (VOID_PULSE_COUNT - 1) * VOID_PULSE_INTERVAL_TICKS
                    + (VOID_PULSE_RINGS_PER_PULSE - 1) * VOID_PULSE_RING_STAGGER_TICKS
                    + VOID_PULSE_FADE_EXPAND_TICKS + 24;
    private static final int EARTHQUAKE = 0;
    private static final int SWARM_SURGE = 1;
    private static final int VOID_PULSE = 2;
    private static final int EVENTS_PER_CYCLE = 3;

    private static final int FX_CAMERA_SHAKE = 2;
    private static final int FX_TERRAIN_BOLT = 16;

    private static final BlockParticleOption STONE_DEBRIS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
    private static final BlockParticleOption DIRT_DEBRIS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());
    private static final DustParticleOptions QUAKE_DUST =
            new DustParticleOptions(new Vector3f(0.16F, 0.78F, 0.88F), 2.6F);

    public static final String TRIGGER_EARTHQUAKE = "rift_quake";
    public static final String TRIGGER_SWARM_SURGE = "rift_swarm";
    public static final String TRIGGER_VOID_PULSE = "rift_voidpulse";

    private static final Map<UUID, Integer> ACTIVE_MANUAL_EARTHQUAKES = new HashMap<>();
    private static final Map<UUID, VoidPulseState> ACTIVE_VOID_PULSES = new HashMap<>();

    private static final class VoidRing {
        final Vec3 center;
        final int delay;
        final float maxRadius;
        final int expandTicks;
        final boolean fadeOut;

        VoidRing(Vec3 center, int delay, float maxRadius, int expandTicks, boolean fadeOut) {
            this.center = center;
            this.delay = delay;
            this.maxRadius = maxRadius;
            this.expandTicks = expandTicks;
            this.fadeOut = fadeOut;
        }
    }

    private static final class VoidPulseState {
        final List<VoidRing> rings = new ArrayList<>();
        final double baseAngle;
        int elapsed;
        int pulsesStarted;

        VoidPulseState(double baseAngle) {
            this.baseAngle = baseAngle;
        }
    }

    public enum ManualEvent {
        EARTHQUAKE,
        SWARM_SURGE,
        VOID_PULSE
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        Scoreboard scoreboard = event.getServer().getScoreboard();
        ensureObjective(scoreboard, TRIGGER_EARTHQUAKE, "Rift Quake");
        ensureObjective(scoreboard, TRIGGER_SWARM_SURGE, "Rift Swarm Surge");
        ensureObjective(scoreboard, TRIGGER_VOID_PULSE, "Rift Void Pulse");
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Scoreboard scoreboard = player.server.getScoreboard();
        primeTrigger(scoreboard, player, TRIGGER_EARTHQUAKE, "Rift Quake");
        primeTrigger(scoreboard, player, TRIGGER_SWARM_SURGE, "Rift Swarm Surge");
        primeTrigger(scoreboard, player, TRIGGER_VOID_PULSE, "Rift Void Pulse");
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ACTIVE_MANUAL_EARTHQUAKES.remove(player.getUUID());
            ACTIVE_VOID_PULSES.remove(player.getUUID());
        }
    }

    private static Objective ensureObjective(Scoreboard scoreboard, String name, String displayName) {
        Objective existing = scoreboard.getObjective(name);
        if (existing != null) {
            return existing;
        }
        return scoreboard.addObjective(
                name,
                ObjectiveCriteria.TRIGGER,
                Component.literal(displayName),
                ObjectiveCriteria.RenderType.INTEGER,
                true,
                null
        );
    }

    private static void primeTrigger(Scoreboard scoreboard, ServerPlayer player, String name, String displayName) {
        Objective objective = ensureObjective(scoreboard, name, displayName);
        ScoreAccess access = scoreboard.getOrCreatePlayerScore(player, objective);
        if (access.get() != 0) {
            access.set(0);
        }
        access.unlock();
    }

    /**
     * Fires one of the Desolate Rifts events immediately around the given player.
     * Used by the /trigger objectives and the /qitbadmin rift_event command.
     */
    public static boolean triggerManual(ServerPlayer player, ManualEvent event) {
        if (!player.isAlive() || player.isSpectator()) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        switch (event) {
            case EARTHQUAKE -> ACTIVE_MANUAL_EARTHQUAKES.put(player.getUUID(), 0);
            case SWARM_SURGE -> triggerSwarmSurge(level, player);
            case VOID_PULSE -> triggerVoidPulse(level, player);
        }
        return true;
    }

    private static boolean consumeTrigger(Scoreboard scoreboard, ServerPlayer player, String name, String displayName) {
        Objective objective = ensureObjective(scoreboard, name, displayName);
        ScoreAccess access = scoreboard.getOrCreatePlayerScore(player, objective);
        boolean fired = access.get() > 0;
        if (fired) {
            access.set(0);
        }
        if (access.locked()) {
            access.unlock();
        }
        return fired;
    }

    private static void processManualTriggers(ServerPlayer player) {
        Scoreboard scoreboard = player.server.getScoreboard();
        if (consumeTrigger(scoreboard, player, TRIGGER_EARTHQUAKE, "Rift Quake")) {
            ACTIVE_MANUAL_EARTHQUAKES.put(player.getUUID(), 0);
        }
        if (consumeTrigger(scoreboard, player, TRIGGER_SWARM_SURGE, "Rift Swarm Surge")) {
            triggerSwarmSurge(player.serverLevel(), player);
        }
        if (consumeTrigger(scoreboard, player, TRIGGER_VOID_PULSE, "Rift Void Pulse")) {
            triggerVoidPulse(player.serverLevel(), player);
        }
    }

    private static void tickManualEarthquake(ServerPlayer player, ServerLevel level) {
        Integer elapsed = ACTIVE_MANUAL_EARTHQUAKES.get(player.getUUID());
        if (elapsed == null) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.isRemoved()) {
            ACTIVE_MANUAL_EARTHQUAKES.remove(player.getUUID());
            return;
        }
        if (elapsed % EARTHQUAKE_STEP_TICKS == 0) {
            triggerEarthquakeTick(level, player, elapsed);
        }
        int next = elapsed + 1;
        if (next >= EARTHQUAKE_DURATION_TICKS) {
            ACTIVE_MANUAL_EARTHQUAKES.remove(player.getUUID());
        } else {
            ACTIVE_MANUAL_EARTHQUAKES.put(player.getUUID(), next);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player instanceof ServerPlayer serverPlayer)
                || !player.isAlive()
                || player.isSpectator()) {
            return;
        }
        ServerLevel level = serverPlayer.serverLevel();

        processManualTriggers(serverPlayer);
        tickManualEarthquake(serverPlayer, level);
        tickVoidPulse(serverPlayer, level);

        long gameTime = level.getGameTime();
        int cycleTick = (int) (gameTime % EVENT_INTERVAL_TICKS);
        int eventType = (int) ((gameTime / EVENT_INTERVAL_TICKS) % EVENTS_PER_CYCLE);

        if (eventType == EARTHQUAKE) {
            if (cycleTick >= EARTHQUAKE_DURATION_TICKS || cycleTick % 10 != 0) {
                return;
            }
        } else if (cycleTick != 0) {
            return;
        }

        if (!player.isUnderWater()) {
            return;
        }
        if (!level.getBiome(player.blockPosition()).is(DESOLATE_RIFTS)) {
            return;
        }

        switch (eventType) {
            case EARTHQUAKE -> triggerEarthquakeTick(level, player, cycleTick);
            case SWARM_SURGE -> triggerSwarmSurge(level, player);
            case VOID_PULSE -> triggerVoidPulse(level, serverPlayer);
        }
    }

    private static void triggerEarthquakeTick(ServerLevel level, Player player, int cycleTick) {
        RandomSource random = level.random;
        BlockPos center = player.blockPosition();
        double cx = player.getX();
        double cy = player.getY();
        double cz = player.getZ();

        float shake;
        int shakeTicks;
        if (cycleTick == 0) {
            shake = 2.1F;
            shakeTicks = 30;
        } else if (cycleTick >= EARTHQUAKE_DURATION_TICKS - EARTHQUAKE_STEP_TICKS) {
            shake = 0.65F;
            shakeTicks = 20;
        } else {
            shake = 0.95F + random.nextFloat() * 0.85F;
            shakeTicks = 20;
        }
        PacketDistributor.sendToPlayersNear(level, (ServerPlayer) null, cx, cy, cz, 64.0D,
                new CombatFxPayload(FX_CAMERA_SHAKE, cx, cy, cz, 0.0F,
                        0, 0.0F, shake, shakeTicks));

        playEarthquakeRumble(level, center, cycleTick, random);

        int boltCount = cycleTick == 0 ? 6 : 2;
        int pulseIndex = cycleTick / EARTHQUAKE_STEP_TICKS;
        for (int i = 0; i < boltCount; i++) {
            double baseAngle = cycleTick == 0
                    ? Math.PI * 2.0D * i / boltCount + random.nextDouble() * 0.4D
                    : pulseIndex * 2.399963229728653D + i * Math.PI;
            spawnQuakeBolt(level, player, random, baseAngle);
        }
    }

    private static void playEarthquakeRumble(ServerLevel level, BlockPos center,
                                             int cycleTick, RandomSource random) {
        if (cycleTick == 0) {
            // Deep rolling thunder bed, low anchor hum and sub-bass heartbeat.
            level.playSound(null, center, SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.AMBIENT, 1.15F, 0.5F);
            level.playSound(null, center, SoundEvents.RESPAWN_ANCHOR_AMBIENT,
                    SoundSource.AMBIENT, 0.85F, 0.5F);
            level.playSound(null, center, SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.AMBIENT, 0.8F, 0.5F);
            return;
        }
        if (cycleTick % 20 == 0) {
            level.playSound(null, center, SoundEvents.RESPAWN_ANCHOR_AMBIENT,
                    SoundSource.AMBIENT, 0.65F + random.nextFloat() * 0.15F, 0.5F);
            level.playSound(null, center, SoundEvents.WARDEN_STEP,
                    SoundSource.AMBIENT, 0.55F, 0.5F + random.nextFloat() * 0.08F);
            level.playSound(null, center, SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.AMBIENT, 0.5F, 0.55F);
        } else if (cycleTick % 10 == 0) {
            level.playSound(null, center, SoundEvents.WARDEN_STEP,
                    SoundSource.AMBIENT, 0.35F + random.nextFloat() * 0.1F,
                    0.5F + random.nextFloat() * 0.06F);
        }
    }

    private static void spawnQuakeBolt(ServerLevel level, Player player, RandomSource random,
                                       @Nullable Double fixedAngle) {
        BlockPos pos = findSpreadTerrainPos(level, player, 18.0D, 64.0D, fixedAngle);
        if (pos == null) {
            return;
        }
        float thickness = 1.1F + random.nextFloat() * 0.9F;
        float height = 28.0F + random.nextFloat() * 22.0F;
        int duration = 22 + random.nextInt(8);
        int color = random.nextInt(3) == 0 ? 0x6A22CC : 0x0FA8B8;
        double bx = pos.getX() + 0.5D;
        double by = pos.getY();
        double bz = pos.getZ() + 0.5D;

        PacketDistributor.sendToPlayersNear(level, (ServerPlayer) null, bx, by, bz, 96.0D,
                new CombatFxPayload(FX_TERRAIN_BOLT, bx, by, bz, 0.0F,
                        color, thickness, height, duration));

        sendParticleToNearby(level, bx, by + 0.1D, bz, 96.0D,
                QUAKE_DUST, 14, 1.0D, 0.35D, 1.0D, 0.04D);
        sendParticleToNearby(level, bx, by + 0.1D, bz, 96.0D,
                random.nextBoolean() ? STONE_DEBRIS : DIRT_DEBRIS, 10, 0.6D, 0.3D, 0.6D, 0.45D);
        sendParticleToNearby(level, bx, by + 0.3D, bz, 96.0D,
                ParticleTypes.WHITE_ASH, 10, 0.8D, 0.35D, 0.8D, 0.02D);
        sendParticleToNearby(level, bx, by + 0.4D, bz, 96.0D,
                ParticleTypes.LARGE_SMOKE, 6, 0.6D, 0.4D, 0.6D, 0.02D);
    }

    /**
     * Picks a point in the player's current biome around them, clamped to loaded terrain.
     * The returned Y is the first air block above the terrain surface at that column.
     */
    @Nullable
    private static BlockPos findSpreadTerrainPos(ServerLevel level, Player player,
                                                 double minRadius, double maxRadius,
                                                 @Nullable Double fixedAngle) {
        RandomSource random = level.random;
        Holder<Biome> originBiome = level.getBiome(player.blockPosition());
        BlockPos pos = tryFindSpreadTerrainPos(level, player, minRadius, maxRadius,
                fixedAngle, originBiome, random);
        if (pos != null) {
            return pos;
        }
        return tryFindSpreadTerrainPos(level, player, minRadius, maxRadius,
                fixedAngle, null, random);
    }

    @Nullable
    private static BlockPos tryFindSpreadTerrainPos(ServerLevel level, Player player,
                                                    double minRadius, double maxRadius,
                                                    @Nullable Double fixedAngle,
                                                    @Nullable Holder<Biome> requiredBiome,
                                                    RandomSource random) {
        double minSq = minRadius * minRadius;
        double maxSq = maxRadius * maxRadius;
        int probeY = player.blockPosition().getY();
        for (int attempt = 0; attempt < 48; attempt++) {
            double angle = fixedAngle != null
                    ? fixedAngle + (random.nextDouble() - 0.5D) * 0.30D
                    : random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(minSq + random.nextDouble() * (maxSq - minSq));
            int x = Mth.floor(player.getX() + Math.cos(angle) * radius);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * radius);
            if (!level.hasChunkAt(new BlockPos(x, probeY, z))) {
                continue;
            }
            // Level#getHeight returns the top solid block's Y, so +1 is the first air block above terrain.
            int surfaceY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) + 1;
            if (surfaceY <= level.getMinBuildHeight() || surfaceY >= level.getMaxBuildHeight()) {
                continue;
            }
            BlockPos groundPos = new BlockPos(x, surfaceY, z);
            if (requiredBiome != null && !level.getBiome(groundPos).is(requiredBiome)) {
                continue;
            }
            return groundPos;
        }
        return null;
    }

    private static <T extends ParticleOptions> void sendParticleToNearby(ServerLevel level,
            double x, double y, double z, double radius, T particle,
            int count, double dx, double dy, double dz, double speed) {
        double radiusSq = radius * radius;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(x, y, z) <= radiusSq) {
                level.sendParticles(viewer, particle, true, x, y, z,
                        count, dx, dy, dz, speed);
            }
        }
    }

    private static void triggerSwarmSurge(ServerLevel level, Player player) {
        BlockPos center = player.blockPosition();
        level.playSound(null, center, SoundEvents.GUARDIAN_AMBIENT,
                SoundSource.HOSTILE, 0.55F, 0.65F);
        level.playSound(null, center, SoundEvents.SQUID_SQUIRT,
                SoundSource.AMBIENT, 0.45F, 0.6F);

        for (int i = 0; i < 24; i++) {
            double angle = (Math.PI * 2.0D / 24.0D) * i;
            double x = player.getX() + Math.cos(angle) * 5.0D;
            double y = player.getY() + 0.5D + Math.sin(angle * 2.0D) * 0.5D;
            double z = player.getZ() + Math.sin(angle) * 5.0D;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 2, 0.15D, 0.25D, 0.15D, 0.02D);
            level.sendParticles(ParticleTypes.BUBBLE, x, y, z, 2, 0.15D, 0.25D, 0.15D, 0.02D);
        }

        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(24.0D),
                e -> e.isAlive() && e instanceof Enemy && e.isInWater());
        for (LivingEntity mob : nearby) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 0, false, false, false));
        }

        int existingPiranhas = level.getEntitiesOfClass(RiftPiranhaEntity.class,
                player.getBoundingBox().inflate(24.0D),
                e -> e.isAlive()).size();
        int spawnCount = Math.max(0, 6 - existingPiranhas);
        for (int i = 0; i < spawnCount; i++) {
            BlockPos spawnPos = findWaterSpawnPos(level, player);
            if (spawnPos == null) {
                break;
            }
            RiftPiranhaEntity piranha = ModEntities.RIFT_PIRANHA.get().spawn(level, spawnPos, MobSpawnType.EVENT);
            if (piranha != null) {
                piranha.setTarget(player);
                piranha.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 0, false, false, false));
            }
        }
    }

    private static void triggerVoidPulse(ServerLevel level, ServerPlayer player) {
        double baseAngle = level.random.nextDouble() * Math.PI * 2.0D;
        ACTIVE_VOID_PULSES.put(player.getUUID(), new VoidPulseState(baseAngle));
    }

    private static void tickVoidPulse(ServerPlayer player, ServerLevel level) {
        VoidPulseState state = ACTIVE_VOID_PULSES.get(player.getUUID());
        if (state == null) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.isRemoved()) {
            ACTIVE_VOID_PULSES.remove(player.getUUID());
            return;
        }
        if (state.pulsesStarted < VOID_PULSE_COUNT
                && state.elapsed >= state.pulsesStarted * VOID_PULSE_INTERVAL_TICKS) {
            int pulseIndex = state.pulsesStarted++;
            List<VoidRing> wave = spawnVoidPulseWave(level, player, state, pulseIndex);
            state.rings.addAll(wave);
            applyVoidPulseEffects(level, player, wave);
        }
        for (int i = state.rings.size() - 1; i >= 0; i--) {
            VoidRing ring = state.rings.get(i);
            int local = state.elapsed - ring.delay;
            if (local < 0) {
                continue;
            }
            if (local > ring.expandTicks) {
                state.rings.remove(i);
                continue;
            }
            if (local == 0) {
                playVoidRingSound(level, ring.center, level.random);
            }
            if (local % VOID_PULSE_RING_STEP_TICKS == 0) {
                emitVoidRing(level, ring, local);
            }
        }
        state.elapsed++;
        if (state.elapsed > VOID_PULSE_TOTAL_TICKS) {
            ACTIVE_VOID_PULSES.remove(player.getUUID());
        }
    }

    private static List<VoidRing> spawnVoidPulseWave(ServerLevel level, ServerPlayer player,
                                                     VoidPulseState state, int pulseIndex) {
        List<VoidRing> wave = new ArrayList<>(VOID_PULSE_RINGS_PER_PULSE);
        boolean lastPulse = pulseIndex == VOID_PULSE_COUNT - 1;
        int expandTicks = lastPulse ? VOID_PULSE_FADE_EXPAND_TICKS : VOID_PULSE_RING_EXPAND_TICKS;
        double pulseBaseAngle = state.baseAngle + pulseIndex * 2.399963229728653D;
        for (int i = 0; i < VOID_PULSE_RINGS_PER_PULSE; i++) {
            double angle = pulseBaseAngle + Math.PI * 2.0D * i / VOID_PULSE_RINGS_PER_PULSE;
            BlockPos pos = findSpreadTerrainPos(level, player, 16.0D, 60.0D, angle);
            if (pos == null) {
                continue;
            }
            float ringRadius = 7.5F + level.random.nextFloat() * 6.0F;
            if (lastPulse) {
                ringRadius *= 1.15F;
            }
            Vec3 center = new Vec3(pos.getX() + 0.5D, pos.getY() + 1.8D, pos.getZ() + 0.5D);
            int delay = state.elapsed + i * VOID_PULSE_RING_STAGGER_TICKS;
            wave.add(new VoidRing(center, delay, ringRadius, expandTicks, lastPulse));
        }
        return wave;
    }

    private static void applyVoidPulseEffects(ServerLevel level, ServerPlayer origin, List<VoidRing> wave) {
        Holder<Biome> originBiome = level.getBiome(origin.blockPosition());
        double effectRadius = 64.0D;
        double effectRadiusSq = effectRadius * effectRadius;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            if (player.distanceToSqr(origin) > effectRadiusSq) {
                continue;
            }
            if (!level.getBiome(player.blockPosition()).is(originBiome)) {
                continue;
            }
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS,
                    VOID_PULSE_DARKNESS_TICKS, 0, false, false, false));
        }

        Set<LivingEntity> hostiles = new HashSet<>();
        for (LivingEntity hostile : level.getEntitiesOfClass(LivingEntity.class,
                origin.getBoundingBox().inflate(effectRadius),
                e -> e.isAlive() && e instanceof Enemy)) {
            if (level.getBiome(hostile.blockPosition()).is(originBiome)) {
                hostiles.add(hostile);
            }
        }
        for (VoidRing ring : wave) {
            AABB ringBox = new AABB(ring.center, ring.center).inflate(ring.maxRadius + 6.0D);
            for (LivingEntity hostile : level.getEntitiesOfClass(LivingEntity.class,
                    ringBox, e -> e.isAlive() && e instanceof Enemy)) {
                if (level.getBiome(hostile.blockPosition()).is(originBiome)) {
                    hostiles.add(hostile);
                }
            }
        }
        for (LivingEntity hostile : hostiles) {
            hostile.addEffect(new MobEffectInstance(MobEffects.GLOWING,
                    VOID_PULSE_GLOWING_TICKS, 0, false, false, false));
        }
    }

    private static void playVoidRingSound(ServerLevel level, Vec3 center, RandomSource random) {
        float pitch = 0.34F + random.nextFloat() * 0.10F;
        level.playSound(null, center.x, center.y, center.z, SoundEvents.RESPAWN_ANCHOR_CHARGE,
                SoundSource.AMBIENT, 4.4F, pitch);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.AMBIENT, 3.8F, pitch + 0.05F);
        if (random.nextInt(3) == 0) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                    SoundSource.AMBIENT, 3.0F, pitch);
        }
    }

    private static void emitVoidRing(ServerLevel level, VoidRing ring, int localTicks) {
        float progress = Mth.clamp((float) localTicks / Math.max(1, ring.expandTicks), 0.0F, 1.0F);
        float eased = 1.0F - (1.0F - progress) * (1.0F - progress);
        double radius = 0.6D + eased * ring.maxRadius;
        int step = localTicks / VOID_PULSE_RING_STEP_TICKS;
        int points = ring.fadeOut
                ? Math.max(8, Math.round(28.0F * (1.0F - progress * 0.72F)))
                : 28;
        int portalStep = ring.fadeOut ? 6 : 4;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + step * 0.10D;
            double px = ring.center.x + Math.cos(angle) * radius;
            double pz = ring.center.z + Math.sin(angle) * radius;
            double py = ring.center.y + Math.sin(angle * 2.0D + step * 0.5D) * 0.18D;
            boolean endRod = ((i + step) & 1) == 0;
            sendParticleToNearby(level, px, py, pz, 80.0D,
                    endRod ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
                    1, 0.02D, 0.02D, 0.02D, 0.0D);
            if (i % portalStep == 0) {
                sendParticleToNearby(level, px, py, pz, 80.0D,
                        ParticleTypes.PORTAL, 1, 0.05D, 0.05D, 0.05D, 0.0D);
            }
        }
    }

    @Nullable
    private static BlockPos findWaterSpawnPos(ServerLevel level, Player player) {
        RandomSource random = level.random;
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = 6.0D + random.nextDouble() * 6.0D;
            int x = Mth.floor(player.getX() + Math.cos(angle) * radius);
            int y = Mth.floor(player.getY() + (random.nextDouble() - 0.5D) * 5.0D);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * radius);
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            if (level.getFluidState(pos).is(FluidTags.WATER)
                    && level.getFluidState(pos.above()).is(FluidTags.WATER)
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private DesolateRiftsEvents() {}
}
