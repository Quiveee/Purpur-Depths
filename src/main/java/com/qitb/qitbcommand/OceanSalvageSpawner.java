package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class OceanSalvageSpawner {
    private static final Random RNG = new Random();
    private static final List<BlockPos> RECENT_CRATES = new ArrayList<>();
    private static final List<BlockPos> RECENT_RELAYS = new ArrayList<>();
    private static int ticks = 0;

    public static List<BlockPos> getCrates() { return RECENT_CRATES; }
    public static List<BlockPos> getRelays() { return RECENT_RELAYS; }

    public static void trackCrate(BlockPos pos) { RECENT_CRATES.add(pos); }
    public static void trackRelay(BlockPos pos) { RECENT_RELAYS.add(pos); }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ticks++;
        ServerLevel level = event.getServer().overworld();

        if (ticks % 20 == 0) {
            RECENT_CRATES.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.SALVAGE_CRATE.get()));
            RECENT_RELAYS.removeIf(p -> !level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.SUNKEN_RELAY.get()));

            for (BlockPos p : RECENT_CRATES) {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.08, 0.2, 0.08, 0.01);
            }
            for (BlockPos p : RECENT_RELAYS) {
                level.sendParticles(ParticleTypes.GLOW,
                        p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 2, 0.2, 0.4, 0.2, 0.02);
            }
        }

        if (ticks % 360 != 0) return;

        for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
            if (sp.serverLevel() != level) continue;

            int ox = RNG.nextInt(140) - 70;
            int oz = RNG.nextInt(140) - 70;
            if (Math.hypot(ox, oz) < 28) continue;

            int tx = sp.blockPosition().getX() + ox;
            int tz = sp.blockPosition().getZ() + oz;
            BlockPos testBiome = new BlockPos(tx, 62, tz);
            if (!level.isLoaded(testBiome)) continue;
            if (!level.getBiome(testBiome).is(BiomeTags.IS_DEEP_OCEAN)) continue;

            // Floating Salvage Sea Crate (35% chance per cycle)
            if (RNG.nextFloat() <= 0.35f && isFarEnough(testBiome, RECENT_CRATES, 180.0)) {
                int surfY = level.getHeight(Heightmap.Types.WORLD_SURFACE, tx, tz);
                BlockPos waterPos = new BlockPos(tx, surfY - 1, tz);
                BlockPos cratePos = new BlockPos(tx, surfY, tz);
                if (level.getBlockState(waterPos).is(Blocks.WATER) && level.getBlockState(cratePos).isAir()) {
                    level.setBlockAndUpdate(cratePos, ModBlocks.SALVAGE_CRATE.get().defaultBlockState());
                    RECENT_CRATES.add(cratePos);
                    if (RECENT_CRATES.size() > 64) RECENT_CRATES.remove(0);
                }
            }

            // Rare Sunken Relay on the deep ocean floor (10% chance per cycle)
            if (RNG.nextFloat() <= 0.10f && isFarEnough(testBiome, RECENT_RELAYS, 400.0)) {
                int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, tx, tz);
                if (floorY <= 48) {
                    BlockPos relayPos = new BlockPos(tx, floorY, tz);
                    if (level.getBlockState(relayPos).is(Blocks.WATER)) {
                        level.setBlockAndUpdate(relayPos, ModBlocks.SUNKEN_RELAY.get().defaultBlockState());
                        RECENT_RELAYS.add(relayPos);
                        if (RECENT_RELAYS.size() > 32) RECENT_RELAYS.remove(0);
                    }
                }
            }
        }
    }

    private static boolean isFarEnough(BlockPos test, List<BlockPos> list, double minDist) {
        for (BlockPos p : list) {
            if (p.closerThan(test, minDist)) return false;
        }
        return true;
    }
}
