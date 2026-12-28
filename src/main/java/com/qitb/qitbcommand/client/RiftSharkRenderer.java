package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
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

public class RiftSharkRenderer extends MobRenderer<RiftSharkEntity, RiftSharkModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_shark.png");
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_shark_glow.png");

    public RiftSharkRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RiftSharkModel(ctx.bakeLayer(RiftSharkModel.LAYER_LOCATION)), 0.9f);
        this.addLayer(new RenderLayer<RiftSharkEntity, RiftSharkModel>(this) {
            @Override
            public void render(
                    PoseStack poseStack,
                    MultiBufferSource buffer,
                    int packedLight,
                    RiftSharkEntity entity,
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
    protected void scale(RiftSharkEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.45f, 1.45f, 1.45f);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftSharkEntity entity) {
        return TEXTURE;
    }
}
