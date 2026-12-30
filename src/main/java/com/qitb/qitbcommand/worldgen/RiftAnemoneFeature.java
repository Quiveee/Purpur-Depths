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

public class RiftAnemoneFeature extends Feature<NoneFeatureConfiguration> {

    public RiftAnemoneFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        Block anemoneBlock = ModBlocks.RIFT_ANEMONE.get();
        Block riftRemainsBlock = ModBlocks.RIFT_REMAINS.get();

        if (anemoneBlock == null || anemoneBlock == Blocks.AIR) return false;

        BlockState base = anemoneBlock.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.WATERLOGGED)) {
            base = base.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        int originX = origin.getX();
        int originY = origin.getY();
        int originZ = origin.getZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        int placed = 0;
        int attempts = 4 + random.nextInt(4);
        for (int i = 0; i < attempts; i++) {
            int px = originX + random.nextInt(5) - 2;
            int pz = originZ + random.nextInt(5) - 2;
            pos.set(px, originY, pz);
            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            pos.setY(originY - 1);
            BlockState below = level.getBlockState(pos);
            boolean valid = below.is(Blocks.DEEPSLATE);
            if (!valid && riftRemainsBlock != null) {
                valid = below.is(riftRemainsBlock);
            }
            if (!valid) continue;
            pos.setY(originY);
            level.setBlock(pos, base, 2);
            placed++;
        }
        return placed > 0;
    }
}
