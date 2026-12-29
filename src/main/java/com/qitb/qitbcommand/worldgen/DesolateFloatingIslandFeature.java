package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class DesolateFloatingIslandFeature extends Feature<NoneFeatureConfiguration> {

    private static final int BLOCK_FLAGS = 2;
    private static final int SEA_LEVEL = 62;

    public DesolateFloatingIslandFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        Block riftGrass = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_grass"));
        Block riftMoss = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_moss"));
        Block riftSlate = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_slate"));
        Block riftLantern = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_lantern_bulb"));
        Block riftRemains = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_remains"));
        Block anemoneBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_anemone"));
        Block kelpBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "void_kelp"));
        Block tendrilBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_tendril"));

        if (riftGrass == null || riftGrass == Blocks.AIR) return false;
        if (riftMoss == null || riftMoss == Blocks.AIR) return false;
        if (riftSlate == null || riftSlate == Blocks.AIR) return false;

        BlockState grassState = riftGrass.defaultBlockState();
        BlockState mossState = riftMoss.defaultBlockState();
        BlockState slateState = riftSlate.defaultBlockState();
        BlockState lanternState = (riftLantern != null && riftLantern != Blocks.AIR)
                ? riftLantern.defaultBlockState() : mossState;
        BlockState remainsState = (riftRemains != null && riftRemains != Blocks.AIR)
                ? riftRemains.defaultBlockState() : mossState;
        BlockState waterState = Blocks.WATER.defaultBlockState();

        int cx = origin.getX();
        int cz = origin.getZ();
        int cy = origin.getY();
        if (cy > SEA_LEVEL - 12) cy = SEA_LEVEL - 12;
        if (cy < -35) cy = -35;

        int radiusX = 4 + random.nextInt(4);
        int radiusZ = 4 + random.nextInt(4);
        int seed = random.nextInt(100000);

        // ---------- Terrain pass (completely flat top at cy) ----------
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                float nx = dx / (float) radiusX;
                float nz = dz / (float) radiusZ;
                float dist = nx * nx + nz * nz;
                if (dist > 1.0f) continue;

                float boundaryNoise = valueNoise(cx + dx, cz + dz, seed + 100);
                if (dist + boundaryNoise * 0.15f > 1.0f) continue;

                float thicknessFactor = 1.0f - dist;
                int topY = cy; // FLAT top
                int thickness = Math.max(4, Math.round(4 + thicknessFactor * 5));

                int wx = cx + dx;
                int wz = cz + dz;

                for (int dy = 0; dy <= thickness; dy++) {
                    int y = topY - dy;
                    if (y >= SEA_LEVEL) continue;
                    BlockPos p = new BlockPos(wx, y, wz);
                    BlockState state;
                    if (dy == 0) {
                        state = grassState;
                    } else if (dy <= 3) {
                        state = mossState;
                    } else if (dy == thickness) {
                        state = remainsState;
                    } else {
                        float h = hash(wx, y, wz + seed);
                        if (h < 0.03f) {
                            state = lanternState;
                        } else {
                            state = slateState;
                        }
                    }
                    level.setBlock(p, state, BLOCK_FLAGS);
                }
            }
        }

        // ---------- Water pools on island tops ----------
        int poolCount = 1 + random.nextInt(3);
        for (int p = 0; p < poolCount; p++) {
            int pdx = random.nextInt(radiusX * 2 + 1) - radiusX;
            int pdz = random.nextInt(radiusZ * 2 + 1) - radiusZ;
            int wx = cx + pdx;
            int wz = cz + pdz;
            if (level.getBlockState(new BlockPos(wx, cy, wz)).is(riftGrass)) {
                level.setBlock(new BlockPos(wx, cy, wz), waterState, BLOCK_FLAGS);
                if (random.nextBoolean()
                        && level.getBlockState(new BlockPos(wx, cy - 1, wz)).is(riftMoss)) {
                    level.setBlock(new BlockPos(wx, cy - 1, wz), waterState, BLOCK_FLAGS);
                }
            }
        }

        // ---------- Vegetation anchored directly on grass surface ----------
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                int wx = cx + dx;
                int wz = cz + dz;

                int topGrassY = -1;
                for (int y = cy + 1; y >= cy - 3; y--) {
                    if (level.getBlockState(new BlockPos(wx, y, wz)).is(riftGrass)) {
                        topGrassY = y;
                        break;
                    }
                }
                if (topGrassY == -1) continue;

                BlockPos surfacePos = new BlockPos(wx, topGrassY + 1, wz);
                if (!level.getBlockState(surfacePos).is(Blocks.WATER)) continue;

                float r = random.nextFloat();
                if (r < 0.4f && anemoneBlock != null && anemoneBlock != Blocks.AIR) {
                    BlockState base = anemoneBlock.defaultBlockState();
                    if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
                        base = base.setValue(BlockStateProperties.WATERLOGGED, true);
                    }
                    level.setBlock(surfacePos, base, BLOCK_FLAGS);
                } else if (r < 0.75f && tendrilBlock != null && tendrilBlock != Blocks.AIR) {
                    BlockState base = tendrilBlock.defaultBlockState();
                    if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
                        base = base.setValue(BlockStateProperties.WATERLOGGED, true);
                    }
                    level.setBlock(surfacePos, base, BLOCK_FLAGS);
                }

                if (kelpBlock != null && kelpBlock != Blocks.AIR && random.nextFloat() < 0.45f) {
                    int height = 2 + random.nextInt(4);
                    boolean canGrow = true;
                    for (int i = 0; i < height; i++) {
                        BlockPos kp = new BlockPos(wx, topGrassY + 1 + i, wz);
                        if (!level.getBlockState(kp).is(Blocks.WATER)) {
                            canGrow = false;
                            break;
                        }
                    }
                    if (canGrow) {
                        BlockState base = kelpBlock.defaultBlockState();
                        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
                            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
                        }
                        for (int i = 0; i < height; i++) {
                            BlockPos kp = new BlockPos(wx, topGrassY + 1 + i, wz);
                            level.setBlock(kp, base, BLOCK_FLAGS);
                        }
                    }
                }
            }
        }

        return true;
    }

    private static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }

    private static float valueNoise(float x, float z, int seed) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        float xf = x - xi;
        float zf = z - zi;
        float u = xf * xf * (3.0f - 2.0f * xf);
        float v = zf * zf * (3.0f - 2.0f * zf);
        float n00 = hash(xi, zi, seed);
        float n10 = hash(xi + 1, zi, seed);
        float n01 = hash(xi, zi + 1, seed);
        float n11 = hash(xi + 1, zi + 1, seed);
        float a = n00 + u * (n10 - n00);
        float b = n01 + u * (n11 - n01);
        return (a + v * (b - a)) * 2.0f - 1.0f;
    }
}
