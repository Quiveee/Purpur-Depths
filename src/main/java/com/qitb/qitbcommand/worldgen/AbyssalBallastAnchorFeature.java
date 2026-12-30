package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Full 16x16 column scan in desolate_rifts step 9 (vegetal_decoration).
 * Clamps upside-down Abyssal Ballast (facing=down) onto the underside of any
 * floating terrain island, overhang, or floating Sunken Rift Ship.
 */
public class AbyssalBallastAnchorFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;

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
        for (int dx = 0; dx < 16 && placed < 16; dx += 2) {
            for (int dz = 0; dz < 16 && placed < 16; dz += 2) {
                int x = cx + dx;
                int z = cz + dz;

                for (int y = SEA_LEVEL - 2; y >= minY; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.WATER) || state.isAir()
                            || state.is(ModBlocks.ABYSSAL_BALLAST.get())
                            || state.is(ModBlocks.RIFT_FLOATER.get())
                            || state.is(ModBlocks.VOID_KELP.get())
                            || state.is(ModBlocks.RIFT_TENDRIL.get())) {
                        continue;
                    }
                    BlockPos below1 = pos.below();
                    BlockPos below2 = pos.below(2);
                    if (level.getBlockState(below1).is(Blocks.WATER)
                            && level.getBlockState(below2).is(Blocks.WATER)) {
                        // Light clustering so it looks natural, not a solid carpet
                        if (random.nextFloat() < 0.72F) {
                            level.setBlock(below1, ballast, 2);
                            placed++;
                        }
                        break;
                    }
                }
            }
        }
        return placed > 0;
    }
}
