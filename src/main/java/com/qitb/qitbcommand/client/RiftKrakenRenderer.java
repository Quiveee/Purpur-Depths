package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class RiftKrakenRenderer extends MobRenderer<RiftKrakenEntity, RiftKrakenModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken.png");

    public RiftKrakenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RiftKrakenModel(ctx.bakeLayer(RiftKrakenModel.LAYER_LOCATION)), 1.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftKrakenEntity entity) {
        return TEXTURE;
    }
}
