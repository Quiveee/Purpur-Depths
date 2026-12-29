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

public class RiftAnemoneFeature extends Feature<NoneFeatureConfiguration> {

    public RiftAnemoneFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        Block anemoneBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_anemone"));
        Block riftRemainsBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_remains"));

        if (anemoneBlock == null || anemoneBlock == Blocks.AIR) return false;

        BlockState base = anemoneBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        int placed = 0;
        int attempts = 4 + random.nextInt(4);
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            BlockState below = level.getBlockState(pos.below());
            boolean valid = below.is(Blocks.DEEPSLATE);
            if (!valid && riftRemainsBlock != null) {
                valid = below.is(riftRemainsBlock);
            }
            if (!valid) continue;
            level.setBlock(pos, base, 2);
            placed++;
        }
        return placed > 0;
    }
}
