package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates continuous sulfur-yellow ichrine rivers across Krath using a deterministic
 * world-coordinate ridged-noise field (no chunk-local randomness), so rivers span
 * seamlessly across thousands of chunks without chunk-border breaks.
 *
 * Inside the river channel (abs(ridgedNoise(worldX, worldZ)) < width), a 5–10 block deep
 * trench is carved below a fixed river water-level (RIVER_Y = 34) with smooth sloped
 * trenchite banks. Only blocks <= RIVER_Y inside the carved channel are filled with flat, level
 * ichrine source blocks; silt_crust lines strictly the narrow shoreline rim around RIVER_Y.
 */
public class IchrineRiverFeature extends Feature<NoneFeatureConfiguration> {
    private static final int BLOCK_FLAGS = 2;
    private static final int SCAN_TOP_Y = 82;
    private static final int MIN_FLOOR_Y = 6;
    private static final int RIVER_Y = 34;
    private static final int RIVER_SEED_SALT = 0x3C71B9;

    // World-coordinate noise scales (in inverse blocks)
    private static final double BASE_SCALE = 1.0 / 260.0;
    private static final double WARP_SCALE = 1.0 / 140.0;
    private static final double WARP_AMP = 42.0;
    private static final double WIDTH_SCALE = 1.0 / 180.0;

    // Ridged threshold half-widths
    private static final double MIN_CHANNEL_HALF_WIDTH = 0.016;
    private static final double WIDTH_VARIATION = 0.012;
    private static final double BANK_EXTRA_WIDTH = 0.032;

    public IchrineRiverFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        int baseX = (origin.getX() >> 4) << 4;
        int baseZ = (origin.getZ() >> 4) << 4;

        long worldSeed = level.getSeed();
        int seed = (int) (worldSeed ^ (worldSeed >>> 32)) ^ RIVER_SEED_SALT;

        Block trenchiteBlock = ModBlocks.TRENCHITE.get();
        Block riftStoneBlock = ModBlocks.RIFT_STONE.get();
        Block siltCrustBlock = ModBlocks.SILT_CRUST.get();
        Block ichrineBlock = ModBlocks.ICHRINE.get();

        BlockState trenchiteState = trenchiteBlock.defaultBlockState();
        BlockState siltCrustState = siltCrustBlock.defaultBlockState();
        BlockState ichrineState = ichrineBlock.defaultBlockState();
        BlockState waterState = Blocks.WATER.defaultBlockState();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placedAny = false;

