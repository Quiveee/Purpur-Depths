package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

@EventBusSubscriber(modid = "qitbcommand")
public final class AnemoneSpawnRules {
    private static final int RADIUS_XZ = 12;
    private static final int RADIUS_Y = 6;

    private AnemoneSpawnRules() {}

    @SubscribeEvent
    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType != MobSpawnType.NATURAL && spawnType != MobSpawnType.CHUNK_GENERATION) {
            return;
        }

        EntityType<?> type = event.getEntity().getType();
        Block requiredAnemone;
        boolean isRiftShark = false;

        if (type == ModEntities.LUMINA_RAY.get()) {
            requiredAnemone = ModBlocks.GLOW_ANEMONE.get();
        } else if (type == ModEntities.ABYSSAL_MAW.get()) {
            requiredAnemone = ModBlocks.CRIMSON_ANEMONE.get();
        } else if (type == ModEntities.RIFT_SHARK.get()) {
            requiredAnemone = ModBlocks.RIFT_ANEMONE.get();
            isRiftShark = true;
        } else {
            return;
        }

        ServerLevelAccessor level = event.getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());

        if (!level.getFluidState(pos).is(FluidTags.WATER)) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }

        if (isRiftShark) {
            // Rare spawn on its own + hard cap of 1 alive in the loaded dimension
            if (level.getRandom().nextInt(12) != 0) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                return;
            }
            if (level instanceof ServerLevel sl) {
                boolean oneExists = !sl.getEntities(ModEntities.RIFT_SHARK.get(), e -> e.isAlive()).isEmpty();
                if (oneExists) {
                    event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                    return;
                }
            }
        }

        if (hasBlockNearby(level, pos, requiredAnemone, RADIUS_XZ, RADIUS_Y)) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.SUCCEED);
        } else {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    private static boolean hasBlockNearby(ServerLevelAccessor level, BlockPos center, Block target,
                                          int radiusXZ, int radiusY) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        for (int dx = -radiusXZ; dx <= radiusXZ; dx++) {
            for (int dz = -radiusXZ; dz <= radiusXZ; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                mp.set(x, cy, z);
                if (!level.hasChunkAt(mp)) continue;

                for (int dy = -radiusY; dy <= radiusY; dy++) {
                    mp.set(x, cy + dy, z);
                    if (level.getBlockState(mp).is(target)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
