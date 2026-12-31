package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.RiftBuoyBlock;
import com.qitb.qitbcommand.RiftTendrilBlock;
import com.qitb.qitbcommand.RiftVaultBrickBlock;
import com.qitb.qitbcommand.VoidKelpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates the Overgrown Rift Vault chamber inside the center of the Trench Pylon site.
 *
 * The vault no longer spawns as a standalone world feature: {@link KrakenArenaFeature}
 * embeds it directly inside the center of the four Trench Pylon pedestals, beneath the
 * arena deck so the deck, altar and pylon pedestals stay intact. The entire outer shell
 * (walls, roof, floor, corners) is built from unbreakable locked Rift Vault Brick so players
 * cannot bypass the Kraken Vault Key / Vault Seal Lock, while the lock stays reachable from
 * a carved open-water vestibule at the intended doorway.
 */
public class OvergrownRiftVaultFeature extends Feature<NoneFeatureConfiguration> {

    public static final int VAULT_RADIUS_X = 6;
    public static final int VAULT_RADIUS_Y = 4;
    public static final int VAULT_RADIUS_Z = 6;
    private static final int ENTRANCE_VESTIBULE_LENGTH = 4;

    public OvergrownRiftVaultFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        // Standalone placement is intentionally disabled: the vault is built per-chunk by
        // KrakenArenaFeature at the center of the Trench Pylon footprint so both form one site.
        return false;
    }

    /**
     * Builds only the part of the vault belonging to the current generation chunk, so every
     * chunk overlapping the arena writes its own columns deterministically instead of one
     * chunk trying to place blocks across chunk borders.
     */
    public static void buildEmbeddedVault(WorldGenLevel level, int cx, int centerY, int cz,
                                          int minX, int minZ, Direction doorDir) {
        int rx = VAULT_RADIUS_X;
        int ry = VAULT_RADIUS_Y;
        int rz = VAULT_RADIUS_Z;
        int maxExtent = Math.max(rx, rz) + ENTRANCE_VESTIBULE_LENGTH;
        if (minX > cx + maxExtent || minX + 15 < cx - maxExtent
                || minZ > cz + maxExtent || minZ + 15 < cz - maxExtent) {
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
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

        int lockX = doorDir.getStepX() * rx;
        int lockZ = doorDir.getStepZ() * rz;

        // Full sealed outer shell (walls, floor, ceiling, corners) from unbreakable
        // locked Rift Vault Brick, with the Vault Seal Lock at the doorway.
        for (int dx = -rx; dx <= rx; dx++) {
            int wx = cx + dx;
            for (int dz = -rz; dz <= rz; dz++) {
                int wz = cz + dz;
                if (!inChunk(wx, wz, minX, minZ)) {
                    continue;
                }
                for (int dy = -ry; dy <= ry; dy++) {
                    pos.set(wx, centerY + dy, wz);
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
        // so the intended doorway is always accessible without exposing the chamber.
        int wallDist = (doorDir.getAxis() == Direction.Axis.X ? rx : rz);
        for (int step = 1; step <= ENTRANCE_VESTIBULE_LENGTH; step++) {
            for (int side = -1; side <= 1; side++) {
                for (int dy = -2; dy <= 0; dy++) {
                    int wx = cx + doorDir.getStepX() * (wallDist + step)
                            + doorDir.getClockWise().getStepX() * side;
                    int wz = cz + doorDir.getStepZ() * (wallDist + step)
                            + doorDir.getClockWise().getStepZ() * side;
                    if (!inChunk(wx, wz, minX, minZ)) {
                        continue;
                    }
                    pos.set(wx, centerY + dy, wz);
                    if (!level.getBlockState(pos).is(Blocks.WATER)) {
                        level.setBlock(pos, water, 2);
                    }
                }
            }
        }

        // Central Vault Relic altar
        int innerFloorY = centerY - ry + 1;
        setIfInChunk(level, pos, cx, innerFloorY, cz, minX, minZ, slate);
        setIfInChunk(level, pos, cx, innerFloorY + 1, cz, minX, minZ, relicCrate);

        // Two flanking Rift Relay Crates
        setIfInChunk(level, pos, cx - 3, innerFloorY, cz, minX, minZ, relayCrate);
        setIfInChunk(level, pos, cx + 3, innerFloorY, cz, minX, minZ, relayCrate);

        // Interior lighting & organic accents
        setIfInChunk(level, pos, cx - 4, innerFloorY, cz - 4, minX, minZ, buoy);
        setIfInChunk(level, pos, cx + 4, innerFloorY, cz - 4, minX, minZ, buoy);
        setIfInChunk(level, pos, cx - 4, innerFloorY, cz + 4, minX, minZ, buoy);
        setIfInChunk(level, pos, cx + 4, innerFloorY, cz + 4, minX, minZ, buoy);

        int bulbY = centerY + ry - 1;
        setIfInChunk(level, pos, cx - 3, bulbY, cz - 3, minX, minZ, bulb);
        setIfInChunk(level, pos, cx + 3, bulbY, cz - 3, minX, minZ, bulb);
        setIfInChunk(level, pos, cx - 3, bulbY, cz + 3, minX, minZ, bulb);
        setIfInChunk(level, pos, cx + 3, bulbY, cz + 3, minX, minZ, bulb);

        long accentSeed = level.getSeed()
                ^ (long) cx * 0x9E3779B97F4A7C15L
                ^ (long) cz * 0xBF58476D1CE4E5B9L
                ^ (long) centerY * 0x94D049BB133111EBL;
        RandomSource random = RandomSource.create(accentSeed);
        for (int i = 0; i < 6; i++) {
            int fx = -4 + random.nextInt(9);
            int fz = -4 + random.nextInt(9);
            boolean useTendril = random.nextBoolean();
            if (Math.abs(fx) <= 1 && Math.abs(fz) <= 1) {
                continue;
            }
            int wx = cx + fx;
            int wz = cz + fz;
            if (!inChunk(wx, wz, minX, minZ)) {
                continue;
            }
            pos.set(wx, innerFloorY, wz);
            if (level.getBlockState(pos).is(Blocks.WATER)) {
                level.setBlock(pos, useTendril ? tendril : kelp, 2);
            }
        }
    }

    private static void setIfInChunk(WorldGenLevel level, BlockPos.MutableBlockPos pos,
                                     int x, int y, int z, int minX, int minZ, BlockState state) {
        if (!inChunk(x, z, minX, minZ)) {
            return;
        }
        level.setBlock(pos.set(x, y, z), state, 2);
    }

    private static boolean inChunk(int x, int z, int minX, int minZ) {
        return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
    }
}
