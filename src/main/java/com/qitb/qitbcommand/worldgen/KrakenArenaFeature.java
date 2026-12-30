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
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates the Rift Kraken's suspended Floating Island Arena:
 *  - Sculpted tapered rocky hull hovering underwater with open abyss below
 *  - Held aloft by large glowing clusters of Abyssal Ballast (Subnautica Ancient Floater style)
 *  - Rim surrounded by floating Rift Floaters (no floating Rift Tendrils)
 *  - 4 dormant Trench Pylon pedestals + 6 weathered ruin pillars + center anchor ring
 */
public class KrakenArenaFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final double INNER_RADIUS = 12.0D;
    private static final double RIM_OUTER_RADIUS = 16.5D;

    public KrakenArenaFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int cx = origin.getX();
        int cz = origin.getZ();

        ResourceKey<Biome> targetKey = ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        int qy = QuartPos.fromBlock(SEA_LEVEL);
        int[][] checks = {{0, 0}, {28, 0}, {-28, 0}, {0, 28}, {0, -28}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}};
        for (int[] off : checks) {
            if (!biomeSource.getNoiseBiome(
                    QuartPos.fromBlock(cx + off[0]),
                    qy,
                    QuartPos.fromBlock(cz + off[1]),
                    sampler).is(targetKey)) {
                return false;
            }
        }

        int sumY = 0;
        int samples = 0;
        for (int dx = -12; dx <= 12; dx += 6) {
            for (int dz = -12; dz <= 12; dz += 6) {
                sumY += level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx + dx, cz + dz);
                samples++;
            }
        }
        int avgFloor = sumY / Math.max(1, samples);

        // Position the floating arena clearly suspended underwater with open space beneath
        int arenaY = Math.max(24, Math.min(SEA_LEVEL - 14, avgFloor + 10));
        BlockPos center = new BlockPos(cx, arenaY, cz);

        ServerLevel serverLevel = level.getLevel();
        RiftKrakenArenaSavedData data = RiftKrakenArenaSavedData.get(serverLevel);
        if (!data.canPlaceAt(center)) {
            return false;
        }

        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState stone = ModBlocks.RIFT_STONE.get().defaultBlockState();
        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState moss = ModBlocks.RIFT_MOSS.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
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

        int scan = (int) Math.ceil(RIM_OUTER_RADIUS + 4);
        double phase = random.nextDouble() * Math.PI * 2.0D;

        for (int dx = -scan; dx <= scan; dx++) {
            for (int dz = -scan; dz <= scan; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                double angle = Math.atan2(dz, dx);
                double wobble = Math.sin(angle * 3.0D + phase) * 1.25D
                        + Math.cos(angle * 5.0D - phase * 0.7D) * 0.6D;
                double effDist = dist + wobble;

                int wx = cx + dx;
                int wz = cz + dz;

                if (effDist <= RIM_OUTER_RADIUS) {
                    // Clear space directly above the combat deck so it stays clean & readable
                    int clearTop = Math.min(SEA_LEVEL - 1, arenaY + 11);
                    for (int y = arenaY + 1; y <= clearTop; y++) {
                        BlockPos cp = new BlockPos(wx, y, wz);
                        if (!level.getBlockState(cp).isAir()) {
                            level.setBlock(cp, water, 2);
                        }
                    }

                    // Surface deck material
                    BlockState floorBlock;
                    if (Math.abs(dist - 3.2D) < 0.7D) {
                        floorBlock = (dx == 0 || dz == 0) ? bulb : slate;
                    } else if (dist < 2.2D) {
                        floorBlock = slate;
                    } else if (dist < 8.0D) {
                        floorBlock = random.nextFloat() < 0.68F ? slate : stone;
                    } else if (effDist <= INNER_RADIUS) {
                        float r = random.nextFloat();
                        floorBlock = r < 0.48F ? stone : (r < 0.78F ? moss : slate);
                    } else {
                        floorBlock = random.nextFloat() < 0.55F ? stone : moss;
                    }
                    level.setBlock(new BlockPos(wx, arenaY, wz), floorBlock, 2);

                    // Sculpted tapered rocky hull underneath the island
                    double norm = Math.min(1.0D, effDist / RIM_OUTER_RADIUS);
                    int depth = Math.max(1, (int) Math.round((1.0D - norm * norm) * 6.5D + (random.nextFloat() * 1.4D)));
                    for (int d = 1; d <= depth; d++) {
                        BlockPos hp = new BlockPos(wx, arenaY - d, wz);
                        level.setBlock(hp, (d <= 2) ? stone : slate, 2);
                    }

                    // Latch Abyssal Ballast underneath the hull belly & rim to hold it up
                    BlockPos under = new BlockPos(wx, arenaY - depth - 1, wz);
                    if (under.getY() > 8 && level.getBlockState(under).is(Blocks.WATER)) {
                        boolean bellyRing = (Math.abs(effDist - 5.0D) < 1.2D || Math.abs(effDist - 11.5D) < 1.3D);
                        boolean centerAnchor = (dist < 2.2D && random.nextFloat() < 0.45F);
                        if (centerAnchor || (bellyRing && random.nextFloat() < 0.30F)) {
                            level.setBlock(under, ballast, 2);
                        }
                    }
                } else if (effDist <= RIM_OUTER_RADIUS + 3.5D) {
                    // Scatter floating Rift Floaters around the outer island edge (strictly in water)
                    if (random.nextFloat() < 0.11F) {
                        int fy = arenaY + random.nextInt(5) - 2;
                        if (fy < SEA_LEVEL - 3) {
                            BlockPos fp = new BlockPos(wx, fy, wz);
                            if (level.getBlockState(fp).is(Blocks.WATER)) {
                                level.setBlock(fp, floater, 2);
                            }
                        }
                    }
                }
            }
        }

        // 4 raised dormant Trench Pylon pedestals on diagonal axes
        int[][] pylonOffsets = {{7, 7}, {7, -7}, {-7, 7}, {-7, -7}};
        for (int[] off : pylonOffsets) {
            BlockPos plinth = new BlockPos(cx + off[0], arenaY + 1, cz + off[1]);
            level.setBlock(plinth.below(), slate, 2);
            level.setBlock(plinth, slate, 2);
            level.setBlock(plinth.above(), pylonDormant, 2);
        }

        // 6 weathered ruin pillars behind the combat ring
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0D * i) / 6.0D + 0.25D;
            int px = cx + (int) Math.round(Math.cos(ang) * 13.5D);
            int pz = cz + (int) Math.round(Math.sin(ang) * 13.5D);
            int height = 3 + random.nextInt(4);
            for (int h = 1; h <= height; h++) {
                BlockState b = (h == height && random.nextFloat() < 0.65F) ? bulb
                        : (h % 2 == 0 ? slate : stone);
                level.setBlock(new BlockPos(px, arenaY + h, pz), b, 2);
            }
        }

        // Center Rift Altar — offers a Rift Core to summon the anchored Rift Kraken
        BlockPos altarPos = new BlockPos(cx, arenaY + 1, cz);
        level.setBlock(altarPos.below(), slate, 2);
        BlockState altarState = ModBlocks.RIFT_ALTAR.get().defaultBlockState()
                .setValue(RiftAltarBlock.ACTIVE, false)
                .setValue(RiftAltarBlock.WATERLOGGED, level.getFluidState(altarPos).isSourceOfType(net.minecraft.world.level.material.Fluids.WATER)
                        || altarPos.getY() < SEA_LEVEL);
        level.setBlock(altarPos, altarState, 2);

        data.recordArena(center);
        data.markAltarPlaced(center);
        return true;
    }
}
