package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModEntities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public class ModClientEvents {
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LuminaRayModel.LAYER_LOCATION, LuminaRayModel::createBodyLayer);
        event.registerLayerDefinition(AbyssalMawModel.LAYER_LOCATION, AbyssalMawModel::createBodyLayer);
        event.registerLayerDefinition(RiftSharkModel.LAYER_LOCATION, RiftSharkModel::createBodyLayer);
        event.registerLayerDefinition(RiftPiranhaModel.LAYER_LOCATION, RiftPiranhaModel::createBodyLayer);
        event.registerLayerDefinition(KelpGrazerModel.LAYER_LOCATION, KelpGrazerModel::createBodyLayer);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.LUMINA_RAY.get(), LuminaRayRenderer::new);
        event.registerEntityRenderer(ModEntities.ABYSSAL_MAW.get(), AbyssalMawRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFT_SHARK.get(), RiftSharkRenderer::new);
        event.registerEntityRenderer(ModEntities.RIFT_PIRANHA.get(), RiftPiranhaRenderer::new);
        event.registerEntityRenderer(ModEntities.KELP_GRAZER.get(), KelpGrazerRenderer::new);
    }
}
