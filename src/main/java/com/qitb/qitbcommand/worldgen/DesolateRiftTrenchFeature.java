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
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class DesolateRiftTrenchFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final int CHANNEL_BED_Y = -6;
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
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();

        float[] blendArr = new float[256];
        int[] shapedArr = new int[256];
        int[] vanillaFloorArr = new int[256];
        boolean[] channelArr = new boolean[256];
        boolean[] shaftArr = new boolean[256];

        // ---------- Pass 1: parameter computation ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;

                float blend = computeBiomeBlend(biomeSource, sampler, wx, wz, targetKey);
                blendArr[idx] = blend;

                int vanillaFloor = findVanillaFloor(level, wx, wz);
                vanillaFloorArr[idx] = vanillaFloor;

                float n1 = fbm(wx * 0.014f, wz * 0.014f, 3, 1001);
                float n2 = fbm(wx * 0.045f, wz * 0.045f, 4, 2002);

                int targetFloor;
                if (n1 < -0.25f) {
                    float t = (-n1 - 0.25f) / 0.75f;
                    targetFloor = Math.round(-24.0f - t * 14.0f);
                } else if (n1 < 0.25f) {
                    float t = (n1 + 0.25f) / 0.50f;
                    targetFloor = Math.round(-24.0f + t * 28.0f);
                } else {
                    float t = (n1 - 0.25f) / 0.75f;
                    targetFloor = Math.round(4.0f + t * 26.0f);
                }
                targetFloor += Math.round(n2 * 5.0f);
                targetFloor = Mth.clamp(targetFloor, MIN_FLOOR, MAX_FLOOR);

                float lerped = Mth.lerp(blend, (float) vanillaFloor, (float) targetFloor);
                int shaped = Mth.clamp(Math.round(lerped), MIN_FLOOR, MAX_FLOOR);
                shapedArr[idx] = shaped;

                float shaftNoise = fbm(wx * 0.02f, wz * 0.02f, 2, 3003);
                shaftArr[idx] = shaftNoise < -0.55f && blend > 0.6f;

                float chNoise = fbm(wx * 0.025f, wz * 0.025f, 2, 4004);
                channelArr[idx] = Math.abs(chNoise) < 0.09f && blend > 0.4f;
            }
        }

        // ---------- Pass 2: terrain carving ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;
                float blend = blendArr[idx];
                if (blend <= 0.02f) {
                    // Leave boundary columns completely vanilla for seamless transition.
                    continue;
                }

                int shaped = shapedArr[idx];
                int vanillaFloor = vanillaFloorArr[idx];

                if (shaftArr[idx]) {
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
                    int bedY = CHANNEL_BED_Y + Math.round(fbm(wx * 0.05f, wz * 0.05f, 2, 8008) * 3.0f);
                    bedY = Mth.clamp(bedY, -12, -2);
                    for (int y = bedY + 1; y <= SEA_LEVEL; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.BEDROCK)) continue;
                        if (cur.is(Blocks.WATER)) continue;
                        level.setBlock(pos, waterState, BLOCK_FLAGS);
                    }
                    BlockPos grassPos = new BlockPos(wx, bedY, wz);
                    if (!level.getBlockState(grassPos).is(Blocks.BEDROCK)) {
                        level.setBlock(grassPos, grassState, BLOCK_FLAGS);
                    }
                    for (int y = bedY - 3; y <= bedY - 1; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        if (level.getBlockState(pos).is(Blocks.BEDROCK)) continue;
                        level.setBlock(pos, mossState, BLOCK_FLAGS);
                    }
                    continue;
                }

                // If target ridge is above vanilla floor, fill upward with solid gradient rock.
                if (shaped > vanillaFloor) {
                    for (int y = vanillaFloor + 1; y <= shaped; y++) {
                        BlockPos pos = new BlockPos(wx, y, wz);
                        BlockState cur = level.getBlockState(pos);
                        if (cur.is(Blocks.WATER) || cur.isAir()) {
                            level.setBlock(pos, gradientMaterial(y, wx, wz, grassState, mossState, slateState), BLOCK_FLAGS);
                        }
                    }
                }

                // Clear above shaped to sea level with water (also removes vanilla kelp/ice).
                int clearTop = Math.min(SEA_LEVEL, Math.max(vanillaFloor, shaped) + 8);
                for (int y = shaped + 1; y <= clearTop; y++) {
                    BlockPos pos = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.BEDROCK)) continue;
                    if (cur.is(Blocks.WATER)) continue;
                    level.setBlock(pos, waterState, BLOCK_FLAGS);
                }
                for (int y = clearTop + 1; y <= SEA_LEVEL; y++) {
                    BlockPos pos = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.BEDROCK)) continue;
                    if (cur.is(Blocks.WATER)) continue;
                    if (cur.isAir()) continue;
                    level.setBlock(pos, waterState, BLOCK_FLAGS);
                }
            }
        }

        // ---------- Pass 2b: full wall / floor / cliff coverage in gradient ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;
                float blend = blendArr[idx];
                if (blend <= 0.02f) continue;

                int shaped = shapedArr[idx];
                float replaceChance = Mth.clamp((blend - 0.02f) / 0.35f, 0.0f, 1.0f);

                for (int y = shaped; y >= -63; y--) {
                    BlockPos pos = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.BEDROCK)) continue;

                    if (cur.isAir()) {
                        // Flood or fill dry cave pockets inside carved zone.
                        level.setBlock(pos, (y <= shaped - 1) ? slateState : waterState, BLOCK_FLAGS);
                        continue;
                    }
                    if (cur.is(Blocks.WATER)) continue;

                    boolean isVanilla = isVanillaTerrain(cur);
                    if (!isVanilla && !cur.is(mossState.getBlock()) && !cur.is(slateState.getBlock())
                            && !cur.is(grassState.getBlock()) && !cur.is(Blocks.DEEPSLATE)) {
                        // Clear any vanilla plants/kelp/ice that slipped below floor.
                        if (isVanillaPlantOrIce(cur)) {
                            level.setBlock(pos, waterState, BLOCK_FLAGS);
                        }
                        continue;
                    }

                    boolean exposed = isExposedToWater(level, pos);
                    boolean topFloor = exposed && level.getBlockState(pos.above()).is(Blocks.WATER);
                    boolean underGrass = level.getBlockState(pos.above()).is(grassState.getBlock());

                    boolean shouldReplace = exposed || blend > 0.55f;
                    if (!shouldReplace) continue;
                    if (hash(wx, wz, y + 999) > replaceChance) continue;

                    BlockState material;
                    if (topFloor && y == shaped) {
                        material = grassState;
                    } else if (underGrass) {
                        material = mossState;
                    } else {
                        material = gradientMaterial(y, wx, wz, grassState, mossState, slateState);
                    }

                    // Occasional lantern bulbs embedded flush into walls/overhangs.
                    if (lanternState != null
                            && y >= -52 && y <= 20
                            && !topFloor
                            && exposed
                            && hash(wx, wz, y + 12345) < 0.025f) {
                        material = lanternState;
                    }

                    if (!cur.equals(material)) {
                        level.setBlock(pos, material, BLOCK_FLAGS);
                    }
                }
            }
        }

        // ---------- Pass 3: dense vegetation ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;

                float blend = blendArr[idx];
                if (blend < 0.25f) continue;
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
                        placeAnemone(level, vegPos, anemoneBlock, random, 0.5f);
                        placeVoidKelp(level, vegPos, kelpBlock, random, 0.35f);
                        placeTendril(level, vegPos, tendrilBlock, random, 0.4f);
                    }
                    continue;
                }

                int shaped = shapedArr[idx];
                if (shaped >= SEA_LEVEL || shaped < -63) continue;

                BlockPos surfacePos = new BlockPos(wx, shaped + 1, wz);
                if (!level.getBlockState(surfacePos).is(Blocks.WATER)) continue;

                BlockPos belowPos = new BlockPos(wx, shaped, wz);
                BlockState belowState = level.getBlockState(belowPos);
                boolean validSurface = belowState.is(grassState.getBlock())
                        || belowState.is(mossState.getBlock())
                        || belowState.is(slateState.getBlock())
                        || (remainsState != null && belowState.is(riftRemainsBlock));
                if (!validSurface) continue;

                if (shaped <= 20) {
                    placeAnemone(level, surfacePos, anemoneBlock, random, 0.55f);
                }
                placeVoidKelp(level, surfacePos, kelpBlock, random, 0.45f);
                if (shaped <= 28) {
                    placeTendril(level, surfacePos, tendrilBlock, random, 0.45f);
                }
            }
        }

        return true;
    }

    private static BlockState gradientMaterial(int y, int wx, int wz,
            BlockState grassState, BlockState mossState, BlockState slateState) {
        float noise = fbm(wx * 0.06f, wz * 0.06f + y * 0.02f, 2, 500) * 8.0f;
        if (y >= 24 + noise) {
            return grassState;
        } else if (y >= -12 + noise) {
            return mossState;
        } else {
            return slateState;
        }
    }

    private static boolean isVanillaTerrain(BlockState state) {
        return state.is(Blocks.STONE)
                || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SAND)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE);
    }

    private static boolean isVanillaPlantOrIce(BlockState state) {
        return state.is(Blocks.KELP)
                || state.is(Blocks.KELP_PLANT)
                || state.is(Blocks.SEAGRASS)
                || state.is(Blocks.TALL_SEAGRASS)
                || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE)
                || state.is(Blocks.SNOW_BLOCK);
    }

    private static boolean isExposedToWater(WorldGenLevel level, BlockPos pos) {
        BlockState up = level.getBlockState(pos.above());
        BlockState down = level.getBlockState(pos.below());
        BlockState west = level.getBlockState(pos.west());
        BlockState east = level.getBlockState(pos.east());
        BlockState north = level.getBlockState(pos.north());
        BlockState south = level.getBlockState(pos.south());
        return up.is(Blocks.WATER) || down.is(Blocks.WATER)
                || west.is(Blocks.WATER) || east.is(Blocks.WATER)
                || north.is(Blocks.WATER) || south.is(Blocks.WATER)
                || up.isAir() || west.isAir() || east.isAir()
                || north.isAir() || south.isAir();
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

    /**
     * Distance-based blend: 0 at the biome boundary (nearest non-biome within 4 blocks)
     * ramping to 1.0 at 48 blocks inside the biome. Guarantees zero vertical chunk cutoffs.
     */
    private static float computeBiomeBlend(BiomeSource biomeSource, Climate.Sampler sampler,
            int wx, int wz, ResourceKey<Biome> targetKey) {
        int minOutsideRadius = 64;
        int[] radii = {4, 8, 12, 16, 20, 24, 28, 32, 36, 40, 44, 48};
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1},
                        {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        outer:
        for (int i = 0; i < radii.length; i++) {
            int r = radii[i];
            for (int j = 0; j < dirs.length; j++) {
                int ddx = dirs[j][0];
                int ddz = dirs[j][1];
                Holder<Biome> b = biomeSource.getNoiseBiome(
                        QuartPos.fromBlock(wx + ddx * r),
                        QuartPos.fromBlock(SEA_LEVEL),
                        QuartPos.fromBlock(wz + ddz * r),
                        sampler);
                if (!b.is(targetKey)) {
                    minOutsideRadius = r;
                    break outer;
                }
            }
        }
        if (minOutsideRadius == 64) return 1.0f;
        return Mth.clamp((minOutsideRadius - 4) / 44.0f, 0.0f, 1.0f);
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
