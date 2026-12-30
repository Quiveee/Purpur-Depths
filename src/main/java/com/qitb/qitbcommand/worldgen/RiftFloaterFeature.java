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
import net.minecraft.world.level.levelgen.Heightmap;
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

        int x = origin.getX() + random.nextInt(16);
        int z = origin.getZ() + random.nextInt(16);
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        if (floorY <= level.getMinBuildHeight() + 4) {
            return false;
        }

        // Spawn 5..20 blocks above terrain, strictly underwater (never in air)
        int minY = floorY + 5;
        int maxY = Math.min(floorY + 20, seaLevel - 2);
        if (maxY < minY) {
            return false;
        }

        BlockState state = floater.defaultBlockState().setValue(RiftFloaterBlock.WATERLOGGED, Boolean.TRUE);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // Try up to 4 random heights in the allowed band so we find clear water
        for (int attempt = 0; attempt < 4; attempt++) {
            int y = (maxY == minY) ? minY : minY + random.nextInt(maxY - minY + 1);
            pos.set(x, y, z);

            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            pos.setY(y + 1);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            pos.setY(y - 1);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;

            // Light anti-clutter spacing check
            boolean crowded = false;
            for (int dx = -6; dx <= 6 && !crowded; dx += 2) {
                for (int dz = -6; dz <= 6 && !crowded; dz += 2) {
                    for (int dy = -4; dy <= 4; dy += 2) {
                        pos.set(x + dx, y + dy, z + dz);
                        if (level.getBlockState(pos).is(floater)) {
                            crowded = true;
                            break;
                        }
                    }
                }
            }
            if (crowded) return false;

            pos.set(x, y, z);
            level.setBlock(pos, state, 2);
            return true;
        }
        return false;
    }
}
