package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RiftKrakenClientEvents {
    private RiftKrakenClientEvents() {}

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RiftKrakenModel.LAYER_LOCATION, RiftKrakenModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RIFT_KRAKEN.get(), RiftKrakenRenderer::new);
    }
}
