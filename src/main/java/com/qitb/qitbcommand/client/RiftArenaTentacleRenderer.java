package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftArenaTentacleEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Arena tentacles are rendered from server-side RiftDisplayPart block segments;
 * the host entity itself is invisible and only needs a no-op renderer.
 */
@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public class RiftArenaTentacleRenderer extends EntityRenderer<RiftArenaTentacleEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken.png");

    public RiftArenaTentacleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftArenaTentacleEntity entity) {
        return TEXTURE;
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RIFT_ARENA_TENTACLE.get(), RiftArenaTentacleRenderer::new);
    }
}
