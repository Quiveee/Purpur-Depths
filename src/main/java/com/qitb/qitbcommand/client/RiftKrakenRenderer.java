package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Renders the Rift Kraken at majestic boss scale with fullbright bioluminescent
 * emissive/additive layers and a pulsing abyssal halo that reflects combat state
 * (Normal / Shrouded / Exposed / Unleashed).
 */
public class RiftKrakenRenderer extends MobRenderer<RiftKrakenEntity, RiftKrakenModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken.png");
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken_glow.png");

    public RiftKrakenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RiftKrakenModel(ctx.bakeLayer(RiftKrakenModel.LAYER_LOCATION)), 2.1F);

        // Layer 1: Fullbright translucent bioluminescent accents (eyes, core, veins)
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
                int r;
                int g;
                int b;
                float alpha;

                if (entity.isExposed()) {
                    // Bright flashing cyan-white weak-point telegraph when countered by a Trench Pylon
                    float flash = 0.78F + 0.22F * Mth.sin(t * 0.58F);
                    r = 160;
                    g = 255;
                    b = 248;
                    alpha = flash;
                } else if (entity.isEnraged()) {
                    // Intense crimson-magenta pulse in Phase 2
                    float pulse = 0.76F + 0.24F * Mth.sin(t * 0.32F);
                    r = 255;
                    g = 90;
                    b = 195;
                    alpha = pulse;
                } else if (entity.isShrouded()) {
                    // Dimmed deep-indigo veil under Ink Shroud
                    alpha = 0.38F + 0.14F * Mth.sin(t * 0.18F);
                    r = 135;
                    g = 92;
                    b = 255;
                } else {
                    // Crisp void-cyan / abyssal violet glow so the boss reads in dark deep-sea water
                    float shift = 0.5F + 0.5F * Mth.sin(t * 0.09F);
                    r = Mth.floor(Mth.lerp(shift, 120.0F, 210.0F));
                    g = Mth.floor(Mth.lerp(shift, 245.0F, 185.0F));
                    b = 255;
                    alpha = 0.80F + 0.18F * Mth.sin(t * 0.15F);
                }

                if (entity.getAttackType() != RiftKrakenEntity.ATTACK_NONE && !entity.isExposed()) {
                    alpha = Math.min(1.0F, alpha + 0.14F);
                }

                int color = FastColor.ARGB32.color(Mth.clamp(Mth.floor(alpha * 255.0F), 0, 255), r, g, b);
                getParentModel().renderToBuffer(
                        poseStack, consumer, LightTexture.FULL_BRIGHT,
                        LivingEntityRenderer.getOverlayCoords(entity, 0.0F), color
                );
            }
        });

        // Layer 2: Additive over-bright bloom pass on the glow texture for dark trench visibility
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

                float t = ageInTicks + partialTick;
                int r;
                int g;
                int b;
                float alpha;

                if (entity.isExposed()) {
                    r = 140;
                    g = 255;
                    b = 255;
                    alpha = 0.48F + 0.24F * Mth.sin(t * 0.62F);
                } else if (entity.isEnraged()) {
                    r = 255;
                    g = 72;
                    b = 210;
                    alpha = 0.38F + 0.22F * Mth.sin(t * 0.36F);
                } else if (entity.isShrouded()) {
                    r = 120;
                    g = 68;
                    b = 255;
                    alpha = 0.16F + 0.08F * Mth.sin(t * 0.20F);
                } else {
                    float mix = 0.5F + 0.5F * Mth.sin(t * 0.11F);
                    r = Mth.floor(Mth.lerp(mix, 34.0F, 195.0F));
                    g = Mth.floor(Mth.lerp(mix, 232.0F, 92.0F));
                    b = 255;
                    alpha = 0.28F + 0.14F * Mth.sin(t * 0.16F);
                }

                if (entity.getAttackType() == RiftKrakenEntity.ATTACK_SLAM && entity.getAttackAnim() > 18) {
                    alpha = Math.min(0.85F, alpha + 0.26F);
                } else if (entity.getAttackType() != RiftKrakenEntity.ATTACK_NONE) {
                    alpha = Math.min(0.75F, alpha + 0.14F);
                }

                VertexConsumer additive = buffer.getBuffer(CombatFxClient.additiveEntityRenderType(GLOW_TEXTURE));
                int color = FastColor.ARGB32.color(Mth.clamp(Mth.floor(alpha * 255.0F), 0, 255), r, g, b);
                getParentModel().renderToBuffer(
                        poseStack, additive, LightTexture.FULL_BRIGHT,
                        LivingEntityRenderer.getOverlayCoords(entity, 0.0F), color
                );
            }
        });
    }

    @Override
    public void render(RiftKrakenEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
        if (entity.isInvisible()) return;

        float t = entity.tickCount + partialTick;
        float bossScale = entity.isEnraged() ? 1.42F : 1.32F;
        float pulse = 0.5F + 0.5F * Mth.sin(t * (entity.isEnraged() ? 0.24F : 0.13F));
        float colorMix = 0.5F + 0.5F * Mth.sin(t * 0.075F);
        float coreY = Math.max(2.0F, entity.getBbHeight() * 0.56F) + Mth.sin(t * 0.095F) * 0.12F;

        int outerCoreColor;
        int outerEdgeColor;
        int innerCoreColor;
        float haloAlpha;
        float haloRadius;

        if (entity.isExposed()) {
            outerCoreColor = CombatFxClient.CORE_FLASH;
            outerEdgeColor = CombatFxClient.VOID_CYAN;
            innerCoreColor = 0xFFFFFF;
            haloAlpha = 0.34F + 0.16F * Mth.sin(t * 0.55F);
            haloRadius = (3.4F + 0.45F * pulse) * bossScale;
        } else if (entity.isEnraged()) {
            outerCoreColor = CombatFxClient.RIFT_MAGENTA;
            outerEdgeColor = 0xAA1868;
            innerCoreColor = 0xFFD0F6;
            haloAlpha = 0.28F + 0.12F * pulse;
            haloRadius = (3.3F + 0.42F * pulse) * bossScale;
        } else if (entity.isShrouded()) {
            outerCoreColor = CombatFxClient.DEEP_PURPLE;
            outerEdgeColor = 0x24104A;
            innerCoreColor = 0x8F68FF;
            haloAlpha = 0.16F + 0.07F * pulse;
            haloRadius = (2.8F + 0.25F * pulse) * bossScale;
        } else {
            outerCoreColor = colorMix > 0.5F ? CombatFxClient.VOID_CYAN : CombatFxClient.RIFT_MAGENTA;
            outerEdgeColor = colorMix > 0.5F ? CombatFxClient.DEEP_PURPLE : CombatFxClient.ABYSS_TEAL;
            innerCoreColor = CombatFxClient.CORE_FLASH;
            haloAlpha = 0.22F + 0.10F * pulse;
            haloRadius = (3.0F + 0.34F * pulse) * bossScale;
        }

        boolean slamWindup = entity.getAttackType() == RiftKrakenEntity.ATTACK_SLAM && entity.getAttackAnim() > 18;
        if (slamWindup) {
            haloAlpha = Math.min(0.55F, haloAlpha + 0.18F);
            haloRadius *= 1.18F;
        } else if (entity.getAttackType() != RiftKrakenEntity.ATTACK_NONE) {
            haloAlpha = Math.min(0.45F, haloAlpha + 0.08F);
            haloRadius *= 1.08F;
        }

        VertexConsumer fxConsumer = buffer.getBuffer(CombatFxClient.additiveColorRenderType());
        Quaternionf camRot = this.entityRenderDispatcher.cameraOrientation();

        // Subtle backlit corona halo centered around the mantle/core
        poseStack.pushPose();
        poseStack.translate(0.0F, coreY, 0.0F);
        poseStack.mulPose(camRot);
        Matrix4f coronaMat = poseStack.last().pose();
        CombatFxClient.drawBillboardGlow(fxConsumer, coronaMat, 0.0F, 0.0F, 0.0F,
                haloRadius, outerCoreColor, outerEdgeColor, haloAlpha, 20);
        // Tight luminous core shimmer nudged toward the camera so it pops against the dark mantle
        poseStack.translate(0.0F, -0.25F * bossScale, 0.92F * bossScale);
        Matrix4f coreMat = poseStack.last().pose();
        CombatFxClient.drawBillboardGlow(fxConsumer, coreMat, 0.0F, 0.0F, 0.0F,
                (1.15F + 0.22F * pulse) * bossScale, innerCoreColor, outerCoreColor, haloAlpha * 0.90F, 16);
        poseStack.popPose();

        // Soft abyssal aura ring beneath the boss tentacles
        Matrix4f baseMat = poseStack.last().pose();
        float baseR = (2.1F + 0.45F * pulse) * bossScale;
        CombatFxClient.drawHorizontalShockRing(fxConsumer, baseMat, 0.0, 0.14, 0.0,
                baseR * 0.55F, baseR * 1.18F,
                outerCoreColor, outerEdgeColor,
                haloAlpha * 0.55F, 0.0F, 24);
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
