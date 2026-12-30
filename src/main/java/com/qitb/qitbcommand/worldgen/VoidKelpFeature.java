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

public class VoidKelpFeature extends Feature<NoneFeatureConfiguration> {

    public VoidKelpFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        Block kelpBlock = ModBlocks.VOID_KELP.get();
        Block riftRemainsBlock = ModBlocks.RIFT_REMAINS.get();

        if (kelpBlock == null || kelpBlock == Blocks.AIR) return false;
        if (riftRemainsBlock == null || riftRemainsBlock == Blocks.AIR) return false;

        BlockState base = kelpBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        int originX = origin.getX();
        int originY = origin.getY();
        int originZ = origin.getZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        pos.set(originX, originY - 1, originZ);
        if (!isRiftFloor(level, pos, riftRemainsBlock)) return false;
        pos.setY(originY);
        if (!level.getBlockState(pos).is(Blocks.WATER)) return false;

        int height = 2 + random.nextInt(5); // 2..6
        int placed = 0;
        for (int i = 0; i < height; i++) {
            int py = originY + i;
            if (py >= 50) break;
            pos.set(originX, py, originZ);
            if (!level.getBlockState(pos).is(Blocks.WATER)) break;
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
