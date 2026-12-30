package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.QitBCommandMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class RiftSharkEvents {
    private RiftSharkEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        RiftSharkEntity.flushPendingDisplayDiscards();
    }
}
