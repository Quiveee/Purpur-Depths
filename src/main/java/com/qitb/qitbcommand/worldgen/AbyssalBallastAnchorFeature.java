package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Clamps upside-down Abyssal Ballast (facing=down) onto exposed undersides of
 * suspended structures (Sunken Rift Ships, Overgrown Rift Vaults, floating islands,
 * arenas, and vanilla structures) throughout the current chunk's X/Z bounds.
 *
 * Performance: structure starts/references and custom-feature palette markers are checked
 * first; chunks without any suspended structure exit immediately without any column scan.
 * When present, scanning is clamped to the structure's Y bounds (+1 block margin), reads
 * directly from ChunkAccess sections (skipping air/water-only sections), and uses one
 * reusable MutableBlockPos.
 */
public class AbyssalBallastAnchorFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final int MAX_SCAN_Y = SEA_LEVEL + 24;
    private static final int MAX_PLACEMENTS_PER_CHUNK = 128;
    private static final int STRUCTURE_Y_MARGIN = 1;
    private static final int CUSTOM_MARKER_Y_MARGIN = 16;
    private static final int RIFT_REMAINS_NATURAL_MAX_SECTION_Y = -4; // sections below y=-64..-49 (natural remains only at y<=-59)

    public AbyssalBallastAnchorFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        ChunkAccess chunk = level.getChunk(chunkX, chunkZ);

        int hardMinY = level.getMinBuildHeight() + 4;
        int hardMaxY = MAX_SCAN_Y;

        int scanMinY = Integer.MAX_VALUE;
        int scanMaxY = Integer.MIN_VALUE;
        boolean hasEvidence = false;

        // 1) Vanilla/registered structure starts anchored in this chunk.
        boolean unresolvedReference = false;
        for (StructureStart start : chunk.getAllStarts().values()) {
            if (start == null || !start.isValid()) {
                continue;
            }
            BoundingBox box = start.getBoundingBox();
            if (box == null || !box.intersects(minX, minZ, minX + 15, minZ + 15)) {
                continue;
            }
            hasEvidence = true;
            scanMinY = Math.min(scanMinY, Math.max(hardMinY, box.minY() - STRUCTURE_Y_MARGIN));
            scanMaxY = Math.max(scanMaxY, Math.min(hardMaxY, box.maxY() + STRUCTURE_Y_MARGIN));
        }

        // 2) Structure references pointing at starts in nearby chunks that overlap this chunk.
        for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
            LongSet refs = entry.getValue();
            if (refs == null || refs.isEmpty()) {
                continue;
            }
            LongIterator it = refs.iterator();
            while (it.hasNext()) {
                long refPos = it.nextLong();
                int refChunkX = ChunkPos.getX(refPos);
                int refChunkZ = ChunkPos.getZ(refPos);
                if (!level.hasChunk(refChunkX, refChunkZ)) {
                    // Reference is evidence of a nearby intersecting structure; fall back to full range.
                    hasEvidence = true;
                    unresolvedReference = true;
                    continue;
                }
                ChunkAccess refChunk = level.getChunk(refChunkX, refChunkZ);
                StructureStart refStart = refChunk.getStartForStructure(entry.getKey());
                if (refStart == null || !refStart.isValid()) {
                    continue;
                }
                BoundingBox box = refStart.getBoundingBox();
                if (box == null || !box.intersects(minX, minZ, minX + 15, minZ + 15)) {
                    continue;
                }
                hasEvidence = true;
                scanMinY = Math.min(scanMinY, Math.max(hardMinY, box.minY() - STRUCTURE_Y_MARGIN));
                scanMaxY = Math.max(scanMaxY, Math.min(hardMaxY, box.maxY() + STRUCTURE_Y_MARGIN));
            }
        }

        // 3) Custom features are not registered structures, so detect them via unique palette markers.
        LevelChunkSection[] sections = chunk.getSections();
        Block vaultBrick = ModBlocks.RIFT_VAULT_BRICK.get();
        Block vaultLock = ModBlocks.VAULT_SEAL_LOCK.get();
        Block vaultRelic = ModBlocks.VAULT_RELIC_CRATE.get();
        Block relayCrate = ModBlocks.RIFT_RELAY_CRATE.get();
        Block riftAltar = ModBlocks.RIFT_ALTAR.get();
        Block trenchPylon = ModBlocks.TRENCH_PYLON.get();
        Block riftStone = ModBlocks.RIFT_STONE.get();
        Block riftRemains = ModBlocks.RIFT_REMAINS.get();
        Predicate<BlockState> customMarker = state -> {
            Block b = state.getBlock();
            return b == vaultBrick || b == vaultLock || b == vaultRelic || b == relayCrate
                    || b == riftAltar || b == trenchPylon || b == riftStone
                    || b == Blocks.DEEPSLATE_TILE_STAIRS || b == Blocks.DEEPSLATE_TILE_SLAB
                    || b == Blocks.NETHER_BRICK_FENCE || b == Blocks.WARPED_TRAPDOOR
                    || b == Blocks.WARPED_DOOR;
        };
        Predicate<BlockState> remainsMarker = state -> state.is(riftRemains);

        int minSectionY = chunk.getMinSection();
        boolean customFound = false;
        int customMinY = Integer.MAX_VALUE;
        int customMaxY = Integer.MIN_VALUE;
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            int sectionY = minSectionY + i;
            boolean marker = section.maybeHas(customMarker);
            // Natural rift remains only appear near bedrock (y=-63..-59); above that they mark islands/arenas.
            if (!marker && sectionY > RIFT_REMAINS_NATURAL_MAX_SECTION_Y) {
                marker = section.maybeHas(remainsMarker);
            }
            if (!marker) {
                continue;
            }
            customFound = true;
            int sectionMinBlockY = sectionY << 4;
            customMinY = Math.min(customMinY, sectionMinBlockY - CUSTOM_MARKER_Y_MARGIN);
            customMaxY = Math.max(customMaxY, sectionMinBlockY + 15 + CUSTOM_MARKER_Y_MARGIN);
        }
        if (customFound) {
            hasEvidence = true;
            scanMinY = Math.min(scanMinY, Math.max(hardMinY, customMinY));
            scanMaxY = Math.max(scanMaxY, Math.min(hardMaxY, customMaxY));
        }

        if (!hasEvidence) {
            return false;
        }
        if (unresolvedReference) {
            scanMinY = hardMinY;
            scanMaxY = hardMaxY;
        }
        if (scanMinY > scanMaxY) {
            return false;
        }

        // Precompute which sections in the scan range contain any potential non-air/non-water block.
        boolean[] sectionHasSolid = new boolean[sections.length];
        int scanMinSectionIdx = chunk.getSectionIndex(scanMinY);
        int scanMaxSectionIdx = chunk.getSectionIndex(scanMaxY);
        for (int i = scanMinSectionIdx; i <= scanMaxSectionIdx && i < sections.length; i++) {
            if (i < 0) {
                continue;
            }
            LevelChunkSection section = sections[i];
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            sectionHasSolid[i] = section.maybeHas(
                    state -> !state.isAir() && !state.is(Blocks.WATER));
        }

        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.FACING, Direction.DOWN)
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        int placed = 0;
        for (int dx = 0; dx < 16 && placed < MAX_PLACEMENTS_PER_CHUNK; dx++) {
            int x = minX + dx;
            for (int dz = 0; dz < 16 && placed < MAX_PLACEMENTS_PER_CHUNK; dz++) {
                int z = minZ + dz;
                int localX = dx;
                int localZ = dz;

                for (int sectionIdx = scanMaxSectionIdx;
                     sectionIdx >= scanMinSectionIdx && sectionIdx >= 0 && placed < MAX_PLACEMENTS_PER_CHUNK;
                     sectionIdx--) {
                    if (!sectionHasSolid[sectionIdx]) {
                        continue;
                    }
                    LevelChunkSection section = sections[sectionIdx];
                    int sectionMaxY = Math.min(scanMaxY, ((minSectionY + sectionIdx) << 4) + 15);
                    int sectionMinY = Math.max(scanMinY, (minSectionY + sectionIdx) << 4);
                    for (int y = sectionMaxY; y >= sectionMinY && placed < MAX_PLACEMENTS_PER_CHUNK; y--) {
                        BlockState state = section.getBlockState(localX, y & 15, localZ);
                        if (!isPotentialStructuralBlock(state)) {
                            continue;
                        }
                        mutablePos.set(x, y, z);
                        if (state.getCollisionShape(level, mutablePos).isEmpty()) {
                            continue;
                        }
                        BlockState belowState = getSectionState(sections, minSectionY, localX, y - 1, localZ);
                        if (!isOpenWaterOrAir(belowState)) {
                            continue;
                        }
                        // Light clustering so it looks natural, not a solid carpet
                        if (random.nextFloat() < 0.72F) {
                            mutablePos.set(x, y - 1, z);
                            level.setBlock(mutablePos, ballast, 2);
                            placed++;
                        }
                    }
                }
            }
        }
        return placed > 0;
    }

    private static BlockState getSectionState(LevelChunkSection[] sections, int minSectionY,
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

    private static boolean isOpenWaterOrAir(BlockState state) {
        return state.isAir() || state.is(Blocks.WATER);
    }

    private static boolean isPotentialStructuralBlock(BlockState state) {
        if (state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
            return false;
        }
        if (state.is(ModBlocks.ABYSSAL_BALLAST.get())
                || state.is(ModBlocks.RIFT_FLOATER.get())
                || state.is(ModBlocks.VOID_KELP.get())
                || state.is(ModBlocks.RIFT_TENDRIL.get())) {
            return false;
        }
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.CORALS) || state.is(BlockTags.WALL_CORALS)) {
            return false;
        }
        return !isNaturalTerrain(state);
    }

    private static boolean isNaturalTerrain(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.MUD)
                || state.is(Blocks.PACKED_MUD)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.POINTED_DRIPSTONE)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.BASALT)
                || state.is(Blocks.BLACKSTONE)
                || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL)
                || state.is(Blocks.END_STONE)
                || state.is(Blocks.NETHERRACK);
    }
}
