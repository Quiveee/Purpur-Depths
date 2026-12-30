package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Scans underwater columns inside desolate_rifts for floating undersides
 * (floating terrain islands, overhangs, or floating sunken ships) and attaches
 * glowing Abyssal Ballast blocks underneath them.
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

        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);

        int placed = 0;
        for (int i = 0; i < 18 && placed < 4; i++) {
            int x = cx + random.nextInt(16);
            int z = cz + random.nextInt(16);

            for (int y = SEA_LEVEL - 4; y >= 18; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.WATER) || state.isAir() || state.is(ModBlocks.ABYSSAL_BALLAST.get())) {
                    continue;
                }
                // Found a solid underside candidate — require at least 3 open water blocks beneath
                BlockPos below1 = pos.below();
                if (!level.getBlockState(below1).is(Blocks.WATER)) {
                    continue;
                }
                boolean deepOpen = true;
                for (int d = 2; d <= 3; d++) {
                    if (!level.getBlockState(pos.below(d)).is(Blocks.WATER)) {
                        deepOpen = false;
                        break;
                    }
                }
                if (deepOpen) {
                    level.setBlock(below1, ballast, 2);
                    placed++;
                    break;
                }
            }
        }
        return placed > 0;
    }
}
