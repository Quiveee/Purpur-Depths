package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.RiftBuoyBlock;
import com.qitb.qitbcommand.RiftTendrilBlock;
import com.qitb.qitbcommand.RiftVaultBrickBlock;
import com.qitb.qitbcommand.VoidKelpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates the Overgrown Rift Vault (1 per major desolate_rifts basin):
 *  - ENTIRE outer shell (walls, roof, floor, corners) built from unbreakable
 *    locked Rift Vault Brick so players cannot bypass the lock or boss
 *  - Automatically selects whichever cardinal side (N/S/E/W) faces the most
 *    open water for the Vault Seal Lock doorway, carving a clean short entry
 *    vestibule if a thin ridge sits in front of it
 */
public class OvergrownRiftVaultFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;

    public OvergrownRiftVaultFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int cx = origin.getX();
        int cz = origin.getZ();

        ResourceKey<Biome> targetKey = ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        int qy = QuartPos.fromBlock(SEA_LEVEL);
        if (!biomeSource.getNoiseBiome(QuartPos.fromBlock(cx), qy, QuartPos.fromBlock(cz), sampler).is(targetKey)) {
            return false;
        }

        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz);
        if (floorY > SEA_LEVEL - 10 || floorY < 16) {
            return false;
        }

        int rx = 6;
        int ry = 4;
        int rz = 6;
        int centerY = floorY + 2;
        BlockPos center = new BlockPos(cx, centerY, cz);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        ServerLevel serverLevel = level.getLevel();
        RiftVaultSavedData data = RiftVaultSavedData.get(serverLevel);
        if (!data.canPlaceAt(center)) {
            return false;
        }

        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState vaultBrick = ModBlocks.RIFT_VAULT_BRICK.get().defaultBlockState()
                .setValue(RiftVaultBrickBlock.UNLOCKED, false);
        BlockState vaultLock = ModBlocks.VAULT_SEAL_LOCK.get().defaultBlockState();
        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
        BlockState relicCrate = ModBlocks.VAULT_RELIC_CRATE.get().defaultBlockState();
        if (relicCrate.hasProperty(BlockStateProperties.WATERLOGGED)) {
            relicCrate = relicCrate.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState relayCrate = ModBlocks.RIFT_RELAY_CRATE.get().defaultBlockState();
        if (relayCrate.hasProperty(BlockStateProperties.WATERLOGGED)) {
            relayCrate = relayCrate.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState buoy = ModBlocks.RIFT_BUOY.get().defaultBlockState()
                .setValue(RiftBuoyBlock.WATERLOGGED, true);
        BlockState tendril = ModBlocks.RIFT_TENDRIL.get().defaultBlockState()
                .setValue(RiftTendrilBlock.WATERLOGGED, true);
        BlockState kelp = ModBlocks.VOID_KELP.get().defaultBlockState()
                .setValue(VoidKelpBlock.WATERLOGGED, true);

        // Pick the cardinal direction facing the MOST open water outside the vault!
        Direction doorDir = Direction.NORTH;
        int bestWaterScore = -1;
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            int score = 0;
            int wallDist = (dir.getAxis() == Direction.Axis.X ? rx : rz);
            for (int step = 1; step <= 6; step++) {
                for (int side = -1; side <= 1; side++) {
                    for (int dy = -2; dy <= 0; dy++) {
                        pos.set(
                                cx + dir.getStepX() * (wallDist + step) + dir.getClockWise().getStepX() * side,
                                centerY + dy,
                                cz + dir.getStepZ() * (wallDist + step) + dir.getClockWise().getStepZ() * side
                        );
                        if (level.getBlockState(pos).is(Blocks.WATER)) {
                            score++;
                        }
                    }
                }
            }
            if (score > bestWaterScore) {
                bestWaterScore = score;
                doorDir = dir;
            }
        }

        // Build full sealed outer shell out of unbreakable Rift Vault Brick
        int lockX = doorDir.getStepX() * rx;
        int lockZ = doorDir.getStepZ() * rz;

        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    pos.set(cx + dx, centerY + dy, cz + dz);
                    boolean onShell = Math.abs(dx) == rx || Math.abs(dy) == ry || Math.abs(dz) == rz;

                    if (onShell) {
                        if (dx == lockX && dz == lockZ && dy == -1) {
                            level.setBlock(pos, vaultLock, 2);
                        } else {
                            level.setBlock(pos, vaultBrick, 2);
                        }
                    } else {
                        level.setBlock(pos, water, 2);
                    }
                }
            }
        }

        // Carve a short open-water vestibule immediately in front of the Vault Seal Lock
        // so the door ALWAYS faces swimmable open space instead of Rift Slate!
        int wallDist = (doorDir.getAxis() == Direction.Axis.X ? rx : rz);
        for (int step = 1; step <= 4; step++) {
            for (int side = -1; side <= 1; side++) {
                for (int dy = -2; dy <= 0; dy++) {
                    pos.set(
                            cx + doorDir.getStepX() * (wallDist + step) + doorDir.getClockWise().getStepX() * side,
                            centerY + dy,
                            cz + doorDir.getStepZ() * (wallDist + step) + doorDir.getClockWise().getStepZ() * side
                    );
                    if (!level.getBlockState(pos).is(Blocks.WATER)) {
                        level.setBlock(pos, water, 2);
                    }
                }
            }
        }

        // Central Vault Relic altar
        pos.set(cx, centerY - ry + 1, cz);
        level.setBlock(pos, slate, 2);
        pos.setY(centerY - ry + 2);
        level.setBlock(pos, relicCrate, 2);

        // Two flanking Rift Relay Crates
        pos.set(cx - 3, centerY - ry + 1, cz);
        level.setBlock(pos, relayCrate, 2);
        pos.set(cx + 3, centerY - ry + 1, cz);
        level.setBlock(pos, relayCrate, 2);

        // Interior lighting & organic accents
        int accentY = centerY - ry + 1;
        pos.set(cx - 4, accentY, cz - 4);
        level.setBlock(pos, buoy, 2);
        pos.set(cx + 4, accentY, cz - 4);
        level.setBlock(pos, buoy, 2);
        pos.set(cx - 4, accentY, cz + 4);
        level.setBlock(pos, buoy, 2);
        pos.set(cx + 4, accentY, cz + 4);
        level.setBlock(pos, buoy, 2);

        int bulbY = centerY + ry - 1;
        pos.set(cx - 3, bulbY, cz - 3);
        level.setBlock(pos, bulb, 2);
        pos.set(cx + 3, bulbY, cz - 3);
        level.setBlock(pos, bulb, 2);
        pos.set(cx - 3, bulbY, cz + 3);
        level.setBlock(pos, bulb, 2);
        pos.set(cx + 3, bulbY, cz + 3);
        level.setBlock(pos, bulb, 2);

        for (int i = 0; i < 6; i++) {
            int fx = -4 + random.nextInt(9);
            int fz = -4 + random.nextInt(9);
            if (Math.abs(fx) <= 1 && Math.abs(fz) <= 1) continue;
            pos.set(cx + fx, accentY, cz + fz);
            if (level.getBlockState(pos).is(Blocks.WATER)) {
                level.setBlock(pos, random.nextBoolean() ? tendril : kelp, 2);
            }
        }

        data.recordVault(center);
        return true;
    }
}
