package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class OceanSalvageSpawner {
    private static final Random RNG = new Random();
    private static final List<BlockPos> RECENT_CRATES = new ArrayList<>();
    private static final List<BlockPos> RECENT_RELAYS = new ArrayList<>();
    private static final List<BlockPos> SEEDED_WRECKS = new ArrayList<>();
    private static final List<BlockPos> RECENT_VENTS = new ArrayList<>();
    private static final List<BlockPos> RECENT_OUTCROPS = new ArrayList<>();
    private static final List<BlockPos> RECENT_GEYSERS = new ArrayList<>();
    private static final List<BlockPos> RECENT_ANEMONES = new ArrayList<>();
    private static int ticks = 0;

    private static final DustColorTransitionOptions RELAY_PULSE =
            new DustColorTransitionOptions(new Vector3f(0.18f, 0.92f, 1.0f), new Vector3f(0.05f, 0.35f, 0.72f), 1.4f);
    private static final DustColorTransitionOptions CRATE_GLINT =
            new DustColorTransitionOptions(new Vector3f(0.32f, 0.85f, 0.78f), new Vector3f(0.08f, 0.42f, 0.48f), 1.0f);

    public static List<BlockPos> getCrates() { return RECENT_CRATES; }
    public static List<BlockPos> getRelays() { return RECENT_RELAYS; }

    public static void trackCrate(BlockPos pos) { track(RECENT_CRATES, pos, 128); }
    public static void trackRelay(BlockPos pos) { track(RECENT_RELAYS, pos, 64); }
    public static void trackVent(BlockPos pos) { track(RECENT_VENTS, pos, 36); }
    public static void trackOutcrop(BlockPos pos) { track(RECENT_OUTCROPS, pos, 128); }
    public static void trackAnemone(BlockPos pos) { track(RECENT_ANEMONES, pos, 160); }
    public static void trackGeyser(BlockPos pos) { track(RECENT_GEYSERS, pos, 64); }

    private static void track(List<BlockPos> tracker, BlockPos pos, int cap) {
        if (tracker.contains(pos)) return;
        tracker.add(pos);
        if (tracker.size() > cap) tracker.remove(0);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ticks++;
        ServerLevel level = event.getServer().overworld();

        if (ticks % 16 == 0) {
            RECENT_CRATES.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.SALVAGE_CRATE.get()));
            RECENT_RELAYS.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.SUNKEN_RELAY.get()));
            RECENT_VENTS.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.HYDRO_VENT.get()));
            RECENT_GEYSERS.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.OXYGEN_GEYSER.get()));
            RECENT_OUTCROPS.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.MINERAL_OUTCROP.get()));
            RECENT_ANEMONES.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.GLOW_ANEMONE.get()));
            for (BlockPos p : RECENT_GEYSERS) {
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 4, 0.15, 0.5, 0.15, 0.08);
                level.sendParticles(ParticleTypes.GLOW, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 1, 0.15, 0.3, 0.15, 0.02);
            }
            for (BlockPos p : RECENT_VENTS) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.12, 0.4, 0.12, 0.03);
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 3, 0.2, 0.3, 0.2, 0.05);
                level.sendParticles(ParticleTypes.FLAME, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 1, 0.15, 0.05, 0.15, 0.0);
            }

            for (BlockPos p : RECENT_CRATES) {
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                        p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 2, 0.2, 0.25, 0.2, 0.04);
                level.sendParticles(CRATE_GLINT,
                        p.getX() + 0.5, p.getY() + 1.15, p.getZ() + 0.5, 1, 0.22, 0.15, 0.22, 0.0);
            }
            for (BlockPos p : RECENT_RELAYS) {
                level.sendParticles(RELAY_PULSE,
                        p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 3, 0.35, 0.45, 0.35, 0.0);
                level.sendParticles(ParticleTypes.END_ROD,
                        p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 1, 0.1, 0.3, 0.1, 0.01);
            }
        }

        // Common sunken crates on the OCEAN FLOOR (every 5s in ANY ocean)
        if (ticks % 100 == 0) {
            for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
                if (sp.serverLevel() != level) continue;
                if (RNG.nextFloat() <= 0.80f) {
                    trySpawnCrateNear(level, sp.blockPosition(), 22, 80, 50.0);
                    trySpawnSeabedBlock(level, sp.blockPosition(), 16, 65, 24.0, RECENT_OUTCROPS, ModBlocks.MINERAL_OUTCROP.get(), 60, 128);
                    trySpawnSeabedBlock(level, sp.blockPosition(), 30, 110, 90.0, RECENT_VENTS, ModBlocks.HYDRO_VENT.get(), 46, 36);
                    trySpawnSeabedBlock(level, sp.blockPosition(), 18, 70, 48.0, RECENT_GEYSERS, ModBlocks.OXYGEN_GEYSER.get(), 56, 64);
                    trySpawnSeabedBlock(level, sp.blockPosition(), 14, 58, 14.0, RECENT_ANEMONES, ModBlocks.GLOW_ANEMONE.get(), 60, 160);
                }
            }
        }

        // Shipwreck bonus clusters (every 10s check nearby vanilla shipwrecks)
        if (ticks % 200 == 0) {
            for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
                if (sp.serverLevel() != level) continue;
                var biome = level.getBiome(sp.blockPosition());
                if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_DEEP_OCEAN)) continue;

                BlockPos wreck = level.findNearestMapStructure(StructureTags.SHIPWRECK, sp.blockPosition(), 6, false);
                if (wreck == null || !wreck.closerThan(sp.blockPosition(), 96.0)) continue;
                if (!isFarEnough(wreck, SEEDED_WRECKS, 40.0)) continue;

                SEEDED_WRECKS.add(wreck);
                if (SEEDED_WRECKS.size() > 64) SEEDED_WRECKS.remove(0);

                // Spawn 2-3 sunken crates right around the shipwreck floor
                int count = 2 + RNG.nextInt(2);
                for (int i = 0; i < count; i++) {
                    trySpawnCrateNear(level, wreck, 3, 18, 5.0);
                }
            }
        }

        // Rare Sunken Relays (every 15s: 22% cold/frozen ocean, 5% regular ocean)
        if (ticks % 300 == 0) {
            for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
                if (sp.serverLevel() != level) continue;

                int ox = RNG.nextInt(200) - 100;
                int oz = RNG.nextInt(200) - 100;
                if (Math.hypot(ox, oz) < 40) continue;

                int tx = sp.blockPosition().getX() + ox;
                int tz = sp.blockPosition().getZ() + oz;
                BlockPos testBiome = new BlockPos(tx, 62, tz);
                if (!level.isLoaded(testBiome)) continue;
                var biome = level.getBiome(testBiome);
                boolean isOcean = biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN);
                if (!isOcean) continue;

                boolean isCold = biome.is(Biomes.COLD_OCEAN) || biome.is(Biomes.DEEP_COLD_OCEAN)
                        || biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN);
                float chance = isCold ? 0.22f : 0.05f;
                if (RNG.nextFloat() > chance) continue;
                if (!isFarEnough(testBiome, RECENT_RELAYS, 320.0)) continue;

                int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, tx, tz);
                if (floorY <= 52) {
                    BlockPos relayPos = new BlockPos(tx, floorY, tz);
                    if (level.getBlockState(relayPos).is(Blocks.WATER)) {
                        level.setBlockAndUpdate(relayPos, ModBlocks.SUNKEN_RELAY.get().defaultBlockState());
                        track(RECENT_RELAYS, relayPos, 48);
                    }
                }
            }
        }
    }

    private static void trySpawnCrateNear(ServerLevel level, BlockPos center, int minR, int maxR, double minSpacing) {
        for (int attempt = 0; attempt < 5; attempt++) {
            int ox = RNG.nextInt(maxR * 2) - maxR;
            int oz = RNG.nextInt(maxR * 2) - maxR;
            double d = Math.hypot(ox, oz);
            if (d < minR || d > maxR) continue;

            int tx = center.getX() + ox;
            int tz = center.getZ() + oz;
            BlockPos testBiome = new BlockPos(tx, 62, tz);
            if (!level.isLoaded(testBiome)) continue;
            var biome = level.getBiome(testBiome);
            if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_DEEP_OCEAN)) continue;
            if (!isFarEnough(testBiome, RECENT_CRATES, minSpacing)) continue;

            int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, tx, tz);
            BlockPos cratePos = new BlockPos(tx, floorY, tz);
            if (level.getBlockState(cratePos).is(Blocks.WATER)) {
                level.setBlockAndUpdate(cratePos, ModBlocks.SALVAGE_CRATE.get().defaultBlockState());
                track(RECENT_CRATES, cratePos, 128);
                return;
            }
        }
    }

    private static void trySpawnSeabedBlock(ServerLevel level, BlockPos center, int minR, int maxR, double minSpacing,
                                            List<BlockPos> tracker, net.minecraft.world.level.block.Block block, int maxFloorY, int cap) {
        int ox = RNG.nextInt(maxR * 2) - maxR;
        int oz = RNG.nextInt(maxR * 2) - maxR;
        double d = Math.hypot(ox, oz);
        if (d < minR || d > maxR) return;
        int tx = center.getX() + ox;
        int tz = center.getZ() + oz;
        BlockPos test = new BlockPos(tx, 62, tz);
        if (!level.isLoaded(test)) return;
        var biome = level.getBiome(test);
        if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_DEEP_OCEAN)) return;
        if (!isFarEnough(test, tracker, minSpacing)) return;
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, tx, tz);
        if (floorY > maxFloorY) return;
        BlockPos pos = new BlockPos(tx, floorY, tz);
        if (level.getBlockState(pos).is(Blocks.WATER)) {
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            track(tracker, pos, cap);
        }
    }

    private static boolean isFarEnough(BlockPos test, List<BlockPos> list, double minDist) {
        for (BlockPos p : list) {
            if (p.closerThan(test, minDist)) return false;
        }
        return true;
    }
}
