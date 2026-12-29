package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.RiftFloaterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class RiftFloaterFeature extends Feature<NoneFeatureConfiguration> {

    public RiftFloaterFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos origin = ctx.origin();
        Block floater = ModBlocks.RIFT_FLOATER.get();

        // Pick a floating height in the mid-water column of the trench
        int seaLevel = level.getSeaLevel();
        int x = origin.getX() + random.nextInt(12) - 6;
        int z = origin.getZ() + random.nextInt(12) - 6;

        // Scan upward from seabed to find the floor
        int floorY = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, seaLevel - 3, z);
        while (cursor.getY() > level.getMinBuildHeight() + 4) {
            BlockState s = level.getBlockState(cursor);
            if (!s.is(Blocks.WATER) && !s.isAir() && s.isSolid()) {
                floorY = cursor.getY();
                break;
            }
            cursor.move(0, -1, 0);
        }
        if (floorY == Integer.MIN_VALUE) return false;

        int minY = floorY + 6; // strictly >= 5 open water blocks beneath (floorY+1..floorY+5)
        int maxY = seaLevel - 4;
        if (maxY <= minY) return false;

        int targetY = minY + random.nextInt(Math.max(1, maxY - minY));
        BlockPos pos = new BlockPos(x, targetY, z);

        // Ensure open water at target, above, and all 5 blocks below
        if (!level.getBlockState(pos).is(Blocks.WATER)) return false;
        if (!level.getBlockState(pos.above()).is(Blocks.WATER)) return false;
        for (int dy = 1; dy <= 5; dy++) {
            if (!level.getBlockState(pos.below(dy)).is(Blocks.WATER)) {
                return false;
            }
        }

        // Anti-clutter spacing check inside current chunk neighborhood
        BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();
        for (int dx = -6; dx <= 6; dx += 2) {
            for (int dz = -6; dz <= 6; dz += 2) {
                for (int dy = -6; dy <= 6; dy += 2) {
                    scan.set(x + dx, targetY + dy, z + dz);
                    if (level.getBlockState(scan).is(floater)) {
                        return false;
                    }
                }
            }
        }

        BlockState state = floater.defaultBlockState().setValue(RiftFloaterBlock.WATERLOGGED, Boolean.TRUE);
        level.setBlock(pos, state, 2);
        return true;
    }
}
