package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.RiftBuoyBlock;
import com.qitb.qitbcommand.RiftTendrilBlock;
import com.qitb.qitbcommand.VoidKelpBlock;
import com.qitb.qitbcommand.entity.AbyssalMawEntity;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class OvergrownRiftVaultFeature extends Feature<NoneFeatureConfiguration> {

    public OvergrownRiftVaultFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos origin = ctx.origin();
        ServerLevel serverLevel = level.getLevel();

        RiftVaultSavedData data = RiftVaultSavedData.get(serverLevel);
        if (!data.canPlaceAt(origin)) {
            return false;
        }

        // Locate deep seabed in this chunk
        int seaLevel = level.getSeaLevel();
        int floorY = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(origin.getX(), seaLevel - 10, origin.getZ());
        while (cursor.getY() > level.getMinBuildHeight() + 12) {
            BlockState s = level.getBlockState(cursor);
            if (!s.is(Blocks.WATER) && !s.isAir() && s.isSolid()) {
                floorY = cursor.getY();
                break;
            }
            cursor.move(0, -1, 0);
        }
        // Only spawn in genuinely deep trench spots so the vault stays hidden & special
        if (floorY == Integer.MIN_VALUE || floorY > seaLevel - 10) {
            return false;
        }

        // Sink vault partially into the seabed so it looks buried and overgrown
        BlockPos center = new BlockPos(origin.getX(), floorY - 3, origin.getZ());
        int rx = 6, ry = 4, rz = 6; // 13 x 9 x 13 outer bounds

        BlockState stone = ModBlocks.RIFT_STONE.get().defaultBlockState();
        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState moss = ModBlocks.RIFT_MOSS.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState sealedWall = ModBlocks.SEALED_VAULT_WALL.get().defaultBlockState();
        BlockState vaultLock = ModBlocks.VAULT_SEAL_LOCK.get().defaultBlockState();

        BlockState crate = ModBlocks.RIFT_SALVAGE_CRATE.get().defaultBlockState();
        if (crate.hasProperty(BlockStateProperties.WATERLOGGED)) {
            crate = crate.setValue(BlockStateProperties.WATERLOGGED, Boolean.TRUE);
        }
        BlockState buoy = ModBlocks.RIFT_BUOY.get().defaultBlockState()
                .setValue(RiftBuoyBlock.WATERLOGGED, Boolean.TRUE);
        BlockState tendril = ModBlocks.RIFT_TENDRIL.get().defaultBlockState()
                .setValue(RiftTendrilBlock.WATERLOGGED, Boolean.TRUE);
        BlockState kelp = ModBlocks.VOID_KELP.get().defaultBlockState()
                .setValue(VoidKelpBlock.WATERLOGGED, Boolean.TRUE);

        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    boolean onShell = Math.abs(dx) == rx || Math.abs(dy) == ry || Math.abs(dz) == rz;
                    boolean onEdge = (Math.abs(dx) == rx && Math.abs(dz) == rz)
                            || (Math.abs(dx) == rx && Math.abs(dy) == ry)
                            || (Math.abs(dz) == rz && Math.abs(dy) == ry);

                    if (onShell) {
                        // Hidden narrow entrance breach on north wall (dz == -rz)
                        if (dz == -rz && Math.abs(dx) <= 1 && dy >= -2 && dy <= 0) {
                            if (dx == 0 && dy == -1) {
                                level.setBlock(p, vaultLock, 2);
                            } else {
                                level.setBlock(p, sealedWall, 2);
                            }
                        } else if (onEdge || dy == ry || dy == -ry) {
                            level.setBlock(p, sealedWall, 2);
                        } else {
                            level.setBlock(p, random.nextFloat() < 0.25F ? moss : stone, 2);
                        }
                    } else {
                        level.setBlock(p, water, 2);
                    }
                }
            }
        }

        // Interior pillars & recessed lantern bulbs
        for (int sx : new int[]{-3, 3}) {
            for (int sz : new int[]{-3, 3}) {
                for (int dy = -ry + 1; dy <= ry - 1; dy++) {
                    level.setBlock(center.offset(sx, dy, sz), slate, 2);
                }
                level.setBlock(center.offset(sx, 0, sz), bulb, 2);
            }
        }

        // Overgrown flora inside corners
        for (int sx : new int[]{-5, 5}) {
            for (int sz : new int[]{-5, 5}) {
                level.setBlock(center.offset(sx, -ry + 1, sz), tendril, 2);
                if (random.nextBoolean()) {
                    level.setBlock(center.offset(sx, -ry + 2, sz), kelp, 2);
                }
            }
        }

        // Central glowing buoy pedestal
        level.setBlock(center.offset(0, -ry + 1, 0), slate, 2);
        BlockState relicCrate = ModBlocks.VAULT_RELIC_CRATE.get().defaultBlockState();
        if (relicCrate.hasProperty(BlockStateProperties.WATERLOGGED)) {
            relicCrate = relicCrate.setValue(BlockStateProperties.WATERLOGGED, Boolean.TRUE);
        }
        level.setBlock(center.offset(0, -ry + 2, 0), relicCrate, 2);
        level.setBlock(center.offset(0, -ry + 3, 0), buoy, 2);

        // 4 guaranteed waterlogged Rift Salvage Crates
        level.setBlock(center.offset(-2, -ry + 1, 4), crate, 2);
        level.setBlock(center.offset(2, -ry + 1, 4), crate, 2);
        level.setBlock(center.offset(-4, -ry + 1, 0), crate, 2);
        level.setBlock(center.offset(4, -ry + 1, 0), crate, 2);

        // Hidden lantern ore vein tucked beneath the floor altar
        level.setBlock(center.offset(0, -ry, 0), bulb, 2);
        level.setBlock(center.offset(1, -ry, 0), bulb, 2);
        level.setBlock(center.offset(-1, -ry, 0), bulb, 2);

        // Spawn persistent guardians inside the chamber
        AbyssalMawEntity maw1 = ModEntities.ABYSSAL_MAW.get().create(serverLevel);
        if (maw1 != null) {
            maw1.moveTo(center.getX() - 2.5D, center.getY(), center.getZ() + 2.5D, random.nextFloat() * 360F, 0.0F);
            maw1.setPersistenceRequired();
            level.addFreshEntity(maw1);
        }
        AbyssalMawEntity maw2 = ModEntities.ABYSSAL_MAW.get().create(serverLevel);
        if (maw2 != null) {
            maw2.moveTo(center.getX() + 2.5D, center.getY(), center.getZ() + 2.5D, random.nextFloat() * 360F, 0.0F);
            maw2.setPersistenceRequired();
            level.addFreshEntity(maw2);
        }
        RiftSharkEntity shark = ModEntities.RIFT_SHARK.get().create(serverLevel);
        if (shark != null) {
            shark.moveTo(center.getX() + 0.5D, center.getY() + 1.0D, center.getZ() - 1.5D, random.nextFloat() * 360F, 0.0F);
            shark.setPersistenceRequired();
            level.addFreshEntity(shark);
        }

        // Lock this basin so no second vault can spawn nearby
        data.recordVault(center);
        return true;
    }
}
