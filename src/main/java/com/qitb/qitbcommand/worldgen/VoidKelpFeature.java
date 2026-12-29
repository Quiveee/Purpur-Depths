package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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

        Block kelpBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "void_kelp"));
        Block riftRemainsBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_remains"));

        if (kelpBlock == null || kelpBlock == Blocks.AIR) return false;
        if (riftRemainsBlock == null || riftRemainsBlock == Blocks.AIR) return false;

        BlockState base = kelpBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        if (!isRiftFloor(level, origin.below(), riftRemainsBlock)) return false;
        if (!level.getBlockState(origin).is(Blocks.WATER)) return false;

        int height = 2 + random.nextInt(5); // 2..6
        int placed = 0;
        for (int i = 0; i < height; i++) {
            BlockPos p = origin.above(i);
            if (p.getY() >= 50) break;
            if (!level.getBlockState(p).is(Blocks.WATER)) break;
            level.setBlock(p, base, 2);
            placed++;
        }
        return placed > 0;
    }

    private static boolean isRiftFloor(WorldGenLevel level, BlockPos floorPos, Block riftRemainsBlock) {
        BlockState s = level.getBlockState(floorPos);
        if (s.is(riftRemainsBlock)) return true;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        return id.getNamespace().equals("qitbcommand")
                && (id.getPath().equals("rift_moss")
                || id.getPath().equals("rift_grass")
                || id.getPath().equals("rift_slate")
                || id.getPath().equals("rift_stone"));
    }
}