        for (int lx = 0; lx < 16; lx++) {
            int wx = baseX + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = baseZ + lz;

                double widthVar = valueNoise(wx * WIDTH_SCALE, wz * WIDTH_SCALE, seed + 503) * 0.5 + 0.5;
                double channelWidth = MIN_CHANNEL_HALF_WIDTH + widthVar * WIDTH_VARIATION;
                double bankWidth = channelWidth + BANK_EXTRA_WIDTH;

                double dist = Math.abs(ridgedNoise(wx, wz, seed));
                if (dist >= bankWidth) {
                    continue;
                }

                int surfaceY = findSeabedY(level, pos, wx, wz, trenchiteBlock, riftStoneBlock, siltCrustBlock);
                if (surfaceY < MIN_FLOOR_Y + 2) {
                    continue;
                }

                if (dist < channelWidth) {
                    // Center-channel carve depth: 5 to 10 blocks below RIVER_Y
                    double depthNoise = valueNoise(wx * WIDTH_SCALE, wz * WIDTH_SCALE, seed + 719) * 0.5 + 0.5;
                    int centerDepth = 5 + (int) Math.round(depthNoise * 5.0);

                    double channelT = dist / channelWidth;
                    int depth = (int) Math.round(centerDepth * (1.0 - channelT * channelT));
                    int bedY = Math.max(MIN_FLOOR_Y, RIVER_Y - depth);

                    // Solid trenchite bed under the carved channel
                    pos.set(wx, bedY, wz);
                    BlockState bedState = level.getBlockState(pos);
                    if (!bedState.is(trenchiteBlock) && !bedState.is(Blocks.BEDROCK)) {
                        level.setBlock(pos, trenchiteState, BLOCK_FLAGS);
                        placedAny = true;
                    }
                    if (bedY - 1 >= MIN_FLOOR_Y) {
                        pos.set(wx, bedY - 1, wz);
                        BlockState subState = level.getBlockState(pos);
                        if (subState.is(Blocks.WATER) || subState.isAir() || subState.is(riftStoneBlock)) {
                            level.setBlock(pos, trenchiteState, BLOCK_FLAGS);
                            placedAny = true;
                        }
                    }

                    // Fill blocks <= RIVER_Y inside the carved channel with flat, level ichrine source blocks
                    for (int y = bedY + 1; y <= RIVER_Y; y++) {
                        pos.set(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (!cur.is(ichrineBlock)) {
                            level.setBlock(pos, ichrineState, BLOCK_FLAGS);
                            placedAny = true;
                        }
                    }

                    // Clear carved space above RIVER_Y to vanilla WATER
                    for (int y = RIVER_Y + 1; y <= surfaceY; y++) {
                        pos.set(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (!cur.is(Blocks.WATER)) {
                            level.setBlock(pos, waterState, BLOCK_FLAGS);
                            placedAny = true;
                        }
                    }
                } else {
                    // Transition band outside river edge using cubic smoothstep
                    double t = (dist - channelWidth) / BANK_EXTRA_WIDTH;
                    double smoothT = smoothstep(t);
                    boolean isRim = t < 0.18;

                    if (surfaceY > RIVER_Y) {
                        int targetBankY = (int) Math.round(RIVER_Y + (surfaceY - RIVER_Y) * smoothT);
                        for (int y = targetBankY + 1; y <= surfaceY; y++) {
                            pos.set(wx, y, wz);
                            BlockState cur = level.getBlockState(pos);
                            if (cur.is(Blocks.BEDROCK)) continue;
                            if (!cur.is(Blocks.WATER)) {
                                level.setBlock(pos, waterState, BLOCK_FLAGS);
                                placedAny = true;
                            }
                        }
                        pos.set(wx, targetBankY, wz);
                        BlockState top = level.getBlockState(pos);
                        if (!top.is(Blocks.BEDROCK)) {
                            BlockState bankTop = (isRim || targetBankY == RIVER_Y) ? siltCrustState : trenchiteState;
                            if (!top.is(bankTop.getBlock())) {
                                level.setBlock(pos, bankTop, BLOCK_FLAGS);
                                placedAny = true;
                            }
                        }
                    } else if (isRim) {
                        for (int y = surfaceY + 1; y <= RIVER_Y; y++) {
                            pos.set(wx, y, wz);
                            BlockState cur = level.getBlockState(pos);
                            if (cur.is(Blocks.BEDROCK)) continue;
                            BlockState edgeState = (y == RIVER_Y) ? siltCrustState : trenchiteState;
                            if (!cur.is(edgeState.getBlock())) {
                                level.setBlock(pos, edgeState, BLOCK_FLAGS);
                                placedAny = true;
                            }
                        }
                        if (surfaceY == RIVER_Y) {
                            pos.set(wx, surfaceY, wz);
                            BlockState top = level.getBlockState(pos);
                            if (top.is(trenchiteBlock) || top.is(riftStoneBlock)) {
                                level.setBlock(pos, siltCrustState, BLOCK_FLAGS);
                                placedAny = true;
                            }
                        }
                    }
                }
            }
        }

        return placedAny;
    }

    private static double smoothstep(double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        return clamped * clamped * (3.0 - 2.0 * clamped);
    }

    private static int findSeabedY(WorldGenLevel level, BlockPos.MutableBlockPos pos,
                                   int wx, int wz,
                                   Block trenchite, Block riftStone, Block siltCrust) {
        boolean prevOpen = false;
        for (int y = SCAN_TOP_Y; y >= MIN_FLOOR_Y; y--) {
            pos.set(wx, y, wz);
            BlockState state = level.getBlockState(pos);
            boolean isGround = state.is(trenchite) || state.is(riftStone) || state.is(siltCrust);
            if (isGround && prevOpen) {
                return y;
            }
            prevOpen = state.is(Blocks.WATER) || state.isAir();
        }
        return -1;
    }

    /**
     * Domain-warped multi-octave value noise centered at 0.0 so Math.abs(ridgedNoise(x, z))
     * forms unbroken continuous ribbon zero-crossings across infinite world coordinates.
     */
    private static double ridgedNoise(int worldX, int worldZ, int seed) {
        double warpX = valueNoise(worldX * WARP_SCALE, worldZ * WARP_SCALE, seed + 101) * WARP_AMP;
        double warpZ = valueNoise(worldX * WARP_SCALE, worldZ * WARP_SCALE, seed + 211) * WARP_AMP;
        double sx = (worldX + warpX) * BASE_SCALE;
        double sz = (worldZ + warpZ) * BASE_SCALE;
        double n0 = valueNoise(sx, sz, seed + 307);
        double n1 = valueNoise(sx * 2.13, sz * 2.13, seed + 409) * 0.24;
        return (n0 + n1) / 1.24;
    }

    private static double hash(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (double) 0x7fffffff;
    }

    private static double valueNoise(double x, double z, int seed) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double xf = x - xi;
        double zf = z - zi;
        double u = xf * xf * (3.0 - 2.0 * xf);
        double v = zf * zf * (3.0 - 2.0 * zf);
        double n00 = hash(xi, zi, seed);
        double n10 = hash(xi + 1, zi, seed);
        double n01 = hash(xi, zi + 1, seed);
        double n11 = hash(xi + 1, zi + 1, seed);
        double a = n00 + u * (n10 - n00);
        double b = n01 + u * (n11 - n01);
        return (a + v * (b - a)) * 2.0 - 1.0;
    }
}
