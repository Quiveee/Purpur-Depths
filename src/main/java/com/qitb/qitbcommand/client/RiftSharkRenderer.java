package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

public class RiftSharkRenderer extends MobRenderer<RiftSharkEntity, RiftSharkModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_shark.png");
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_shark_glow.png");
    private static final float FRENZY_HEALTH_FRACTION = 0.35f;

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
                            poseStack, consumer, LightTexture.FULL_BRIGHT, LivingEntityRenderer.getOverlayCoords(entity, 0.0f), color
                    );
                }
            }
        });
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
                    VertexConsumer consumer = buffer.getBuffer(CombatFxClient.additiveEntityRenderType(TEXTURE));
                    float time = ageInTicks + partialTick;
                    boolean hunting = entity.getTarget() != null;
                    boolean frenzy = isFrenzied(entity);
                    float pulse = 0.5f + 0.5f * Mth.sin(time * (frenzy ? 0.42f : hunting ? 0.30f : 0.16f));
                    int tint = stateTint(entity, pulse);
                    float alpha = (frenzy ? 0.66f : hunting ? 0.52f : 0.34f) + pulse * 0.18f;
                    getParentModel().renderToBuffer(
                            poseStack, consumer, LightTexture.FULL_BRIGHT,
                            LivingEntityRenderer.getOverlayCoords(entity, 0.0f), withAlpha(tint, alpha)
                    );
                }
            }
        });
    }

    @Override
    public void render(RiftSharkEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
        if (!entity.isInvisible()) {
            renderCoreHalo(entity, poseStack, buffer, partialTick);
        }
    }

    private void renderCoreHalo(RiftSharkEntity entity, PoseStack poseStack,
                                MultiBufferSource buffer, float partialTick) {
        float age = entity.tickCount + partialTick;
        boolean hunting = entity.getTarget() != null;
        boolean frenzy = isFrenzied(entity);
        float pulse = 0.5f + 0.5f * Mth.sin(age * (frenzy ? 0.42f : hunting ? 0.28f : 0.14f));
        int tint = stateTint(entity, pulse);
        int red = FastColor.ARGB32.red(tint);
        int green = FastColor.ARGB32.green(tint);
        int blue = FastColor.ARGB32.blue(tint);
        float strength = (frenzy ? 0.78f : hunting ? 0.62f : 0.46f) + pulse * (frenzy ? 0.22f : 0.14f);
        float radius = 1.15f + pulse * 0.20f;

        poseStack.pushPose();
        poseStack.translate(0.0, entity.getBbHeight() * 0.58, 0.0);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        VertexConsumer consumer = buffer.getBuffer(CombatFxClient.additiveColorRenderType());
        drawHaloQuad(consumer, poseStack, radius * 1.28f, red, green, blue, alphaToInt(strength * 0.10f));
        drawHaloQuad(consumer, poseStack, radius, red, green, blue, alphaToInt(strength * 0.16f));
        drawHaloQuad(consumer, poseStack, radius * 0.82f, red, green, blue, alphaToInt(strength * 0.24f));
        poseStack.popPose();
    }

    private static void drawHaloQuad(VertexConsumer consumer, PoseStack poseStack, float halfSize,
                                     int red, int green, int blue, int alpha) {
        PoseStack.Pose pose = poseStack.last();
        consumer.addVertex(pose, -halfSize, -halfSize, 0.0f).setColor(red, green, blue, alpha);
        consumer.addVertex(pose, halfSize, -halfSize, 0.0f).setColor(red, green, blue, alpha);
        consumer.addVertex(pose, halfSize, halfSize, 0.0f).setColor(red, green, blue, alpha);
        consumer.addVertex(pose, -halfSize, halfSize, 0.0f).setColor(red, green, blue, alpha);
    }

    private static boolean isFrenzied(RiftSharkEntity entity) {
        return entity.getMaxHealth() > 0.0f
                && entity.getHealth() <= entity.getMaxHealth() * FRENZY_HEALTH_FRACTION;
    }

    private static int stateTint(RiftSharkEntity entity, float pulse) {
        boolean hunting = entity.getTarget() != null;
        if (isFrenzied(entity)) {
            return mixRgb(CombatFxClient.RIFT_MAGENTA, CombatFxClient.CORE_FLASH, 0.20f + 0.35f * pulse);
        }
        if (hunting) {
            return mixRgb(CombatFxClient.DEEP_PURPLE, CombatFxClient.RIFT_MAGENTA, 0.25f + 0.45f * pulse);
        }
        return mixRgb(CombatFxClient.VOID_CYAN, CombatFxClient.ABYSS_TEAL, 0.08f + 0.14f * pulse);
    }

    private static int mixRgb(int from, int to, float amount) {
        float t = Mth.clamp(amount, 0.0f, 1.0f);
        int red = Math.round(Mth.lerp(t, FastColor.ARGB32.red(from), FastColor.ARGB32.red(to)));
        int green = Math.round(Mth.lerp(t, FastColor.ARGB32.green(from), FastColor.ARGB32.green(to)));
        int blue = Math.round(Mth.lerp(t, FastColor.ARGB32.blue(from), FastColor.ARGB32.blue(to)));
        return FastColor.ARGB32.color(255, red, green, blue);
    }

    private static int withAlpha(int color, float alpha) {
        return FastColor.ARGB32.color(alphaToInt(alpha),
                FastColor.ARGB32.red(color), FastColor.ARGB32.green(color), FastColor.ARGB32.blue(color));
    }

    private static int alphaToInt(float alpha) {
        return Mth.clamp(Math.round(Mth.clamp(alpha, 0.0f, 1.0f) * 255.0f), 0, 255);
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
