package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.worldgen.RiftKrakenArenaSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.MOD)
final class RiftKrakenModEvents {
    private RiftKrakenModEvents() {}

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RIFT_KRAKEN.get(), RiftKrakenEntity.createAttributes().build());
    }
}

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class RiftKrakenEvents {
    private RiftKrakenEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 80 != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            RiftKrakenArenaSavedData arenas = RiftKrakenArenaSavedData.get(level);
            for (BlockPos center : arenas.getAll()) {
                if (!level.isLoaded(center)) continue;
                // Only spawn when a player approaches within 55 blocks
                Player near = level.getNearestPlayer(center.getX() + 0.5D, center.getY() + 2.0D, center.getZ() + 0.5D, 55.0D, false);
                if (near == null) continue;
                AABB checkBox = new AABB(center).inflate(32.0D);
                if (!level.getEntitiesOfClass(RiftKrakenEntity.class, checkBox).isEmpty()) continue;

                // One-time arena marker using tag check so defeated Krakens don't immediately respawn
                String tagKey = "qitb_kraken_spawned_" + center.getX() + "_" + center.getZ();
                if (level.getGameRules() != null && level.getScoreboard().getObjective(tagKey) != null) continue;

                RiftKrakenEntity kraken = ModEntities.RIFT_KRAKEN.get().create(level);
                if (kraken != null) {
                    kraken.moveTo(center.getX() + 0.5D, center.getY() + 3.0D, center.getZ() + 0.5D, 0.0F, 0.0F);
                    kraken.setAnchorPos(center);
                    level.addFreshEntity(kraken);
                }
            }
        }
    }
}
