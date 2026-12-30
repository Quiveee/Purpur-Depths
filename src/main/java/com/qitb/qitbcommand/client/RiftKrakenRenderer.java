package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Renders the Rift Kraken at majestic boss scale with a pulsing bioluminescent
 * emissive layer that reflects combat state (Normal / Shrouded / Exposed / Unleashed).
 */
public class RiftKrakenRenderer extends MobRenderer<RiftKrakenEntity, RiftKrakenModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken.png");
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken_glow.png");

    public RiftKrakenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RiftKrakenModel(ctx.bakeLayer(RiftKrakenModel.LAYER_LOCATION)), 2.1F);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(
                    PoseStack poseStack,
                    MultiBufferSource buffer,
                    int packedLight,
                    RiftKrakenEntity entity,
                    float limbSwing,
                    float limbSwingAmount,
                    float partialTick,
                    float ageInTicks,
                    float netHeadYaw,
                    float headPitch
            ) {
                if (entity.isInvisible()) return;

                VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
                float t = ageInTicks + partialTick;
                int r = 255;
                int g = 255;
                int b = 255;
                float alpha;

                if (entity.isExposed()) {
                    // Bright flashing golden-cyan weak-point telegraph when countered by a Trench Pylon
                    float flash = 0.72F + 0.28F * Mth.sin(t * 0.55F);
                    r = 140;
                    g = 255;
                    b = 245;
                    alpha = flash;
                } else if (entity.isEnraged()) {
                    // Intense crimson-magenta pulse in Phase 2
                    float pulse = 0.70F + 0.30F * Mth.sin(t * 0.30F);
                    r = 255;
                    g = 95;
                    b = 185;
                    alpha = pulse;
                } else if (entity.isShrouded()) {
                    // Dimmed deep-indigo veil under Ink Shroud
                    alpha = 0.32F + 0.14F * Mth.sin(t * 0.18F);
                    r = 135;
                    g = 90;
                    b = 255;
                } else {
                    // Steady eerie abyssal violet-cyan glow
                    alpha = 0.70F + 0.25F * Mth.sin(t * 0.14F);
                }

                int color = FastColor.ARGB32.color(Mth.clamp(Mth.floor(alpha * 255.0F), 0, 255), r, g, b);
                getParentModel().renderToBuffer(
                        poseStack, consumer, packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0.0F), color
                );
            }
        });
    }

    @Override
    protected void scale(RiftKrakenEntity entity, PoseStack poseStack, float partialTick) {
        float s = entity.isEnraged() ? 1.42F : 1.32F;
        poseStack.scale(s, s, s);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftKrakenEntity entity) {
        return TEXTURE;
    }
}
