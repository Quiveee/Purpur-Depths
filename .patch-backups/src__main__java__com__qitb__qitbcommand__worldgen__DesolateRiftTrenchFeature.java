package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class DesolateRiftTrenchFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final int CHANNEL_BED_Y = 8;
    private static final int KELP_CAP_Y = 48;
    private static final int MIN_FLOOR = -48;
    private static final int MAX_FLOOR = 30;
    private static final int BLOCK_FLAGS = 2;

    public DesolateRiftTrenchFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;

        Block riftRemainsBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_remains"));
        Block riftGrassBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_grass"));
        Block riftMossBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_moss"));
        Block riftSlateBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_slate"));
        Block riftLanternBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_lantern_bulb"));
        Block anemoneBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_anemone"));
        Block kelpBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "void_kelp"));
        Block tendrilBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_tendril"));

        BlockState waterState = Blocks.WATER.defaultBlockState();
        BlockState mossState = (riftMossBlock != null && riftMossBlock != Blocks.AIR)
                ? riftMossBlock.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
        BlockState slateState = (riftSlateBlock != null && riftSlateBlock != Blocks.AIR)
                ? riftSlateBlock.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
        BlockState grassState = (riftGrassBlock != null && riftGrassBlock != Blocks.AIR)
                ? riftGrassBlock.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
        BlockState lanternState = (riftLanternBlock != null && riftLanternBlock != Blocks.AIR)
                ? riftLanternBlock.defaultBlockState() : null;
        BlockState remainsState = (riftRemainsBlock != null && riftRemainsBlock != Blocks.AIR)
                ? riftRemainsBlock.defaultBlockState() : null;

        ResourceKey<Biome> targetKey = ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));

        float[] blendArr = new float[256];
        int[] shapedArr = new int[256];
        boolean[] channelArr = new boolean[256];
        boolean[] shaftArr = new boolean[256];

        // ---------- Pass 1: parameter computation ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;

                float blend = computeBiomeBlend(level, wx, wz, targetKey);
                blendArr[idx] = blend;

                int vanillaFloor = findVanillaFloor(level, wx, wz);

                // Full 2D fractal noise: valleys + ridges.
                float n1 = fbm(wx * 0.014f, wz * 0.014f, 3, 1001);
                float n2 = fbm(wx * 0.045f, wz * 0.045f, 4, 2002);

                int targetFloor;
                if (n1 < -0.25f) {
                    // Deep abyssal valley / basin.
                    float t = (-n1 - 0.25f) / 0.75f;
                    targetFloor = Math.round(-24.0f - t * 14.0f); // -24 .. -38
                } else if (n1 < 0.25f) {
                    // Mid-slope.
                    float t = (n1 + 0.25f) / 0.50f;
                    targetFloor = Math.round(-24.0f + t * 28.0f); // -24 .. +4
                } else {
                    // Rising underwater ridge.
                    float t = (n1 - 0.25f) / 0.75f;
                    targetFloor = Math.round(4.0f + t * 26.0f);  // +4 .. +30
                }
                targetFloor += Math.round(n2 * 5.0f);
                targetFloor = Mth.clamp(targetFloor, -48, 30);

                // Blend vanilla floor -> target; only clamp the final shaped value.
                float lerped = Mth.lerp(blend, (float) vanillaFloor, (float) targetFloor);
                int shaped = Mth.clamp(Math.round(lerped), MIN_FLOOR, MAX_FLOOR);
                shapedArr[idx] = shaped;

                float shaftNoise = fbm(wx * 0.02f, wz * 0.02f, 2, 3003);
                shaftArr[idx] = shaftNoise < -0.55f && blend > 0.5f;

                float chNoise = fbm(wx * 0.025f, wz * 0.025f, 2, 4004);
                channelArr[idx] = Math.abs(chNoise) < 0.10f && blend > 0.5f;
            }
        }

        // ---------- Pass 2: terrain carving ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;
                int shaped = shapedArr[idx];
                float blend = blendArr[idx];

                if (shaftArr[idx]) {
                    // Vertical tapered abyssal shaft down to bedrock.
                    for (int y = -63; y <= SEA_LEVEL; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (cur.is(Blocks.WATER)) continue;
                        level.setBlock(pos, waterState, BLOCK_FLAGS);
                    }
                    if (remainsState != null) {
                        for (int y = -63; y <= -60; y++) {
                            BlockPos pos = new BlockPos(wx, y, wz);
                            if (!level.getBlockState(pos).is(Blocks.BEDROCK)) continue;
                            BlockPos above = pos.above();
                            BlockState aboveState = level.getBlockState(above);
                            if (aboveState.isAir() || aboveState.is(Blocks.WATER)
                                    || aboveState.canBeReplaced()) {
                                level.setBlock(above, remainsState, BLOCK_FLAGS);
                            }
                        }
                    }
                    continue;
                }

                if (channelArr[idx]) {
                    // Winding Ichor Brine channel: rift_grass bed over rift_moss.
                    for (int y = CHANNEL_BED_Y + 1; y <= SEA_LEVEL; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (cur.is(Blocks.WATER)) continue;
                        level.setBlock(pos, waterState, BLOCK_FLAGS);
                    }
                    BlockPos grassPos = new BlockPos(wx, CHANNEL_BED_Y, wz);
                    if (!level.getBlockState(grassPos).is(Blocks.BEDROCK)) {
                        level.setBlock(grassPos, grassState, BLOCK_FLAGS);
                    }
                    for (int y = CHANNEL_BED_Y - 3; y <= CHANNEL_BED_Y - 1; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        if (level.getBlockState(pos).is(Blocks.BEDROCK)) continue;
                        level.setBlock(pos, mossState, BLOCK_FLAGS);
                    }
                    for (int y = -63; y < CHANNEL_BED_Y - 3; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (cur.isAir() || cur.is(Blocks.WATER)) {
                            level.setBlock(pos, mossState, BLOCK_FLAGS);
                        }
                    }
                    continue;
                }

                // Normal terrain: clear above shaped to sea level with water.
                int clearTop = Math.min(SEA_LEVEL, Math.max(findVanillaFloor(level, wx, wz), shaped) + 8);
                for (int y = shaped + 1; y <= clearTop; y++) {
                    BlockPos pos = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.BEDROCK)) continue;
                    if (cur.is(Blocks.WATER)) continue;
                    level.setBlock(pos, waterState, BLOCK_FLAGS);
                }
                // Also ensure everything above up to sea level is water (no stray stone).
                for (int y = clearTop + 1; y <= SEA_LEVEL; y++) {
                    BlockPos pos = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.BEDROCK)) continue;
                    if (cur.is(Blocks.WATER)) continue;
                    if (cur.isAir()) continue;
                    level.setBlock(pos, waterState, BLOCK_FLAGS);
                }

                // Fill the top layer of the shaped floor with rift_grass (valley floor),
                // and rift_moss directly underneath. Deeper is left as-is.
                if (shaped >= -63 && shaped < SEA_LEVEL) {
                    BlockPos topPos = new BlockPos(wx, shaped, wz);
                    BlockState topCur = level.getBlockState(topPos);
                    if (!topCur.is(Blocks.BEDROCK)) {
                        level.setBlock(topPos, grassState, BLOCK_FLAGS);
                    }
                    int mossStart = Math.max(-63, shaped - 4);
                    for (int y = mossStart; y <= shaped - 1; y++) {
                        BlockPos p = new BlockPos(wx, y, wz);
                        BlockState cur = level.getBlockState(p);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (cur.is(mossState.getBlock())) continue;
                        level.setBlock(p, mossState, BLOCK_FLAGS);
                    }
                }
            }
        }

        // ---------- Pass 2b: cliff / ledge wall replacement ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;
                if (blendArr[idx] < 0.35f) continue;

                for (int y = -63; y <= SEA_LEVEL; y++) {
                    BlockPos pos = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    boolean isVanillaRock = cur.is(Blocks.STONE)
                            || cur.is(Blocks.DEEPSLATE)
                            || cur.is(Blocks.TUFF)
                            || cur.is(Blocks.GRANITE)
                            || cur.is(Blocks.DIORITE)
                            || cur.is(Blocks.ANDESITE)
                            || cur.is(Blocks.GRAVEL)
                            || cur.is(Blocks.SAND);
                    if (!isVanillaRock) continue;

                    boolean isWallSide = false;
                    if (lx > 0 && level.getBlockState(pos.west()).is(Blocks.WATER)) isWallSide = true;
                    if (lx < 15 && level.getBlockState(pos.east()).is(Blocks.WATER)) isWallSide = true;
                    if (lz > 0 && level.getBlockState(pos.north()).is(Blocks.WATER)) isWallSide = true;
                    if (lz < 15 && level.getBlockState(pos.south()).is(Blocks.WATER)) isWallSide = true;
                    boolean isTopExposed = y < SEA_LEVEL
                            && level.getBlockState(pos.above()).is(Blocks.WATER);
                    boolean isBottomExposed = y > -63
                            && level.getBlockState(pos.below()).is(Blocks.WATER);

                    if (!isWallSide && !isTopExposed && !isBottomExposed) continue;

                    // Sparse bioluminescent lantern bulbs embedded flush into cliff walls.
                    if (lanternState != null
                            && y >= -52 && y <= 20
                            && isWallSide
                            && hash(wx, wz, y + 12345) < 0.022f) {
                        level.setBlock(pos, lanternState, BLOCK_FLAGS);
                        continue;
                    }

                    boolean useMoss;
                    if (isTopExposed && !isWallSide) {
                        useMoss = true;
                    } else if (isWallSide && !isTopExposed) {
                        useMoss = false;
                    } else {
                        float patchNoise = fbm(wx * 0.07f + y * 0.02f, wz * 0.07f, 2, 5005);
                        useMoss = patchNoise > 0.0f;
                    }
                    level.setBlock(pos, useMoss ? mossState : slateState, BLOCK_FLAGS);
                }
            }
        }

        // ---------- Pass 3: vegetation ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;

                if (blendArr[idx] < 0.35f) continue;
                if (channelArr[idx]) continue;

                if (shaftArr[idx]) {
                    if (remainsState == null) continue;
                    int top = -63;
                    for (int y = -63; y <= -55; y++) {
                        if (level.getBlockState(new BlockPos(wx, y, wz)).is(riftRemainsBlock)) {
                            top = y;
                        }
                    }
                    if (top > -63) {
                        BlockPos vegPos = new BlockPos(wx, top + 1, wz);
                        placeAnemone(level, vegPos, anemoneBlock, random, 0.4f);
                        placeVoidKelp(level, vegPos, kelpBlock, random, 0.3f);
                        placeTendril(level, vegPos, tendrilBlock, random, 0.3f);
                    }
                    continue;
                }

                int shaped = shapedArr[idx];
                if (shaped >= SEA_LEVEL) continue;
                if (shaped < -63) continue;

                BlockPos surfacePos = new BlockPos(wx, shaped + 1, wz);
                if (!level.getBlockState(surfacePos).is(Blocks.WATER)) continue;

                BlockPos belowPos = new BlockPos(wx, shaped, wz);
                BlockState belowState = level.getBlockState(belowPos);
                boolean validSurface = belowState.is(Blocks.DEEPSLATE)
                        || belowState.is(Blocks.TUFF)
                        || belowState.is(Blocks.STONE)
                        || (riftGrassBlock != null && riftGrassBlock != Blocks.AIR && belowState.is(riftGrassBlock))
                        || (riftMossBlock != null && riftMossBlock != Blocks.AIR && belowState.is(riftMossBlock))
                        || (riftSlateBlock != null && riftSlateBlock != Blocks.AIR && belowState.is(riftSlateBlock))
                        || (riftRemainsBlock != null && riftRemainsBlock != Blocks.AIR && belowState.is(riftRemainsBlock));
                if (!validSurface) continue;

                if (shaped <= 16) {
                    placeAnemone(level, surfacePos, anemoneBlock, random, 0.55f);
                }
                placeVoidKelp(level, surfacePos, kelpBlock, random, 0.45f);
                if (shaped <= 24) {
                    placeTendril(level, surfacePos, tendrilBlock, random, 0.45f);
                }
            }
        }

        return true;
    }

    private static int findVanillaFloor(WorldGenLevel level, int wx, int wz) {
        for (int y = SEA_LEVEL - 1; y >= -63; y--) {
            BlockPos pos = new BlockPos(wx, y, wz);
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.WATER)) continue;
            if (state.isAir()) continue;
            if (state.is(Blocks.BEDROCK)) continue;
            return y;
        }
        return -63;
    }

    private static void placeAnemone(WorldGenLevel level, BlockPos pos, Block anemoneBlock,
            RandomSource random, float chance) {
        if (anemoneBlock == null || anemoneBlock == Blocks.AIR) return;
        if (random.nextFloat() > chance) return;
        if (!level.getBlockState(pos).is(Blocks.WATER)) return;
        BlockState base = anemoneBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        level.setBlock(pos, base, BLOCK_FLAGS);
    }

    private static void placeVoidKelp(WorldGenLevel level, BlockPos pos, Block kelpBlock,
            RandomSource random, float chance) {
        if (kelpBlock == null || kelpBlock == Blocks.AIR) return;
        if (random.nextFloat() > chance) return;
        if (!level.getBlockState(pos).is(Blocks.WATER)) return;
        BlockState base = kelpBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        int height = 3 + random.nextInt(6);
        for (int i = 0; i < height; i++) {
            BlockPos p = pos.above(i);
            if (p.getY() >= KELP_CAP_Y) break;
            if (!level.getBlockState(p).is(Blocks.WATER)) break;
            level.setBlock(p, base, BLOCK_FLAGS);
        }
    }

    private static void placeTendril(WorldGenLevel level, BlockPos pos, Block tendrilBlock,
            RandomSource random, float chance) {
        if (tendrilBlock == null || tendrilBlock == Blocks.AIR) return;
        if (random.nextFloat() > chance) return;
        if (!level.getBlockState(pos).is(Blocks.WATER)) return;
        BlockState base = tendrilBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        level.setBlock(pos, base, BLOCK_FLAGS);
    }

    private static float computeBiomeBlend(WorldGenLevel level, int wx, int wz,
            ResourceKey<Biome> targetKey) {
        int targetCount = 0;
        int total = 0;
        int[] offsets = {-4, 0, 4};
        for (int i = 0; i < offsets.length; i++) {
            int dx = offsets[i];
            for (int j = 0; j < offsets.length; j++) {
                int dz = offsets[j];
                BlockPos p = new BlockPos(wx + dx, SEA_LEVEL, wz + dz);
                Holder<Biome> b = level.getBiome(p);
                if (b.is(targetKey)) {
                    targetCount++;
                }
                total++;
            }
        }
        return (float) targetCount / (float) total;
    }

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }

    private static float valueNoise(float x, float y, int seed) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        float xf = x - xi;
        float yf = y - yi;
        float u = xf * xf * (3.0f - 2.0f * xf);
        float v = yf * yf * (3.0f - 2.0f * yf);
        float n00 = hash(xi, yi, seed);
        float n10 = hash(xi + 1, yi, seed);
        float n01 = hash(xi, yi + 1, seed);
        float n11 = hash(xi + 1, yi + 1, seed);
        float a = n00 + u * (n10 - n00);
        float b = n01 + u * (n11 - n01);
        return (a + v * (b - a)) * 2.0f - 1.0f;
    }

    private static float fbm(float x, float y, int octaves, int seed) {
        float sum = 0;
        float amp = 1.0f;
        float freq = 1.0f;
        float norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += valueNoise(x * freq, y * freq, seed + i) * amp;
            norm += amp;
            amp *= 0.5f;
            freq *= 2.0f;
        }
        return sum / norm;
    }
}
