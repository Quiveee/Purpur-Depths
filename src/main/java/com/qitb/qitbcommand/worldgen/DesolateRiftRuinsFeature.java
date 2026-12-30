package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Places rare abandoned sunken ruins inside Desolate Rifts:
 * - Broken stone/slate/moss pillars
 * - ~90% destroyed small house foundations with crumbling wall stubs and rubble
 */
public class DesolateRiftRuinsFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final int BLOCK_FLAGS = 2;

    public DesolateRiftRuinsFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int cx = origin.getX();
        int cz = origin.getZ();

        // Ensure the ruin sits comfortably inside desolate_rifts (no border clipping)
        ResourceKey<Biome> targetKey = ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        int qy = QuartPos.fromBlock(SEA_LEVEL);
        int[][] checks = {{0, 0}, {8, 0}, {-8, 0}, {0, 8}, {0, -8}};
        for (int[] off : checks) {
            if (!biomeSource.getNoiseBiome(
                    QuartPos.fromBlock(cx + off[0]),
                    qy,
                    QuartPos.fromBlock(cz + off[1]),
                    sampler).is(targetKey)) {
                return false;
            }
        }

        Block riftStone = ModBlocks.RIFT_STONE.get();
        Block riftMoss = ModBlocks.RIFT_MOSS.get();
        Block riftSlate = ModBlocks.RIFT_SLATE.get();
        Block riftGrass = ModBlocks.RIFT_GRASS.get();
        Block riftLantern = ModBlocks.RIFT_LANTERN_BULB.get();

        if (riftStone == null || riftStone == Blocks.AIR) return false;
        if (riftMoss == null || riftMoss == Blocks.AIR) return false;
        if (riftSlate == null || riftSlate == Blocks.AIR) return false;

        BlockState stone = riftStone.defaultBlockState();
        BlockState moss = riftMoss.defaultBlockState();
        BlockState slate = riftSlate.defaultBlockState();
        BlockState lantern = (riftLantern != null && riftLantern != Blocks.AIR)
                ? riftLantern.defaultBlockState() : moss;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int floorY = findSolidFloor(level, pos, cx, cz, riftStone, riftMoss, riftSlate, riftGrass);
        if (floorY < -52 || floorY > 28) return false;

        if (random.nextFloat() < 0.30f) {
            return placeRuinedPillars(level, pos, cx, floorY, cz, random, stone, moss, slate, lantern,
                    riftStone, riftMoss, riftSlate, riftGrass);
        } else {
            return placeDestroyedHouse(level, pos, cx, floorY, cz, random, stone, moss, slate, lantern,
                    riftStone, riftMoss, riftSlate, riftGrass);
        }
    }

    private static boolean placeRuinedPillars(WorldGenLevel level, BlockPos.MutableBlockPos pos,
            int cx, int baseY, int cz,
            RandomSource random, BlockState stone, BlockState moss, BlockState slate, BlockState lantern,
            Block bStone, Block bMoss, Block bSlate, Block bGrass) {
        int count = 2 + random.nextInt(3);
        int placed = 0;

        for (int i = 0; i < count; i++) {
            int px = cx + (i == 0 ? 0 : random.nextInt(9) - 4);
            int pz = cz + (i == 0 ? 0 : random.nextInt(9) - 4);
            int fy = findSolidFloor(level, pos, px, pz, bStone, bMoss, bSlate, bGrass);
            if (fy < -54 || fy > 30) continue;

            boolean wide = random.nextFloat() < 0.35f;
            int height = 3 + random.nextInt(5);

            if (wide) {
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        int colY = findSolidFloor(level, pos, px + dx, pz + dz, bStone, bMoss, bSlate, bGrass);
                        int colH = Math.max(1, height - random.nextInt(3));
                        fillColumn(level, pos, px + dx, Math.min(colY, fy), fy + colH, pz + dz,
                                random, stone, moss, slate, lantern, false);
                    }
                }
            } else {
                // Base pedestal foot
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) > 1) continue;
                        pos.set(px + dx, fy + 1, pz + dz);
                        if (isReplaceableWater(level, pos)) {
                            level.setBlock(pos, random.nextBoolean() ? slate : moss, BLOCK_FLAGS);
                        }
                    }
                }
                fillColumn(level, pos, px, fy, fy + height, pz, random, stone, moss, slate, lantern, true);
                // Scattered fallen pillar rubble nearby
                int rubble = 1 + random.nextInt(3);
                for (int r = 0; r < rubble; r++) {
                    int rx = px + random.nextInt(5) - 2;
                    int rz = pz + random.nextInt(5) - 2;
                    int ry = findSolidFloor(level, pos, rx, rz, bStone, bMoss, bSlate, bGrass);
                    if (ry >= -54 && ry <= 30) {
                        pos.set(rx, ry + 1, rz);
                        if (isReplaceableWater(level, pos)) {
                            level.setBlock(pos, random.nextFloat() < 0.55f ? stone : moss, BLOCK_FLAGS);
                        }
                    }
                }
            }
            placed++;
        }
        return placed > 0;
    }

    /**
     * ~90% destroyed small house: sunken stone/slate floor, ragged 1-3 block wall corners,
     * collapsed roof debris, and an occasional glowing lantern bulb nestled in the ruins.
     */
    private static boolean placeDestroyedHouse(WorldGenLevel level, BlockPos.MutableBlockPos pos,
            int cx, int baseY, int cz,
            RandomSource random, BlockState stone, BlockState moss, BlockState slate, BlockState lantern,
            Block bStone, Block bMoss, Block bSlate, Block bGrass) {
        int halfX = 2 + random.nextInt(2); // 5x5 or 7x7 footprint
        int halfZ = 2 + random.nextInt(2);

        // Anchor foundation down into the seabed so nothing floats
        for (int dx = -halfX; dx <= halfX; dx++) {
            for (int dz = -halfZ; dz <= halfZ; dz++) {
                int wx = cx + dx;
                int wz = cz + dz;
                int fy = findSolidFloor(level, pos, wx, wz, bStone, bMoss, bSlate, bGrass);
                if (fy < -56) continue;

                boolean isEdge = (Math.abs(dx) == halfX || Math.abs(dz) == halfZ);
                boolean isCorner = (Math.abs(dx) == halfX && Math.abs(dz) == halfZ);

                // Fill foundation under the footprint
                for (int y = Math.min(fy, baseY - 2); y <= baseY; y++) {
                    pos.set(wx, y, wz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.BEDROCK)) continue;
                    if (y < baseY || isEdge || random.nextFloat() < 0.65f) {
                        BlockState mat = pickRuinBlock(random, stone, moss, slate);
                        if (isEdge && y == baseY && random.nextFloat() < 0.5f) {
                            mat = slate;
                        }
                        level.setBlock(pos, mat, BLOCK_FLAGS);
                    }
                }

                // Ragged ~90% destroyed walls (only short broken stubs remain, taller near corners)
                if (isEdge) {
                    float surviveChance = isCorner ? 0.80f : 0.32f;
                    if (random.nextFloat() < surviveChance) {
                        int wallH = isCorner ? (2 + random.nextInt(3)) : (1 + random.nextInt(2));
                        for (int h = 1; h <= wallH; h++) {
                            pos.set(wx, baseY + h, wz);
                            if (!isReplaceableWater(level, pos)) break;
                            BlockState mat = (h == 1 && random.nextFloat() < 0.45f)
                                    ? slate : pickRuinBlock(random, stone, moss, slate);
                            level.setBlock(pos, mat, BLOCK_FLAGS);
                        }
                    }
                } else {
                    // Sparse collapsed rubble inside the house
                    if (random.nextFloat() < 0.16f) {
                        pos.set(wx, baseY + 1, wz);
                        if (isReplaceableWater(level, pos)) {
                            level.setBlock(pos, pickRuinBlock(random, stone, moss, slate), BLOCK_FLAGS);
                        }
                    }
                }
            }
        }

        // Single glowing lantern bulb tucked in the ruined corner
        int lx = cx + (random.nextBoolean() ? halfX - 1 : -(halfX - 1));
        int lz = cz + (random.nextBoolean() ? halfZ - 1 : -(halfZ - 1));
        pos.set(lx, baseY + 1, lz);
        if (isReplaceableWater(level, pos)) {
            level.setBlock(pos, lantern, BLOCK_FLAGS);
        }

        // Occasional waterlogged Rift Salvage Crate tucked inside destroyed houses
        if (true) { // 100% guaranteed crate in every destroyed house
            Block riftCrate = ModBlocks.RIFT_SALVAGE_CRATE.get();
            if (riftCrate != null && riftCrate != Blocks.AIR) {
                pos.set(cx, baseY + 1, cz);
                if (isReplaceableWater(level, pos)) {
                    BlockState cs = riftCrate.defaultBlockState();
                    if (cs.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) {
                        cs = cs.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true);
                    }
                    level.setBlock(pos, cs, BLOCK_FLAGS);
                }
            }
        }

        return true;
    }

    private static void fillColumn(WorldGenLevel level, BlockPos.MutableBlockPos pos,
            int x, int bottomY, int topY, int z,
            RandomSource random, BlockState stone, BlockState moss, BlockState slate,
            BlockState lantern, boolean allowLantern) {
        for (int y = bottomY; y <= topY; y++) {
            pos.set(x, y, z);
            BlockState cur = level.getBlockState(pos);
            if (cur.is(Blocks.BEDROCK)) continue;
            BlockState mat;
            if (y == bottomY + 1) {
                mat = slate;
            } else if (allowLantern && y == topY - 1 && random.nextFloat() < 0.30f) {
                mat = lantern;
            } else if (y == topY && random.nextFloat() < 0.55f) {
                mat = moss;
            } else {
                mat = pickRuinBlock(random, stone, moss, slate);
            }
            level.setBlock(pos, mat, BLOCK_FLAGS);
        }
    }

    private static BlockState pickRuinBlock(RandomSource random, BlockState stone, BlockState moss, BlockState slate) {
        float r = random.nextFloat();
        if (r < 0.50f) return stone;
        if (r < 0.78f) return moss;
        return slate;
    }

    private static boolean isReplaceableWater(WorldGenLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.is(Blocks.WATER) || s.isAir() || s.canBeReplaced();
    }

    private static int findSolidFloor(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z,
            Block bStone, Block bMoss, Block bSlate, Block bGrass) {
        for (int y = SEA_LEVEL - 4; y >= -58; y--) {
            BlockState s = level.getBlockState(pos.set(x, y, z));
            if (s.is(Blocks.WATER) || s.isAir() || s.is(Blocks.BEDROCK)) continue;
            if (s.is(bStone) || s.is(bMoss) || s.is(bSlate) || (bGrass != null && s.is(bGrass))
                    || s.is(Blocks.DEEPSLATE) || s.is(Blocks.STONE)) {
                return y;
            }
        }
        return -63;
    }
}
