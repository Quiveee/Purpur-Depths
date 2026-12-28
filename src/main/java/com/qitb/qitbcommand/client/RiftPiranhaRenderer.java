package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class RiftPiranhaRenderer extends MobRenderer<RiftPiranhaEntity, RiftPiranhaModel> {

    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath("qitbcommand", "textures/entity/rift_piranha.png");
    private static final ResourceLocation GLOW =
            ResourceLocation.fromNamespaceAndPath("qitbcommand", "textures/entity/rift_piranha_glow.png");

    public RiftPiranhaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RiftPiranhaModel(ctx.bakeLayer(RiftPiranhaModel.LAYER_LOCATION)), 0.35F);
        this.addLayer(new RenderLayer<RiftPiranhaEntity, RiftPiranhaModel>(this) {
            @Override
            public void render(
                    PoseStack poseStack,
                    MultiBufferSource buffer,
                    int packedLight,
                    RiftPiranhaEntity entity,
                    float limbSwing,
                    float limbSwingAmount,
                    float partialTick,
                    float ageInTicks,
                    float netHeadYaw,
                    float headPitch
            ) {
                if (!entity.isInvisible()) {
                    VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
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
    protected void scale(RiftPiranhaEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.95F, 0.95F, 0.95F);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftPiranhaEntity entity) {
        return TEX;
    }
}
