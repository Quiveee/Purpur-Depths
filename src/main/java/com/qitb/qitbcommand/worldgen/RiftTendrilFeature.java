package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class RiftTendrilFeature extends Feature<NoneFeatureConfiguration> {

    public RiftTendrilFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        Block tendrilBlock = ModBlocks.RIFT_TENDRIL.get();
        Block riftRemainsBlock = ModBlocks.RIFT_REMAINS.get();

        if (tendrilBlock == null || tendrilBlock == Blocks.AIR) return false;
        if (riftRemainsBlock == null || riftRemainsBlock == Blocks.AIR) return false;

        BlockState base = tendrilBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        int originX = origin.getX();
        int originY = origin.getY();
        int originZ = origin.getZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        int placed = 0;
        int attempts = 3 + random.nextInt(4);
        for (int i = 0; i < attempts; i++) {
            int px = originX + random.nextInt(7) - 3;
            int pz = originZ + random.nextInt(7) - 3;
            pos.set(px, originY, pz);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            pos.setY(originY - 1);
            if (!isRiftFloor(level, pos, riftRemainsBlock)) continue;
            pos.setY(originY);
            level.setBlock(pos, base, 2);
            placed++;
        }
        return placed > 0;
    }

    private static boolean isRiftFloor(WorldGenLevel level, BlockPos floorPos, Block riftRemainsBlock) {
        BlockState s = level.getBlockState(floorPos);
        if (s.is(riftRemainsBlock)) return true;
        return s.is(ModBlocks.RIFT_MOSS.get())
                || s.is(ModBlocks.RIFT_GRASS.get())
                || s.is(ModBlocks.RIFT_SLATE.get())
                || s.is(ModBlocks.RIFT_STONE.get());
    }
}
