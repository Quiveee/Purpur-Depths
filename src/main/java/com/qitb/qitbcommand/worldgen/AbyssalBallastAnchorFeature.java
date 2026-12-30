package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Full 16x16 column scan in desolate_rifts step 9 (vegetal_decoration).
 * Clamps upside-down Abyssal Ballast (facing=down) onto exposed undersides of
 * suspended structures (Sunken Rift Ships, Overgrown Rift Vaults, floating islands,
 * and other structural overhangs) throughout the current chunk's X/Z bounds.
 */
public class AbyssalBallastAnchorFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final int MAX_SCAN_Y = SEA_LEVEL + 24;
    private static final int MAX_PLACEMENTS_PER_CHUNK = 128;

    public AbyssalBallastAnchorFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int cx = (origin.getX() >> 4) << 4;
        int cz = (origin.getZ() >> 4) << 4;
        int minY = level.getMinBuildHeight() + 4;

        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.FACING, Direction.DOWN)
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);

        int placed = 0;
        for (int dx = 0; dx < 16 && placed < MAX_PLACEMENTS_PER_CHUNK; dx++) {
            for (int dz = 0; dz < 16 && placed < MAX_PLACEMENTS_PER_CHUNK; dz++) {
                int x = cx + dx;
                int z = cz + dz;

                for (int y = MAX_SCAN_Y; y >= minY && placed < MAX_PLACEMENTS_PER_CHUNK; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!isStructuralUnderside(level, pos, state)) {
                        continue;
                    }

                    BlockPos below = pos.below();
                    if (!isOpenWaterOrAir(level.getBlockState(below))) {
                        continue;
                    }

                    // Light clustering so it looks natural, not a solid carpet
                    if (random.nextFloat() < 0.72F) {
                        level.setBlock(below, ballast, 2);
                        placed++;
                    }
                }
            }
        }
        return placed > 0;
    }

    private static boolean isOpenWaterOrAir(BlockState state) {
        return state.isAir() || state.is(Blocks.WATER);
    }

    private static boolean isStructuralUnderside(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
            return false;
        }
        if (state.is(ModBlocks.ABYSSAL_BALLAST.get())
                || state.is(ModBlocks.RIFT_FLOATER.get())
                || state.is(ModBlocks.VOID_KELP.get())
                || state.is(ModBlocks.RIFT_TENDRIL.get())) {
            return false;
        }
        // Kelp, seagrass, coral fans, and other non-solid vegetation have no collision shape.
        if (state.getCollisionShape(level, pos).isEmpty()) {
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
