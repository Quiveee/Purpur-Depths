package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.KelpGrazerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class KelpGrazerRenderer extends MobRenderer<KelpGrazerEntity, KelpGrazerModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/kelp_grazer.png");

    public KelpGrazerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KelpGrazerModel(ctx.bakeLayer(KelpGrazerModel.LAYER_LOCATION)), 0.45F);
    }

    @Override
    public ResourceLocation getTextureLocation(KelpGrazerEntity entity) {
        return TEXTURE;
    }
}
