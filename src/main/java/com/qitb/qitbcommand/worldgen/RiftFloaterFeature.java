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
        int seaLevel = level.getSeaLevel();

        for (int attempt = 0; attempt < 4; attempt++) {
            int x = origin.getX() + random.nextInt(16);
            int z = origin.getZ() + random.nextInt(16);

            // Scan downward from just under sea level to locate solid seabed
            int floorY = Integer.MIN_VALUE;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, seaLevel - 2, z);
            while (cursor.getY() > level.getMinBuildHeight() + 3) {
                BlockState s = level.getBlockState(cursor);
                if (!s.is(Blocks.WATER) && !s.isAir() && s.isSolid()) {
                    floorY = cursor.getY();
                    break;
                }
                cursor.move(0, -1, 0);
            }
            if (floorY == Integer.MIN_VALUE) continue;

            // Strictly >= 5 open water blocks beneath (floorY+1..floorY+5)
            int minY = floorY + 6;
            int maxY = seaLevel - 2;
            if (maxY < minY) continue;

            int targetY = (maxY == minY) ? minY : minY + random.nextInt(maxY - minY + 1);
            BlockPos pos = new BlockPos(x, targetY, z);

            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            if (!level.getBlockState(pos.above()).is(Blocks.WATER)) continue;

            boolean clearBelow = true;
            for (int dy = 1; dy <= 5; dy++) {
                if (!level.getBlockState(pos.below(dy)).is(Blocks.WATER)) {
                    clearBelow = false;
                    break;
                }
            }
            if (!clearBelow) continue;

            // Anti-clutter spacing check
            boolean crowded = false;
            BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();
            for (int dx = -8; dx <= 8 && !crowded; dx += 2) {
                for (int dz = -8; dz <= 8 && !crowded; dz += 2) {
                    for (int dy = -4; dy <= 4; dy += 2) {
                        scan.set(x + dx, targetY + dy, z + dz);
                        if (level.getBlockState(scan).is(floater)) {
                            crowded = true;
                            break;
                        }
                    }
                }
            }
            if (crowded) continue;

            BlockState state = floater.defaultBlockState().setValue(RiftFloaterBlock.WATERLOGGED, Boolean.TRUE);
            level.setBlock(pos, state, 2);
            return true;
        }
        return false;
    }
}
