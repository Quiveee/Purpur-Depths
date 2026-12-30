package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.RiftAltarBlock;
import com.qitb.qitbcommand.worldgen.RiftKrakenArenaSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
final class RiftKrakenModEvents {
    private RiftKrakenModEvents() {}

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RIFT_KRAKEN.get(), RiftKrakenEntity.createAttributes().build());
        event.put(ModEntities.RIFT_ARENA_TENTACLE.get(), RiftArenaTentacleEntity.createAttributes().build());
    }
}

/**
 * Rift Kraken auto-spawning and auto-respawning have been removed.
 * The boss is now summoned exclusively by offering a Rift Core to a Rift Altar.
 *
 * This handler only performs a one-time backfill to place the Rift Altar at the
 * center of any arenas that were generated before the altar block existed.
 */
@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class RiftKrakenEvents {
    private RiftKrakenEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        RiftKrakenEntity.flushPendingDisplayDiscards();
        RiftArenaTentacleEntity.flushPendingDisplayDiscards();
        if (event.getServer().getTickCount() % 80 != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            RiftKrakenArenaSavedData arenas = RiftKrakenArenaSavedData.get(level);
            for (BlockPos center : arenas.getAll()) {
                if (arenas.hasAltarPlaced(center) || !level.isLoaded(center)) {
                    continue;
                }
                BlockPos altarPos = center.above();
                BlockState current = level.getBlockState(altarPos);
                if (!current.is(ModBlocks.RIFT_ALTAR.get())) {
                    boolean submerged = current.is(Blocks.WATER)
                            || level.getFluidState(altarPos).isSourceOfType(Fluids.WATER);
                    BlockState altarState = ModBlocks.RIFT_ALTAR.get().defaultBlockState()
                            .setValue(RiftAltarBlock.ACTIVE, false)
                            .setValue(RiftAltarBlock.WATERLOGGED, submerged);
                    level.setBlock(altarPos, altarState, 3);
                }
                arenas.markAltarPlaced(center);
            }
        }
    }
}
