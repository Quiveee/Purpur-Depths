package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.RiftAltarBlock;
import com.qitb.qitbcommand.TrenchPylonBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates the Rift Kraken's suspended Floating Island Arena:
 *  - Sculpted tapered rocky hull hovering underwater with open abyss below
 *  - Held aloft by large glowing clusters of Abyssal Ballast (Subnautica Ancient Floater style)
 *  - Rim surrounded by floating Rift Floaters (no floating Rift Tendrils)
 *  - Expanded combat deck with a raised rim ledge, glowing rift cracks, outer ruin pillars,
 *    and 6 anchor points around the rim for summoned arena tentacles
 *  - 4 dormant Trench Pylon pedestals + inner and outer weathered ruin pillars + center altar
 *
 * Generation is deterministic per 2048-block region cell and clipped to the current chunk:
 * every chunk overlapping an arena computes the same center and writes only its own columns,
 * so chunk generation order can never slice blocks off along a chunk border.
 */
public class KrakenArenaFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final double INNER_RADIUS = RiftKrakenArenaSavedData.ARENA_INNER_RADIUS;
    private static final double RIM_OUTER_RADIUS = RiftKrakenArenaSavedData.ARENA_RADIUS;
    private static final double RIM_LEDGE_WIDTH = 3.0D;
    // The 4 Trench Pylon pedestals sit at (±7, ±7), on a circle of radius sqrt(98).
    private static final double PYLON_RING_RADIUS = Math.sqrt(98.0D);

    private static final int PILLAR_CAPITAL_HEIGHT = 6;
    private static final int PILLAR_SHAFT_RADIUS = 4;
    private static final int PILLAR_RIB_RADIUS = 5;
    private static final int PILLAR_RING_INTERVAL = 9;
    private static final int PILLAR_PLINTH_HEIGHT = 8;
    private static final int PILLAR_MAX_RADIUS = PILLAR_RIB_RADIUS + (PILLAR_PLINTH_HEIGHT / 2);

    // One arena candidate site per 2048x2048 region cell. Candidates are searched in the
    // central 1024x1024 area (512..1536 inside the cell), which guarantees that arenas
    // in neighboring cells are always at least 1024 blocks apart (MIN_SEPARATION_SQ).
    private static final int REGION_SIZE = 1536;
    private static final int CANDIDATE_RANGE = 704;
    private static final int CANDIDATE_STEP = 64;
    private static final double MAX_CLEARANCE = 192.0D;
    private static final double MAX_ARENA_PLACEMENT_RADIUS = RIM_OUTER_RADIUS + 6.0D;

    private static final ResourceKey<Biome> TARGET_BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));

    private static final double[] DIR_X = new double[8];
    private static final double[] DIR_Z = new double[8];
    private static final double[] REQUIRED_BIOME_RADII = {RIM_OUTER_RADIUS, 36.0D};
    private static final double FALLBACK_BIOME_RADIUS = 18.0D;
    private static final int[][] CANDIDATE_OFFSETS = buildCandidateOffsets();

    private static final ConcurrentHashMap<SiteKey, Optional<ArenaSite>> SITE_CACHE =
            new ConcurrentHashMap<>();

    static {
        for (int i = 0; i < 8; i++) {
            double angle = (Math.PI * 2.0D * i) / 8.0D;
            DIR_X[i] = Math.cos(angle);
            DIR_Z[i] = Math.sin(angle);
        }
    }

    public KrakenArenaFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();

        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;

        int regionX = Math.floorDiv(origin.getX(), REGION_SIZE);
        int regionZ = Math.floorDiv(origin.getZ(), REGION_SIZE);
        ArenaSite site = resolveSite(level, ctx, regionX, regionZ);
        if (site == null) {
            return false;
        }

        int cx = site.centerX();
        int cz = site.centerZ();
        int arenaY = site.arenaY();
        double phase = site.phase();

        // Cheap chunk-level rejection so only chunks touching the arena do per-block work.
        int nearestX = Math.max(minX, Math.min(cx, minX + 15));
        int nearestZ = Math.max(minZ, Math.min(cz, minZ + 15));
        double nearDx = cx - nearestX;
        double nearDz = cz - nearestZ;
        if (nearDx * nearDx + nearDz * nearDz
                > MAX_ARENA_PLACEMENT_RADIUS * MAX_ARENA_PLACEMENT_RADIUS) {
            return false;
        }

        ServerLevel serverLevel = level.getLevel();
        RiftKrakenArenaSavedData data = RiftKrakenArenaSavedData.get(serverLevel);
        BlockPos center = new BlockPos(cx, arenaY, cz);
        if (!data.canPlaceAt(center)) {
            return false;
        }

        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState stone = ModBlocks.RIFT_STONE.get().defaultBlockState();
        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState moss = ModBlocks.RIFT_MOSS.get().defaultBlockState();
        BlockState remains = ModBlocks.RIFT_REMAINS.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
        BlockState tendril = ModBlocks.RIFT_TENDRIL.get().defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, true);
        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.FACING, Direction.DOWN)
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);
        BlockState floater = ModBlocks.RIFT_FLOATER.get().defaultBlockState();
        if (floater.hasProperty(BlockStateProperties.WATERLOGGED)) {
            floater = floater.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState pylonDormant = ModBlocks.TRENCH_PYLON.get().defaultBlockState()
                .setValue(TrenchPylonBlock.ACTIVE, false)
                .setValue(TrenchPylonBlock.WATERLOGGED, true);

        long seed = level.getSeed();
        int clearTop = Math.min(SEA_LEVEL - 1, arenaY + 12);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = minX + lx;
                int wz = minZ + lz;
                int dx = wx - cx;
                int dz = wz - cz;
                double dist = Math.sqrt(dx * dx + dz * dz);
                double angle = Math.atan2(dz, dx);
                double wobble = Math.sin(angle * 3.0D + phase) * 1.25D
                        + Math.cos(angle * 5.0D - phase * 0.7D) * 0.6D;
                double effDist = dist + wobble;

                if (effDist <= RIM_OUTER_RADIUS) {
                    // Clear space directly above the combat deck so it stays clean & readable
                    for (int y = arenaY + 1; y <= clearTop; y++) {
                        pos.set(wx, y, wz);
                        if (!level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, water, 2);
                        }
                    }

                    boolean rimLedge = effDist > RIM_OUTER_RADIUS - RIM_LEDGE_WIDTH;
                    boolean riftCrack = isRiftCrack(dist, angle, phase);

                    // Surface deck material
                    BlockState floorBlock;
                    if (Math.abs(dist - 3.2D) < 0.7D) {
                        floorBlock = (dx == 0 || dz == 0) ? bulb : slate;
                    } else if (dist < 2.2D) {
                        floorBlock = slate;
                    } else if (dist < 8.0D) {
                        floorBlock = hash01(seed, wx, wz, 101) < 0.68F ? slate : stone;
                    } else if (effDist <= INNER_RADIUS) {
                        float r = hash01(seed, wx, wz, 102);
                        floorBlock = r < 0.48F ? stone : (r < 0.78F ? moss : slate);
                    } else {
                        floorBlock = hash01(seed, wx, wz, 103) < 0.55F ? stone : moss;
                    }
                    boolean floorIsBulb = floorBlock == bulb;
                    if (riftCrack && hash01(seed, wx, wz, 104) < 0.40F) {
                        floorBlock = bulb;
                        floorIsBulb = true;
                    }
                    // Subtle floor-ring inlay tracing the circle through the 4 pedestal sockets,
                    // with small bulb nodes at the cardinal midpoints so the blueprint reads at a glance.
                    if (Math.abs(dist - PYLON_RING_RADIUS) <= 0.62D) {
                        boolean cardinalNode = (Math.abs(dx) >= 9 && Math.abs(dz) <= 1)
                                || (Math.abs(dz) >= 9 && Math.abs(dx) <= 1);
                        if (cardinalNode) {
                            floorBlock = bulb;
                            floorIsBulb = true;
                        } else {
                            floorBlock = slate;
                            floorIsBulb = false;
                        }
                    }
                    level.setBlock(pos.set(wx, arenaY, wz), floorBlock, 2);

                    if (rimLedge) {
                        // Raised rim ledge ringing the expanded outer edge
                        BlockState ledgeBlock;
                        boolean ledgeIsBulb = false;
                        if (riftCrack && hash01(seed, wx, wz, 105) < 0.55F) {
                            ledgeBlock = bulb;
                            ledgeIsBulb = true;
                        } else {
                            float r = hash01(seed, wx, wz, 106);
                            ledgeBlock = r < 0.42F ? slate : (r < 0.78F ? stone : moss);
                        }
                        level.setBlock(pos.set(wx, arenaY + 1, wz), ledgeBlock, 2);
                        if (riftCrack && !ledgeIsBulb && hash01(seed, wx, wz, 107) < 0.45F) {
                            level.setBlock(pos.set(wx, arenaY + 2, wz), tendril, 2);
                        }
                    } else if (riftCrack && !floorIsBulb && hash01(seed, wx, wz, 108) < 0.72F) {
                        level.setBlock(pos.set(wx, arenaY + 1, wz), tendril, 2);
                    }

                    // Sculpted tapered rocky hull underneath the island
                    double norm = Math.min(1.0D, effDist / RIM_OUTER_RADIUS);
                    int depth = Math.max(1, (int) Math.round(
                            (1.0D - norm * norm) * 8.0D + hash01(seed, wx, wz, 109) * 1.6D));
                    for (int d = 1; d <= depth; d++) {
                        level.setBlock(pos.set(wx, arenaY - d, wz), (d <= 2) ? stone : slate, 2);
                    }

                    // Latch Abyssal Ballast underneath the hull belly & rim to hold it up
                    pos.set(wx, arenaY - depth - 1, wz);
                    if (pos.getY() > 8 && level.getBlockState(pos).is(Blocks.WATER)) {
                        boolean bellyRing = (Math.abs(effDist - 5.0D) < 1.2D
                                || Math.abs(effDist - 12.0D) < 1.5D
                                || Math.abs(effDist - 19.5D) < 1.6D);
                        boolean centerAnchor = dist < 2.2D
                                && hash01(seed, wx, wz, 110) < 0.45F;
                        if (centerAnchor || (bellyRing && hash01(seed, wx, wz, 111) < 0.27F)) {
                            level.setBlock(pos, ballast, 2);
                        }
                    }
                } else if (effDist <= RIM_OUTER_RADIUS + 3.5D) {
                    // Scatter floating Rift Floaters around the outer island edge (strictly in water)
                    if (hash01(seed, wx, wz, 201) < 0.11F) {
                        int fy = arenaY + (int) (hash01(seed, wx, wz, 202) * 5.0F) - 2;
                        if (fy < SEA_LEVEL - 3) {
                            pos.set(wx, fy, wz);
                            if (level.getBlockState(pos).is(Blocks.WATER)) {
                                level.setBlock(pos, floater, 2);
                            }
                        }
                    }
                }
            }
        }

        // Structural support pillar directly beneath the center of the arena bowl
        placeSupportPillar(level, pos, minX, minZ, cx, cz, arenaY, phase, seed, stone, slate, bulb);

        // 4 raised dormant Trench Pylon pedestals (fixed ring sockets) on diagonal axes
        int[][] pylonOffsets = {{7, 7}, {7, -7}, {-7, 7}, {-7, -7}};
        for (int[] off : pylonOffsets) {
            int px = cx + off[0];
            int pz = cz + off[1];
            if (!inChunk(px, pz, minX, minZ)) {
                continue;
            }
            level.setBlock(pos.set(px, arenaY, pz), slate, 2);
            level.setBlock(pos.set(px, arenaY + 1, pz), slate, 2);
            level.setBlock(pos.set(px, arenaY + 2, pz), pylonDormant, 2);
        }

        // 6 weathered ruin pillars ringing the inner combat circle
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0D * i) / 6.0D + 0.25D;
            int px = cx + (int) Math.round(Math.cos(ang) * (INNER_RADIUS + 1.5D));
            int pz = cz + (int) Math.round(Math.sin(ang) * (INNER_RADIUS + 1.5D));
            if (!inChunk(px, pz, minX, minZ)) {
                continue;
            }
            // Guarantee a solid footing even where the rim ledge wobble dips.
            level.setBlock(pos.set(px, arenaY + 1, pz), slate, 2);
            int height = 3 + (int) (hash01(seed, px, pz, 301) * 4.0F);
            for (int h = 1; h <= height; h++) {
                BlockState b = (h == height && hash01(seed, px, pz, 310 + h) < 0.65F) ? bulb
                        : (h % 2 == 0 ? slate : stone);
                level.setBlock(pos.set(px, arenaY + 1 + h, pz), b, 2);
            }
        }

        // 8 tall outer pillars standing on the expanded rim ledge
        int outerPillarCount = 8;
        for (int i = 0; i < outerPillarCount; i++) {
            double ang = (Math.PI * 2.0D * i) / outerPillarCount + Math.PI / 8.0D;
            int px = cx + (int) Math.round(Math.cos(ang) * (RIM_OUTER_RADIUS - 2.5D));
            int pz = cz + (int) Math.round(Math.sin(ang) * (RIM_OUTER_RADIUS - 2.5D));
            if (!inChunk(px, pz, minX, minZ)) {
                continue;
            }
            level.setBlock(pos.set(px, arenaY + 1, pz), remains, 2);
            int height = 4 + (int) (hash01(seed, px, pz, 401) * 4.0F);
            for (int h = 1; h <= height; h++) {
                BlockState b;
                if (h == height && hash01(seed, px, pz, 410 + h) < 0.55F) {
                    b = bulb;
                } else if (h == height - 1 && hash01(seed, px, pz, 430 + h) < 0.35F) {
                    b = moss;
                } else {
                    b = hash01(seed, px, pz, 450 + h) < 0.55F ? slate : stone;
                }
                level.setBlock(pos.set(px, arenaY + 1 + h, pz), b, 2);
            }
        }

        // Center Rift Altar — offers a Rift Core to summon the anchored Rift Kraken
        if (inChunk(cx, cz, minX, minZ)) {
            pos.set(cx, arenaY + 1, cz);
            level.setBlock(pos.setY(arenaY), slate, 2);
            pos.setY(arenaY + 1);
            BlockState altarState = ModBlocks.RIFT_ALTAR.get().defaultBlockState()
                    .setValue(RiftAltarBlock.ACTIVE, false)
                    .setValue(RiftAltarBlock.WATERLOGGED,
                            level.getFluidState(pos).isSourceOfType(
                                    net.minecraft.world.level.material.Fluids.WATER)
                                    || pos.getY() < SEA_LEVEL);
            level.setBlock(pos, altarState, 2);
            data.markAltarPlaced(center);
        }

        // Overgrown Rift Vault chamber embedded at the exact center of the four Trench
        // Pylon pedestals, directly beneath the arena deck so the deck, altar and pylon
        // pedestals stay intact while the vault forms one cohesive site with the arena.
        int vaultCenterY = arenaY - 8;
        Direction[] vaultDoorDirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        Direction vaultDoorDir = vaultDoorDirs[Math.floorMod(
                (int) (hash01(seed, cx, cz, 909) * 4.0F), vaultDoorDirs.length)];
        OvergrownRiftVaultFeature.buildEmbeddedVault(level, cx, vaultCenterY, cz,
                minX, minZ, vaultDoorDir);
        if (inChunk(cx, cz, minX, minZ)) {
            RiftVaultSavedData.get(serverLevel).recordVault(new BlockPos(cx, vaultCenterY, cz));
        }

        // Record the center as soon as any of its chunks generates; recordArena dedupes.
        data.recordArena(center);
        return true;
    }

    private ArenaSite resolveSite(WorldGenLevel level, FeaturePlaceContext<NoneFeatureConfiguration> ctx,
                                  int regionX, int regionZ) {
        long seed = level.getSeed();
        SiteKey key = new SiteKey(seed, level.getLevel().dimension(), regionX, regionZ);
        if (SITE_CACHE.size() > 8192) {
            SITE_CACHE.clear();
        }
        return SITE_CACHE.computeIfAbsent(key,
                k -> Optional.ofNullable(computeSite(level, ctx, regionX, regionZ, seed))).orElse(null);
    }

    private static ArenaSite computeSite(WorldGenLevel level, FeaturePlaceContext<NoneFeatureConfiguration> ctx,
                                         int regionX, int regionZ, long seed) {
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        int qy = QuartPos.fromBlock(SEA_LEVEL);

        int cellCenterX = regionX * REGION_SIZE + REGION_SIZE / 2;
        int cellCenterZ = regionZ * REGION_SIZE + REGION_SIZE / 2;

        // First pass: strict full-arena footprint (center + radii 24 and 36).
        CandidateChoice best = findBestCandidate(biomeSource, sampler, qy, cellCenterX, cellCenterZ, true);
        if (best == null) {
            // Fallback: slightly narrower basins still fit the arena when its center and
            // radius-18 ring are inside desolate_rifts; pick the highest-clearance site.
            best = findBestCandidate(biomeSource, sampler, qy, cellCenterX, cellCenterZ, false);
        }
        if (best == null) {
            return null;
        }

        RandomState randomState = level.getLevel().getChunkSource().randomState();
        int sumY = 0;
        int samples = 0;
        for (int dx = -24; dx <= 24; dx += 8) {
            for (int dz = -24; dz <= 24; dz += 8) {
                sumY += ctx.chunkGenerator().getBaseHeight(best.centerX() + dx, best.centerZ() + dz,
                        Heightmap.Types.OCEAN_FLOOR_WG, level.getLevel(), randomState);
                samples++;
            }
        }
        int avgFloor = sumY / Math.max(1, samples);
        // Position the floating arena clearly suspended underwater with open space beneath
        int arenaY = Math.max(24, Math.min(SEA_LEVEL - 14, avgFloor + 10));
        double phase = hash01(seed, best.centerX(), best.centerZ(), 7) * Math.PI * 2.0D;
        return new ArenaSite(best.centerX(), best.centerZ(), arenaY, phase);
    }

    private static CandidateChoice findBestCandidate(BiomeSource biomeSource, Climate.Sampler sampler,
                                                     int qy, int cellCenterX, int cellCenterZ, boolean strict) {
        CandidateChoice best = null;
        double requiredRadius = strict ? 36.0D : FALLBACK_BIOME_RADIUS;
        for (int[] off : CANDIDATE_OFFSETS) {
            int cx = cellCenterX + off[0];
            int cz = cellCenterZ + off[1];
            boolean inside = strict
                    ? isArenaSiteInBiome(biomeSource, sampler, qy, cx, cz)
                    : isFallbackSiteInBiome(biomeSource, sampler, qy, cx, cz);
            if (!inside) {
                continue;
            }
            double clearance = measureBiomeClearance(biomeSource, sampler, qy, cx, cz, requiredRadius);
            if (best == null || clearance > best.clearance()) {
                best = new CandidateChoice(cx, cz, clearance);
            }
            if (clearance >= MAX_CLEARANCE) {
                break;
            }
        }
        return best;
    }

    private static boolean isArenaSiteInBiome(BiomeSource biomeSource, Climate.Sampler sampler,
                                              int qy, int cx, int cz) {
        if (!isTargetBiome(biomeSource, sampler, qy, cx, cz)) {
            return false;
        }
        for (double radius : REQUIRED_BIOME_RADII) {
            if (!isBiomeRingClear(biomeSource, sampler, qy, cx, cz, radius)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isFallbackSiteInBiome(BiomeSource biomeSource, Climate.Sampler sampler,
                                                 int qy, int cx, int cz) {
        return isTargetBiome(biomeSource, sampler, qy, cx, cz)
                && isBiomeRingClear(biomeSource, sampler, qy, cx, cz, FALLBACK_BIOME_RADIUS);
    }

    private static boolean isBiomeRingClear(BiomeSource biomeSource, Climate.Sampler sampler,
                                            int qy, int cx, int cz, double radius) {
        for (int i = 0; i < 8; i++) {
            int sx = cx + (int) Math.round(DIR_X[i] * radius);
            int sz = cz + (int) Math.round(DIR_Z[i] * radius);
            if (!isTargetBiome(biomeSource, sampler, qy, sx, sz)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns how far (in 4-block rings, capped at MAX_CLEARANCE) the target biome extends in
     * every compass direction around an already-validated candidate center.
     */
    private static double measureBiomeClearance(BiomeSource biomeSource, Climate.Sampler sampler,
                                                 int qy, int cx, int cz, double requiredRadius) {
        double clearance = requiredRadius;
        for (double radius = requiredRadius + 4.0D; ; radius += 4.0D) {
            double probe = Math.min(radius, MAX_CLEARANCE);
            if (probe <= clearance) {
                return clearance;
            }
            if (!isBiomeRingClear(biomeSource, sampler, qy, cx, cz, probe)) {
                return clearance;
            }
            clearance = probe;
            if (clearance >= MAX_CLEARANCE) {
                return MAX_CLEARANCE;
            }
        }
    }

    private static boolean isTargetBiome(BiomeSource biomeSource, Climate.Sampler sampler,
                                         int qy, int x, int z) {
        return biomeSource.getNoiseBiome(
                QuartPos.fromBlock(x), qy, QuartPos.fromBlock(z), sampler).is(TARGET_BIOME);
    }

    private static void placeSupportPillar(WorldGenLevel level, BlockPos.MutableBlockPos pos,
                                           int minX, int minZ, int cx, int cz, int arenaY,
                                           double phase, long seed,
                                           BlockState stone, BlockState slate, BlockState bulb) {
        int minSafeY = level.getMinBuildHeight() + 2;
        int capitalTopY = arenaY - 7;
        int capitalBottomY = capitalTopY - PILLAR_CAPITAL_HEIGHT + 1;

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int wx = minX + lx;
                int wz = minZ + lz;
                int dx = wx - cx;
                int dz = wz - cz;
                int adx = Math.abs(dx);
                int adz = Math.abs(dz);

                // Quick reject outside the widest stepped plinth footprint.
                if (!isInPlinthSlice(adx, adz, 1)) {
                    continue;
                }

                // Match the arena bowl's exact underside elevation for this column.
                double dist = Math.sqrt(dx * dx + dz * dz);
                double angle = Math.atan2(dz, dx);
                double wobble = Math.sin(angle * 3.0D + phase) * 1.25D
                        + Math.cos(angle * 5.0D - phase * 0.7D) * 0.6D;
                double effDist = dist + wobble;
                double norm = Math.min(1.0D, effDist / RIM_OUTER_RADIUS);
                int bowlDepth = Math.max(1, (int) Math.round(
                        (1.0D - norm * norm) * 8.0D + hash01(seed, wx, wz, 109) * 1.6D));
                int bowlBottomY = arenaY - bowlDepth;

                // Scan downward below the bowl until meeting solid non-water, non-replaceable terrain.
                int scanStartY = Math.min(capitalTopY, bowlBottomY - 1);
                if (scanStartY < minSafeY) {
                    continue;
                }
                int seabedY = minSafeY - 1;
                for (int y = scanStartY; y >= minSafeY; y--) {
                    pos.set(wx, y, wz);
                    if (isSolidPillarFoundation(level.getBlockState(pos))) {
                        seabedY = y;
                        break;
                    }
                }

                int columnTopY = Math.min(arenaY - 1, Math.max(capitalTopY, bowlBottomY - 1));
                for (int y = columnTopY; y > seabedY; y--) {
                    int capStep = capitalTopY - y;
                    int heightAboveBase = y - seabedY;

                    boolean inSealingFill = y > capitalTopY && isInCapitalSlice(adx, adz, 0);
                    boolean inCapital = capStep >= 0 && capStep < PILLAR_CAPITAL_HEIGHT
                            && isInCapitalSlice(adx, adz, capStep);
                    boolean inShaft = y < capitalBottomY && isInShaftSlice(adx, adz);
                    boolean inPlinth = heightAboveBase >= 1 && heightAboveBase <= PILLAR_PLINTH_HEIGHT
                            && isInPlinthSlice(adx, adz, heightAboveBase);

                    if (!inSealingFill && !inCapital && !inShaft && !inPlinth) {
                        continue;
                    }

                    pos.set(wx, y, wz);
                    if (inSealingFill && isSolidPillarFoundation(level.getBlockState(pos))) {
                        continue;
                    }

                    BlockState block;
                    if (inSealingFill) {
                        boolean outer = !isInCapitalSlice(adx + 1, adz, 0)
                                || !isInCapitalSlice(adx, adz + 1, 0);
                        block = outer ? slate : stone;
                    } else if (inCapital) {
                        boolean outer = !isInCapitalSlice(adx + 1, adz, capStep)
                                || !isInCapitalSlice(adx, adz + 1, capStep);
                        if (capStep == 2) {
                            block = outer ? bulb : slate;
                        } else if (capStep == 0 || capStep == 3 || capStep == 5) {
                            block = outer ? slate : stone;
                        } else {
                            boolean ribOrCorner = outer && (adx == 0 || adz == 0 || adx == adz);
                            block = ribOrCorner ? slate : stone;
                        }
                    } else if (inPlinth) {
                        boolean outer = !isInPlinthSlice(adx + 1, adz, heightAboveBase)
                                || !isInPlinthSlice(adx, adz + 1, heightAboveBase);
                        boolean cardinalNode = (adx == 0 || adz == 0) && outer && heightAboveBase == 6;
                        if (cardinalNode) {
                            block = bulb;
                        } else if (outer && (heightAboveBase % 2 == 0 || adx == 0 || adz == 0 || adx == adz)) {
                            block = slate;
                        } else {
                            block = stone;
                        }
                    } else {
                        boolean outer = !isInShaftSlice(adx + 1, adz)
                                || !isInShaftSlice(adx, adz + 1);
                        boolean accentRing = (capitalBottomY - y) % PILLAR_RING_INTERVAL == 0;
                        if (accentRing) {
                            block = outer ? bulb : slate;
                        } else {
                            int cheb = Math.max(adx, adz);
                            boolean rib = cheb == PILLAR_RIB_RADIUS && (adx == 0 || adz == 0);
                            boolean chamferCorner = adx + adz == PILLAR_SHAFT_RADIUS * 2 - 2
                                    && adx > 0 && adz > 0;
                            block = (rib || chamferCorner) ? slate : stone;
                        }
                    }

                    level.setBlock(pos, block, 2);
                }
            }
        }
    }

    private static boolean isSolidPillarFoundation(BlockState state) {
        return !state.isAir()
                && !state.is(Blocks.WATER)
                && !state.canBeReplaced()
                && state.getFluidState().isEmpty()
                && state.blocksMotion();
    }

    private static boolean isInChamferedOctagon(int adx, int adz, int radius, int chamfer) {
        int cheb = Math.max(adx, adz);
        return cheb <= radius && (adx + adz) <= (radius * 2 - chamfer);
    }

    private static boolean isInCapitalSlice(int adx, int adz, int capStep) {
        return switch (capStep) {
            case 0 -> isInChamferedOctagon(adx, adz, 8, 4);
            case 1 -> isInChamferedOctagon(adx, adz, 7, 3);
            case 2 -> isInChamferedOctagon(adx, adz, 7, 4);
            case 3 -> isInChamferedOctagon(adx, adz, 6, 3);
            case 4 -> isInChamferedOctagon(adx, adz, 5, 2);
            case 5 -> isInChamferedOctagon(adx, adz, 5, 3);
            default -> false;
        };
    }

    private static boolean isInShaftSlice(int adx, int adz) {
        if (isInChamferedOctagon(adx, adz, PILLAR_SHAFT_RADIUS, 2)) {
            return true;
        }
        return (adx == 0 && adz == PILLAR_RIB_RADIUS) || (adz == 0 && adx == PILLAR_RIB_RADIUS);
    }

    private static boolean isInPlinthSlice(int adx, int adz, int heightAboveBase) {
        int extra = (PILLAR_PLINTH_HEIGHT - heightAboveBase) / 2 + 1;
        int radius = PILLAR_RIB_RADIUS + extra;
        int chamfer = (extra >= 3) ? 4 : 3;
        return isInChamferedOctagon(adx, adz, radius, chamfer);
    }

    private static boolean inChunk(int x, int z, int minX, int minZ) {
        return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
    }

    private static int[][] buildCandidateOffsets() {
        List<int[]> offsets = new ArrayList<>();
        for (int dx = -CANDIDATE_RANGE; dx <= CANDIDATE_RANGE; dx += CANDIDATE_STEP) {
            for (int dz = -CANDIDATE_RANGE; dz <= CANDIDATE_RANGE; dz += CANDIDATE_STEP) {
                offsets.add(new int[]{dx, dz});
            }
        }
        offsets.sort(Comparator
                .comparingInt((int[] o) -> o[0] * o[0] + o[1] * o[1])
                .thenComparingInt(o -> o[0])
                .thenComparingInt(o -> o[1]));
        return offsets.toArray(new int[0][]);
    }

    private static float hash01(long seed, int x, int z, int salt) {
        long h = seed + 0x9E3779B97F4A7C15L;
        h ^= (long) x * 0xBF58476D1CE4E5B9L;
        h ^= (long) z * 0x94D049BB133111EBL;
        h ^= (long) salt * 0xD6E8FEB86659FD93L;
        h ^= (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27);
        h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return (int) (h >>> 40) / 16777216.0F;
    }

    private static boolean isRiftCrack(double dist, double angle, double phase) {
        if (dist < 4.5D || dist > RIM_OUTER_RADIUS - 1.0D) {
            return false;
        }
        // 6 jagged radial cracks reaching out toward the rim
        double sector = (Math.PI * 2.0D) / 6.0D;
        double rayOffset = Math.abs(Math.IEEEremainder(angle + phase * 0.35D, sector)) * dist;
        double wobble = Math.sin(dist * 0.62D + phase) * 0.85D
                + Math.sin(dist * 1.73D - phase * 0.6D) * 0.35D;
        double crackDist = Math.abs(rayOffset - Math.max(0.0D, wobble));
        if (crackDist <= 0.62D && Math.sin(dist * 1.25D + phase * 2.1D) > -0.82D) {
            return true;
        }
        // Broken glowing fracture ring near the outer rim
        double rimRing = Math.abs(dist - (RIM_OUTER_RADIUS - 1.8D));
        return rimRing < 0.55D && Math.sin(angle * 9.0D + phase * 1.7D) > 0.35D;
    }

    private record SiteKey(long seed, ResourceKey<Level> dimension, int regionX, int regionZ) {
    }

    private record ArenaSite(int centerX, int centerZ, int arenaY, double phase) {
    }

    private record CandidateChoice(int centerX, int centerZ, double clearance) {
    }
}
