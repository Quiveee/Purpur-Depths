package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import net.minecraft.client.renderer.LightTexture;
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
                            poseStack, consumer, LightTexture.FULL_BRIGHT, LivingEntityRenderer.getOverlayCoords(entity, 0.0f), color
                    );
                }
            }
        });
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
                    VertexConsumer consumer = buffer.getBuffer(CombatFxClient.additiveEntityRenderType(TEX));
                    float time = ageInTicks + partialTick;
                    boolean hunting = entity.getTarget() != null;
                    boolean frenzy = entity.getMaxHealth() > 0.0f
                            && entity.getHealth() <= entity.getMaxHealth() * 0.35f;
                    float pulse = 0.5f + 0.5f * Mth.sin(time * (frenzy ? 0.42f : hunting ? 0.30f : 0.18f));
                    int tint;
                    if (frenzy) {
                        tint = mixRgb(CombatFxClient.RIFT_MAGENTA, CombatFxClient.CORE_FLASH, 0.20f + 0.30f * pulse);
                    } else if (hunting) {
                        tint = mixRgb(CombatFxClient.DEEP_PURPLE, CombatFxClient.RIFT_MAGENTA, 0.20f + 0.40f * pulse);
                    } else {
                        tint = mixRgb(CombatFxClient.ABYSS_TEAL, CombatFxClient.VOID_CYAN, 0.12f + 0.18f * pulse);
                    }
                    float alpha = (frenzy ? 0.46f : hunting ? 0.34f : 0.22f) + pulse * 0.12f;
                    getParentModel().renderToBuffer(
                            poseStack, consumer, LightTexture.FULL_BRIGHT,
                            LivingEntityRenderer.getOverlayCoords(entity, 0.0f), withAlpha(tint, alpha)
                    );
                }
            }
        });
    }

    private static int mixRgb(int from, int to, float amount) {
        float t = Mth.clamp(amount, 0.0f, 1.0f);
        int red = Math.round(Mth.lerp(t, FastColor.ARGB32.red(from), FastColor.ARGB32.red(to)));
        int green = Math.round(Mth.lerp(t, FastColor.ARGB32.green(from), FastColor.ARGB32.green(to)));
        int blue = Math.round(Mth.lerp(t, FastColor.ARGB32.blue(from), FastColor.ARGB32.blue(to)));
        return FastColor.ARGB32.color(255, red, green, blue);
    }

    private static int withAlpha(int color, float alpha) {
        int a = Mth.clamp(Math.round(Mth.clamp(alpha, 0.0f, 1.0f) * 255.0f), 0, 255);
        return FastColor.ARGB32.color(a,
                FastColor.ARGB32.red(color), FastColor.ARGB32.green(color), FastColor.ARGB32.blue(color));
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
