package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.TrenchiteSpikeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates massive standalone bleached-white pillars (14–34 blocks tall, base radius 1–3)
 * with asymmetric stepped tapered forms in Krath, surrounded at their bases by clusters
 * of smaller trenchite_spike blocks. Never alters surrounding seabed terrain height.
 */
public class TrenchitePillarFeature extends Feature<NoneFeatureConfiguration> {
    private static final int BLOCK_FLAGS = 2;

    public TrenchitePillarFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos origin = ctx.origin();

        Block trenchite = ModBlocks.TRENCHITE.get();
        Block riftStone = ModBlocks.RIFT_STONE.get();
        Block ichrine = ModBlocks.ICHRINE.get();
        BlockState pillarState = ModBlocks.TRENCHITE_PILLAR_BLOCK.get().defaultBlockState();
        BlockState spikeState = ModBlocks.TRENCHITE_SPIKE.get().defaultBlockState()
                .setValue(TrenchiteSpikeBlock.WATERLOGGED, Boolean.TRUE);

        // Ignore incoming origin.getY() and scan downward from Y = 62 to Y = 12 for trenchite with water above (not ichrine)
        int targetY = -1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 62; y >= 12; y--) {
            pos.set(origin.getX(), y, origin.getZ());
            BlockState state = level.getBlockState(pos);
            if (state.is(trenchite) || state.is(riftStone)) {
                BlockPos abovePos = pos.above();
                BlockState aboveState = level.getBlockState(abovePos);
                if (aboveState.is(Blocks.WATER) && !aboveState.is(ichrine)) {
                    targetY = y;
                    break;
                }
            }
        }

        if (targetY < 0) {
            return false;
        }

        BlockPos seabedPos = new BlockPos(origin.getX(), targetY, origin.getZ());
        BlockPos basePos = seabedPos.above();

        int height = 14 + random.nextInt(21); // 14..34 blocks tall
        int baseRadius = 1 + random.nextInt(3); // 1..3 blocks base radius
        double angleBias = random.nextDouble() * Math.PI * 2.0;
        double leanX = (random.nextDouble() - 0.5) * 0.08;
        double leanZ = (random.nextDouble() - 0.5) * 0.08;

        int maxBuildY = level.getMaxBuildHeight() - 8;
        if (basePos.getY() + height >= maxBuildY) {
            height = Math.max(14, maxBuildY - basePos.getY() - 1);
            if (basePos.getY() + height >= maxBuildY) {
                return false;
            }
        }

        boolean placedAny = false;

        for (int dy = 0; dy < height; dy++) {
            double progress = (double) dy / Math.max(1, height - 1);
            int y = basePos.getY() + dy;

            // Slight organic drift as pillar rises
            int cx = basePos.getX() + (int) Math.round(leanX * dy);
            int cz = basePos.getZ() + (int) Math.round(leanZ * dy);

            // Taper smoothly from baseRadius down to a sharp single-block tip
            double layerRadius;
            if (progress > 0.88) {
                layerRadius = 0.2;
            } else if (progress > 0.65) {
                layerRadius = Math.max(0.55, baseRadius * (1.0 - progress) * 1.45);
            } else {
                layerRadius = baseRadius * (1.0 - progress * 0.72);
            }

            // Asymmetric stepped flare near bottom and random mid-height ledge shifts
            if (dy == 0) {
                layerRadius += 0.35;
            } else if (dy % 5 == 0 && progress < 0.75) {
                layerRadius -= 0.15;
            }

            int rCeil = (int) Math.ceil(layerRadius + 0.6);
            for (int dx = -rCeil; dx <= rCeil; dx++) {
                for (int dz = -rCeil; dz <= rCeil; dz++) {
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    // Asymmetric angular wobble for craggy ancient silhouette
                    double theta = Math.atan2(dz, dx);
                    double asym = 0.28 * Math.sin(theta * 2.0 + angleBias + dy * 0.18)
                            + 0.18 * Math.cos(theta * 3.0 - angleBias);
                    if (dy >= height - 2) {
                        if (dx != 0 || dz != 0) continue;
                    } else if (dist > layerRadius + asym) {
                        continue;
                    }

                    pos.set(cx + dx, y, cz + dz);
                    BlockState cur = level.getBlockState(pos);
                    if (cur.is(Blocks.WATER) || cur.isAir()) {
                        level.setBlock(pos, pillarState, BLOCK_FLAGS);
                        placedAny = true;

                        // Anchor overhanging outer base pixels down onto the seabed without changing surrounding terrain
                        if (dy == 0) {
                            for (int drop = 1; drop <= 3; drop++) {
                                pos.set(cx + dx, y - drop, cz + dz);
                                BlockState under = level.getBlockState(pos);
                                if (under.is(Blocks.WATER) || under.isAir()) {
                                    level.setBlock(pos, pillarState, BLOCK_FLAGS);
                                } else {
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!placedAny) {
            return false;
        }

        // Surround pillar base with a cluster of smaller trenchite_spike blocks (radius 3..6)
        int spikeCount = 4 + random.nextInt(5); // 4..8 spikes
        for (int i = 0; i < spikeCount; i++) {
            double ang = (Math.PI * 2.0 * i) / spikeCount + (random.nextDouble() - 0.5) * 0.7;
            double sr = 3.0 + random.nextDouble() * 3.0; // 3..6 radius
            int sx = basePos.getX() + (int) Math.round(Math.cos(ang) * sr);
            int sz = basePos.getZ() + (int) Math.round(Math.sin(ang) * sr);

            // Downward seabed scan for spike
            for (int sy = 62; sy >= 12; sy--) {
                pos.set(sx, sy, sz);
                BlockState state = level.getBlockState(pos);
                if (state.is(trenchite) || state.is(riftStone)) {
                    BlockPos abovePos = pos.above();
                    BlockState aboveState = level.getBlockState(abovePos);
                    if ((aboveState.is(Blocks.WATER) || aboveState.isAir()) && !aboveState.is(ichrine)) {
                        BlockPos spikePos = pos.above();
                        if (level.getBlockState(spikePos).is(Blocks.WATER) || level.getBlockState(spikePos).isAir()) {
                            level.setBlock(spikePos, spikeState, BLOCK_FLAGS);
                            break;
                        }
                    }
                }
            }
        }

        return true;
    }
}
