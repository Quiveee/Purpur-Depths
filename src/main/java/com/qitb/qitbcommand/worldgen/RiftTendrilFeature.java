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

public class RiftTendrilFeature extends Feature<NoneFeatureConfiguration> {

    public RiftTendrilFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        Block tendrilBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_tendril"));
        Block riftRemainsBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_remains"));

        if (tendrilBlock == null || tendrilBlock == Blocks.AIR) return false;
        if (riftRemainsBlock == null || riftRemainsBlock == Blocks.AIR) return false;

        BlockState base = tendrilBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        int placed = 0;
        int attempts = 3 + random.nextInt(4);
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = origin.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            if (!isRiftFloor(level, pos.below(), riftRemainsBlock)) continue;
            level.setBlock(pos, base, 2);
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
