package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftArenaTentacleEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Arena tentacles are built from RiftDisplayPart block segments; this renderer
 * anchors each tentacle with a pulsing emissive void collar (using the Kraken
 * texture) and additive ground-level ripple rings so it emerges cleanly from
 * dark rift energy.
 */
public class RiftArenaTentacleRenderer extends EntityRenderer<RiftArenaTentacleEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken.png");

    // Rift Core crystal face UV patch on the 128x128 rift_kraken atlas (RiftKrakenModel texOffs 104,48)
    private static final float CORE_U0 = 105.5F / 128.0F;
    private static final float CORE_U1 = 110.5F / 128.0F;
    private static final float CORE_V0 = 49.5F / 128.0F;
    private static final float CORE_V1 = 54.5F / 128.0F;

    public RiftArenaTentacleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RiftArenaTentacleEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.isInvisible()) return;

        float t = entity.tickCount + partialTick;
        float idSeed = entity.getId() * 1.37F;
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.14F + idSeed);
        float colorMix = 0.5F + 0.5F * Mth.sin(t * 0.08F + idSeed * 0.7F);
        float scale = Mth.clamp(entity.getBbWidth() * 0.85F, 0.90F, 2.20F);

        Matrix4f baseMat = poseStack.last().pose();

        // 1. Emissive pulsing void collar & ground disc sampled from existing rift_kraken texture
        VertexConsumer texConsumer = buffer.getBuffer(CombatFxClient.additiveEntityRenderType(TEXTURE));
        int tintR = Mth.floor(Mth.lerp(colorMix, 55.0F, 215.0F));
        int tintG = Mth.floor(Mth.lerp(colorMix, 238.0F, 105.0F));
        int tintB = 255;
        int collarAlphaBase = Mth.clamp(Mth.floor((0.42F + 0.22F * pulse) * 255.0F), 0, 255);
        int segs = 12;
        float collarBaseR = (1.18F + 0.12F * pulse) * scale;
        float collarTopR = (0.92F + 0.10F * pulse) * scale;
        float collarH = (2.15F + 0.30F * pulse) * scale;
        float spin = t * 0.022F + idSeed;

        for (int i = 0; i < segs; i++) {
            float a0 = spin + (float) (Math.PI * 2.0) * i / segs;
            float a1 = spin + (float) (Math.PI * 2.0) * (i + 1) / segs;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float nx = (c0 + c1) * 0.5F;
            float nz = (s0 + s1) * 0.5F;

            // Tapered vertical collar glowing around the tentacle base
            addTexturedEntityQuad(texConsumer, baseMat,
                    c0 * collarBaseR, 0.04F, s0 * collarBaseR,
                    c1 * collarBaseR, 0.04F, s1 * collarBaseR,
                    c1 * collarTopR, collarH, s1 * collarTopR,
                    c0 * collarTopR, collarH, s0 * collarTopR,
                    tintR, tintG, tintB, collarAlphaBase, 0, nx, 0.2F, nz);

            // Flat glowing base disc rooting the tentacle into the floor/water
            addTexturedEntityQuad(texConsumer, baseMat,
                    c0 * (collarBaseR * 0.18F), 0.03F, s0 * (collarBaseR * 0.18F),
                    c1 * (collarBaseR * 0.18F), 0.03F, s1 * (collarBaseR * 0.18F),
                    c1 * (collarBaseR * 1.48F), 0.03F, s1 * (collarBaseR * 1.48F),
                    c0 * (collarBaseR * 1.48F), 0.03F, s0 * (collarBaseR * 1.48F),
                    tintR, tintG, tintB, collarAlphaBase, 0, 0.0F, 1.0F, 0.0F);
        }

        // 2. Ground-level shockwave/ripple rings + soft low rift pillar + anchoring glow halo
        VertexConsumer fxConsumer = buffer.getBuffer(CombatFxClient.additiveColorRenderType());

        // Static deep-purple anchoring pool beneath the base
        float poolR = (1.65F + 0.18F * pulse) * scale;
        CombatFxClient.drawHorizontalShockRing(fxConsumer, baseMat, 0.0, 0.035, 0.0,
                0.22F * scale, poolR,
                CombatFxClient.DEEP_PURPLE, CombatFxClient.VOID_CYAN,
                0.38F + 0.14F * pulse, 0.0F, 20);

        // Two counter-phased expanding ripple rings for continuous dark rift energy flow
        for (int wave = 0; wave < 2; wave++) {
            float cycle = ((t * 0.032F) + (entity.getId() * 0.27F) + wave * 0.5F) % 1.0F;
            float eased = 1.0F - (1.0F - cycle) * (1.0F - cycle);
            float outerR = (0.65F + eased * 2.15F) * scale;
            float thickness = (0.42F * (1.0F - 0.5F * cycle)) * scale;
            float innerR = Math.max(0.05F, outerR - thickness);
            float fade = Mth.sin(cycle * (float) Math.PI) * (wave == 0 ? 0.56F : 0.40F);
            int innerColor = wave == 0 ? CombatFxClient.VOID_CYAN : CombatFxClient.RIFT_MAGENTA;
            int outerColor = wave == 0 ? CombatFxClient.DEEP_PURPLE : CombatFxClient.ABYSS_TEAL;

            CombatFxClient.drawHorizontalShockRing(fxConsumer, baseMat, 0.0, 0.05 + wave * 0.018, 0.0,
                    innerR, outerR, innerColor, outerColor, fade, 0.0F, 20);
        }

        // Low soft vertical rift shimmer sheath hugging the emerging tentacle trunk
        CombatFxClient.drawVerticalTaperedPillar(fxConsumer, baseMat, 0.0, 0.04, 0.0,
                (1.22F + 0.12F * pulse) * scale, (0.86F + 0.10F * pulse) * scale,
                (2.75F + 0.40F * pulse) * scale,
                colorMix > 0.5F ? CombatFxClient.VOID_CYAN : CombatFxClient.DEEP_PURPLE,
                CombatFxClient.RIFT_MAGENTA,
                0.36F + 0.12F * pulse, 0.0F, 14);

        // Camera-facing additive base glow halo so the anchor reads clearly at horizontal eye level
        Quaternionf camRot = this.entityRenderDispatcher.cameraOrientation();
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.45F * scale, 0.0F);
        poseStack.mulPose(camRot);
        CombatFxClient.drawBillboardGlow(fxConsumer, poseStack.last().pose(), 0.0F, 0.0F, 0.0F,
                (2.05F + 0.28F * pulse) * scale,
                CombatFxClient.VOID_CYAN, CombatFxClient.DEEP_PURPLE,
                0.24F + 0.10F * pulse, 14);
        poseStack.popPose();
    }

    private static void addTexturedEntityQuad(VertexConsumer vc, Matrix4f mat,
                                              float x0, float y0, float z0,
                                              float x1, float y1, float z1,
                                              float x2, float y2, float z2,
                                              float x3, float y3, float z3,
                                              int r, int g, int b, int aBottom, int aTop,
                                              float nx, float ny, float nz) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, aBottom).setUv(CORE_U0, CORE_V1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, aBottom).setUv(CORE_U1, CORE_V1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, aTop).setUv(CORE_U1, CORE_V0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, aTop).setUv(CORE_U0, CORE_V0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(nx, ny, nz);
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
