package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.AbyssalMawEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class AbyssalMawRenderer extends MobRenderer<AbyssalMawEntity, AbyssalMawModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/abyssal_maw.png");
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/abyssal_maw_glow.png");

    public AbyssalMawRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AbyssalMawModel(ctx.bakeLayer(AbyssalMawModel.LAYER_LOCATION)), 0.75f);
        this.addLayer(new RenderLayer<AbyssalMawEntity, AbyssalMawModel>(this) {
            @Override
            public void render(
                    PoseStack poseStack,
                    MultiBufferSource buffer,
                    int packedLight,
                    AbyssalMawEntity entity,
                    float limbSwing,
                    float limbSwingAmount,
                    float partialTick,
                    float ageInTicks,
                    float netHeadYaw,
                    float headPitch
            ) {
                if (!entity.isInvisible()) {
                    VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
                    float f = 0.65f + 0.25f * Mth.sin((ageInTicks + partialTick) * 0.18f);
                    int color = FastColor.ARGB32.color(Mth.floor(f * 255.0f), 255, 255, 255);
                    getParentModel().renderToBuffer(
                            poseStack, consumer, packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0.0f), color
                    );
                }
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssalMawEntity entity) {
        return TEXTURE;
    }
}
