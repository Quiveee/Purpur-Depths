package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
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

    // Guaranteed vanilla rim (in blocks) strictly inside desolate_rifts borders.
    // Because adjacent vanilla chunks never run this feature, pinning blend = 0
    // within RIM_MARGIN blocks makes vertical chunk-border cliffs impossible.
    private static final float RIM_MARGIN = 2.0f;
    private static final float FULL_DEPTH_DIST = 30.0f;

    // 12 radial unit directions for smooth organic distance-to-border sampling
    private static final float[][] DIRS = {
            {1.0f, 0.0f}, {-1.0f, 0.0f}, {0.0f, 1.0f}, {0.0f, -1.0f},
            {0.866f, 0.5f}, {0.5f, 0.866f}, {-0.5f, 0.866f}, {-0.866f, 0.5f},
            {-0.866f, -0.5f}, {-0.5f, -0.866f}, {0.5f, -0.866f}, {0.866f, -0.5f}
    };
    private static final int[] SAMPLE_RADII = {2, 5, 9, 13, 17, 21, 26, 31};

    // Padded 18x18 grid spans baseX-1..baseX+16; radial samples reach 31 blocks + rounding.
    private static final int BIOME_CACHE_BLOCK_MARGIN_MIN = 33;
    private static final int BIOME_CACHE_BLOCK_MARGIN_MAX = 48;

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

        ChunkAccess chunk = level.getChunk(chunkX, chunkZ);
        LevelChunkSection[] sections = chunk.getSections();
        int minSectionY = chunk.getMinSection();

        Block riftRemainsBlock = ModBlocks.RIFT_REMAINS.get();
        Block riftGrassBlock = ModBlocks.RIFT_GRASS.get();
        Block riftMossBlock = ModBlocks.RIFT_MOSS.get();
        Block riftSlateBlock = ModBlocks.RIFT_SLATE.get();
        Block riftLanternBlock = ModBlocks.RIFT_LANTERN_BULB.get();
        Block anemoneBlock = ModBlocks.RIFT_ANEMONE.get();
        Block kelpBlock = ModBlocks.VOID_KELP.get();
        Block riftCrateBlock = ModBlocks.RIFT_SALVAGE_CRATE.get();
        Block tendrilBlock = ModBlocks.RIFT_TENDRIL.get();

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
        int qy = QuartPos.fromBlock(SEA_LEVEL);

        // Cache every biome column needed by the padded rim blend in this chunk.
        int cacheMinQX = QuartPos.fromBlock(baseX - BIOME_CACHE_BLOCK_MARGIN_MIN);
        int cacheMaxQX = QuartPos.fromBlock(baseX + BIOME_CACHE_BLOCK_MARGIN_MAX);
        int cacheMinQZ = QuartPos.fromBlock(baseZ - BIOME_CACHE_BLOCK_MARGIN_MIN);
        int cacheMaxQZ = QuartPos.fromBlock(baseZ + BIOME_CACHE_BLOCK_MARGIN_MAX);
        int cacheW = cacheMaxQX - cacheMinQX + 1;
        int cacheD = cacheMaxQZ - cacheMinQZ + 1;
        boolean[] targetBiomeCache = new boolean[cacheW * cacheD];
        for (int qz = cacheMinQZ; qz <= cacheMaxQZ; qz++) {
            int row = (qz - cacheMinQZ) * cacheW;
            for (int qx = cacheMinQX; qx <= cacheMaxQX; qx++) {
                targetBiomeCache[row + (qx - cacheMinQX)] =
                        biomeSource.getNoiseBiome(qx, qy, qz, sampler).is(targetKey);
            }
        }

        // Compute raw smooth blend over an 18x18 padded grid so we can blur it cleanly
        // without any edge artifacts inside the 16x16 chunk.
        float[] paddedBlend = new float[18 * 18];
        for (int pz = 0; pz < 18; pz++) {
            int wz = baseZ + (pz - 1);
            for (int px = 0; px < 18; px++) {
                int wx = baseX + (px - 1);
                paddedBlend[pz * 18 + px] = computeSeamlessBlend(
                        targetBiomeCache, cacheMinQX, cacheMinQZ, cacheW, wx, wz);
            }
        }

        float[] blendArr = new float[256];
        int[] shapedArr = new int[256];
        int[] vanillaFloorArr = new int[256];
        boolean[] channelArr = new boolean[256];
        boolean[] shaftArr = new boolean[256];

        // ---------- Pass 1: smoothed blend & height computation ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;

                int px = lx + 1;
                int pz = lz + 1;
                float centerRaw = paddedBlend[pz * 18 + px];

                // Hard guarantee: if center is on or outside the vanilla rim, leave untouched.
                float blend;
                if (centerRaw <= 0.0f) {
                    blend = 0.0f;
                } else {
                    // 3x3 Gaussian blur to erase any 4-block BiomeSource quart stepping
                    float sum = paddedBlend[pz * 18 + px] * 4.0f
                            + paddedBlend[pz * 18 + (px - 1)] * 2.0f
                            + paddedBlend[pz * 18 + (px + 1)] * 2.0f
                            + paddedBlend[(pz - 1) * 18 + px] * 2.0f
                            + paddedBlend[(pz + 1) * 18 + px] * 2.0f
                            + paddedBlend[(pz - 1) * 18 + (px - 1)]
                            + paddedBlend[(pz - 1) * 18 + (px + 1)]
                            + paddedBlend[(pz + 1) * 18 + (px - 1)]
                            + paddedBlend[(pz + 1) * 18 + (px + 1)];
                    blend = sum / 16.0f;
                    // Re-apply subtle S-curve for graceful canyon lip
                    blend = smoothstep(Mth.clamp(blend, 0.0f, 1.0f));
                }

                blendArr[idx] = blend;

                int vanillaFloor = findVanillaFloor(sections, minSectionY, lx, lz);
                vanillaFloorArr[idx] = vanillaFloor;

                if (blend <= 0.004f) {
                    shapedArr[idx] = vanillaFloor;
                    continue;
                }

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

                // Smoothly carved winding channels well inside the biome
                float chNoise = Math.abs(fbm(wx * 0.025f, wz * 0.025f, 2, 4004));
                float chMask = smoothstep(Mth.clamp((0.11f - chNoise) / 0.045f, 0.0f, 1.0f));
                float chBlend = smoothstep(Mth.clamp((blend - 0.45f) / 0.35f, 0.0f, 1.0f));
                if (chMask > 0.0f && chBlend > 0.0f) {
                    int bedY = CHANNEL_BED_Y + Math.round(fbm(wx * 0.05f, wz * 0.05f, 2, 8008) * 3.0f);
                    bedY = Mth.clamp(bedY, -12, -2);
                    lerped = Mth.lerp(chMask * chBlend, lerped, (float) bedY);
                    if (chMask * chBlend > 0.65f) {
                        channelArr[idx] = true;
                    }
                }

                // Smoothly tapered deep abyssal shafts far from the border
                float shaftNoise = fbm(wx * 0.02f, wz * 0.02f, 2, 3003);
                float shaftMask = smoothstep(Mth.clamp((-0.52f - shaftNoise) / 0.10f, 0.0f, 1.0f));
                float shaftBlend = smoothstep(Mth.clamp((blend - 0.65f) / 0.30f, 0.0f, 1.0f));
                if (shaftMask > 0.0f && shaftBlend > 0.0f) {
                    lerped = Mth.lerp(shaftMask * shaftBlend, lerped, -62.0f);
                    if (shaftMask * shaftBlend > 0.72f) {
                        shaftArr[idx] = true;
                    }
                }

                shapedArr[idx] = Mth.clamp(Math.round(lerped), -62, Math.max(MAX_FLOOR, vanillaFloor));
            }
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

        // ---------- Pass 2: terrain carving ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;
                float blend = blendArr[idx];
                if (blend <= 0.004f) {
                    continue;
                }

                int shaped = shapedArr[idx];
                int vanillaFloor = vanillaFloorArr[idx];

                if (shaftArr[idx]) {
                    for (int y = -63; y <= SEA_LEVEL; y++) {
                        BlockState cur = getChunkState(sections, minSectionY, lx, y, lz);
                        if (cur.is(Blocks.BEDROCK) || cur.is(Blocks.WATER)) continue;
                        if (!isVanillaTerrain(cur) && !isVanillaPlantOrIce(cur) && !cur.isAir()) continue;
                        level.setBlock(pos.set(wx, y, wz), waterState, BLOCK_FLAGS);
                    }
                    if (remainsState != null) {
                        for (int y = -63; y <= -60; y++) {
                            if (!getChunkState(sections, minSectionY, lx, y, lz).is(Blocks.BEDROCK)) continue;
                            BlockState aboveState = getChunkState(sections, minSectionY, lx, y + 1, lz);
                            if (aboveState.isAir() || aboveState.is(Blocks.WATER)
                                    || aboveState.canBeReplaced()) {
                                level.setBlock(pos.set(wx, y + 1, wz), remainsState, BLOCK_FLAGS);
                            }
                        }
                    }
                    continue;
                }

                if (shaped > vanillaFloor) {
                    for (int y = vanillaFloor + 1; y <= shaped; y++) {
                        BlockState cur = getChunkState(sections, minSectionY, lx, y, lz);
                        if (cur.is(Blocks.WATER) || cur.isAir()) {
                            level.setBlock(pos.set(wx, y, wz),
                                    gradientMaterial(y, wx, wz, grassState, mossState, slateState), BLOCK_FLAGS);
                        }
                    }
                }

                int clearTop = Math.min(SEA_LEVEL, Math.max(vanillaFloor, shaped) + 8);
                for (int y = shaped + 1; y <= clearTop; y++) {
                    BlockState cur = getChunkState(sections, minSectionY, lx, y, lz);
                    if (cur.is(Blocks.BEDROCK) || cur.is(Blocks.WATER)) continue;
                    // Do not erase non-terrain structure blocks (e.g. trial chambers)
                    if (!isVanillaTerrain(cur) && !isVanillaPlantOrIce(cur) && !cur.isAir()) continue;
                    level.setBlock(pos.set(wx, y, wz), waterState, BLOCK_FLAGS);
                }
                for (int y = clearTop + 1; y <= SEA_LEVEL; y++) {
                    BlockState cur = getChunkState(sections, minSectionY, lx, y, lz);
                    if (cur.is(Blocks.BEDROCK) || cur.is(Blocks.WATER)) continue;
                    if (cur.isAir() || isVanillaPlantOrIce(cur)) {
                        level.setBlock(pos.set(wx, y, wz), waterState, BLOCK_FLAGS);
                    }
                }
                if (vanillaFloor > SEA_LEVEL && shaped < vanillaFloor) {
                    int airStart = Math.max(SEA_LEVEL + 1, shaped + 1);
                    BlockState airState = Blocks.AIR.defaultBlockState();
                    for (int y = airStart; y <= vanillaFloor; y++) {
                        BlockState cur = getChunkState(sections, minSectionY, lx, y, lz);
                        if (cur.is(Blocks.BEDROCK) || cur.isAir()) continue;
                        if (!isVanillaTerrain(cur) && !isVanillaPlantOrIce(cur)) continue;
                        level.setBlock(pos.set(wx, y, wz), airState, BLOCK_FLAGS);
                    }
                }
            }
        }

        // ---------- Pass 2b: organic wall / floor / cliff coverage ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int idx = lz * 16 + lx;
                float blend = blendArr[idx];
                if (blend <= 0.004f) continue;
                if (shaftArr[idx]) {
                    // Ensure no stray air pockets remain inside deep shafts
                    for (int y = -63; y <= SEA_LEVEL; y++) {
                        if (getChunkState(sections, minSectionY, lx, y, lz).isAir()) {
                            level.setBlock(pos.set(wx, y, wz), waterState, BLOCK_FLAGS);
                        }
                    }
                    continue;
                }

                int shaped = shapedArr[idx];
                float edgeNoise = (fbm(wx * 0.09f, wz * 0.09f, 2, 7007) + 1.0f) * 0.5f;
                float replaceChance = smoothstep(Mth.clamp((blend - 0.004f) / 0.25f, 0.0f, 1.0f));
                if (replaceChance <= 0.0f) continue;

                for (int y = shaped; y >= -63; y--) {
                    BlockState cur = getChunkState(sections, minSectionY, lx, y, lz);
                    if (cur.is(Blocks.BEDROCK)) continue;

                    if (cur.isAir()) {
                        level.setBlock(pos.set(wx, y, wz), (y <= shaped) ? slateState : waterState, BLOCK_FLAGS);
                        continue;
                    }
                    if (cur.is(Blocks.WATER)) continue;

                    boolean isVanilla = isVanillaTerrain(cur);
                    if (!isVanilla && !cur.is(mossState.getBlock()) && !cur.is(slateState.getBlock())
                            && !cur.is(grassState.getBlock()) && !cur.is(Blocks.DEEPSLATE)) {
                        if (isVanillaPlantOrIce(cur)) {
                            level.setBlock(pos.set(wx, y, wz), waterState, BLOCK_FLAGS);
                        }
                        continue;
                    }

                    BlockState upState = getChunkState(sections, minSectionY, lx, y + 1, lz);
                    BlockState downState = getChunkState(sections, minSectionY, lx, y - 1, lz);
                    BlockState westState = level.getBlockState(probe.set(wx - 1, y, wz));
                    BlockState eastState = level.getBlockState(probe.set(wx + 1, y, wz));
                    BlockState northState = level.getBlockState(probe.set(wx, y, wz - 1));
                    BlockState southState = level.getBlockState(probe.set(wx, y, wz + 1));

                    boolean exposed = upState.is(Blocks.WATER) || downState.is(Blocks.WATER)
                            || westState.is(Blocks.WATER) || eastState.is(Blocks.WATER)
                            || northState.is(Blocks.WATER) || southState.is(Blocks.WATER)
                            || upState.isAir() || westState.isAir() || eastState.isAir()
                            || northState.isAir() || southState.isAir();
                    boolean topFloor = exposed && upState.is(Blocks.WATER);
                    boolean underGrass = upState.is(grassState.getBlock());

                    boolean shouldReplace = exposed || blend > 0.65f;
                    if (!shouldReplace) continue;

                    float threshold = Mth.lerp(0.65f, hash(wx, wz, y + 999), edgeNoise);
                    if (threshold > replaceChance) continue;

                    BlockState material;
                    if (channelArr[idx] && y == shaped) {
                        material = grassState;
                    } else if (channelArr[idx] && y >= shaped - 3) {
                        material = mossState;
                    } else if (topFloor && y == shaped) {
                        material = grassState;
                    } else if (underGrass) {
                        material = mossState;
                    } else {
                        material = gradientMaterial(y, wx, wz, grassState, mossState, slateState);
                    }

                    if (lanternState != null
                            && y >= -52 && y <= 20
                            && !topFloor
                            && exposed
                            && hash(wx, wz, y + 12345) < 0.025f) {
                        material = lanternState;
                    }

                    if (!cur.equals(material)) {
                        level.setBlock(pos.set(wx, y, wz), material, BLOCK_FLAGS);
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
                if (blend < 0.28f) continue;
                if (channelArr[idx]) continue;

                if (shaftArr[idx]) {
                    if (remainsState == null) continue;
                    int top = -63;
                    for (int y = -63; y <= -55; y++) {
                        if (getChunkState(sections, minSectionY, lx, y, lz).is(riftRemainsBlock)) {
                            top = y;
                        }
                    }
                    if (top > -63) {
                        pos.set(wx, top + 1, wz);
                        placeAnemone(level, pos, anemoneBlock, random, 0.5f);
                        placeVoidKelp(level, pos, kelpBlock, random, 0.35f);
                        placeTendril(level, pos, tendrilBlock, random, 0.4f);
                    }
                    continue;
                }

                int shaped = shapedArr[idx];
                if (shaped >= SEA_LEVEL || shaped < -63) continue;

                if (!getChunkState(sections, minSectionY, lx, shaped + 1, lz).is(Blocks.WATER)) continue;
                BlockState belowState = getChunkState(sections, minSectionY, lx, shaped, lz);
                boolean validSurface = belowState.is(grassState.getBlock())
                        || belowState.is(mossState.getBlock())
                        || belowState.is(slateState.getBlock())
                        || (remainsState != null && belowState.is(riftRemainsBlock));
                if (!validSurface) continue;

                pos.set(wx, shaped + 1, wz);
                float vegScale = Mth.clamp((blend - 0.28f) / 0.45f, 0.2f, 1.0f);
                if (shaped <= 20) {
                    placeAnemone(level, pos, anemoneBlock, random, 0.55f * vegScale);
                }
                placeVoidKelp(level, pos, kelpBlock, random, 0.45f * vegScale);
                if (shaped <= 28) {
                    placeTendril(level, pos, tendrilBlock, random, 0.45f * vegScale);
                }
                // Rare random Rift Salvage Crate on the seabed
                if (blend > 0.65f && riftCrateBlock != null && riftCrateBlock != Blocks.AIR
                        && random.nextFloat() < 0.004f) {
                    BlockState cs = riftCrateBlock.defaultBlockState();
                    if (cs.hasProperty(BlockStateProperties.WATERLOGGED)) {
                        cs = cs.setValue(BlockStateProperties.WATERLOGGED, true);
                    }
                    level.setBlock(pos, cs, BLOCK_FLAGS);
                }
            }
        }

        // ---------- Final pass: eliminate any remaining deep air pockets ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int idx = lz * 16 + lx;
                if (blendArr[idx] <= 0.01f) continue;
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int shaped = shapedArr[idx];
                boolean isShaft = shaftArr[idx];
                for (int y = -62; y <= SEA_LEVEL; y++) {
                    if (getChunkState(sections, minSectionY, lx, y, lz).isAir()) {
                        level.setBlock(pos.set(wx, y, wz), (isShaft || y > shaped) ? waterState : slateState, BLOCK_FLAGS);
                    }
                }
            }
        }

        return true;
    }

    private static BlockState getChunkState(LevelChunkSection[] sections, int minSectionY,
                                            int localX, int y, int localZ) {
        int idx = (y >> 4) - minSectionY;
        if (idx < 0 || idx >= sections.length) {
            return Blocks.AIR.defaultBlockState();
        }
        LevelChunkSection section = sections[idx];
        if (section == null || section.hasOnlyAir()) {
            return Blocks.AIR.defaultBlockState();
        }
        return section.getBlockState(localX, y & 15, localZ);
    }

    private static float smoothstep(float t) {
        return t * t * (3.0f - 2.0f * t);
    }

    /**
     * Returns 0.0f if (wx, wz) is outside desolate_rifts OR within RIM_MARGIN blocks
     * of any other biome, guaranteeing zero vertical cliffs across chunk borders where
     * adjacent vanilla chunks do not run this feature. Inside the rim, smoothly ramps
     * from 0.0 -> 1.0 using an organic radial distance estimate with a subtle noise warp.
     */
    private static float computeSeamlessBlend(boolean[] targetBiomeCache,
                                              int cacheMinQX, int cacheMinQZ, int cacheW,
                                              int wx, int wz) {
        if (!isTargetBiomeCached(targetBiomeCache, cacheMinQX, cacheMinQZ, cacheW, wx, wz)) {
            return 0.0f;
        }

        // Domain-warp distance slightly so the canyon rim curves organically
        float warp = fbm(wx * 0.05f, wz * 0.05f, 2, 9191) * 2.5f;

        float minDist = FULL_DEPTH_DIST + 4.0f;
        for (float[] dir : DIRS) {
            float dx = dir[0];
            float dz = dir[1];
            for (int r : SAMPLE_RADII) {
                int sx = Math.round(wx + dx * r);
                int sz = Math.round(wz + dz * r);
                if (!isTargetBiomeCached(targetBiomeCache, cacheMinQX, cacheMinQZ, cacheW, sx, sz)) {
                    if (r < minDist) {
                        minDist = r;
                    }
                    break;
                }
            }
            if (minDist <= RIM_MARGIN) {
                return 0.0f;
            }
        }

        float warpedDist = minDist + warp;
        float t = Mth.clamp((warpedDist - RIM_MARGIN) / (FULL_DEPTH_DIST - RIM_MARGIN), 0.0f, 1.0f);
        return smoothstep(t);
    }

    private static boolean isTargetBiomeCached(boolean[] cache, int cacheMinQX, int cacheMinQZ,
                                               int cacheW, int blockX, int blockZ) {
        int qx = blockX >> 2;
        int qz = blockZ >> 2;
        int lx = qx - cacheMinQX;
        int lz = qz - cacheMinQZ;
        int cacheH = cache.length / cacheW;
        if (lx < 0 || lx >= cacheW || lz < 0 || lz >= cacheH) {
            return false;
        }
        return cache[lz * cacheW + lx];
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
                || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.MUD)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE)
                || state.is(Blocks.RAW_COPPER_BLOCK)
                || state.is(Blocks.RAW_IRON_BLOCK)
                || state.is(Blocks.RAW_GOLD_BLOCK)
                || state.is(Blocks.SMOOTH_BASALT)
                || state.is(Blocks.BASALT)
                || state.is(Blocks.BLACKSTONE)
                || state.is(Blocks.AMETHYST_BLOCK)
                || state.is(Blocks.LAVA)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.CRYING_OBSIDIAN)
                || state.is(BlockTags.COAL_ORES)
                || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.GOLD_ORES)
                || state.is(BlockTags.REDSTONE_ORES)
                || state.is(BlockTags.LAPIS_ORES)
                || state.is(BlockTags.EMERALD_ORES)
                || state.is(BlockTags.DIAMOND_ORES);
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

    private static int findVanillaFloor(LevelChunkSection[] sections, int minSectionY,
                                        int localX, int localZ) {
        for (int y = SEA_LEVEL + 32; y >= -63; y--) {
            BlockState state = getChunkState(sections, minSectionY, localX, y, localZ);
            if (state.is(Blocks.WATER)) continue;
            if (state.isAir()) continue;
            if (state.is(Blocks.BEDROCK)) continue;
            if (isVanillaPlantOrIce(state)) continue;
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
        int baseX = pos.getX();
        int baseY = pos.getY();
        int baseZ = pos.getZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < height; i++) {
            int py = baseY + i;
            if (py >= KELP_CAP_Y) break;
            p.set(baseX, py, baseZ);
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
