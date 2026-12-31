package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.qitb.qitbcommand.CityBorderRenderer;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.network.WorldGlowPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;

import java.util.Collections;
import java.util.List;

@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public class CityBorderClientRenderer {
    private static final ResourceLocation BORDER_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/forcefield.png");
    private static final float SCROLL_SPEED = 0.05f;

    private static RenderType getBorderRenderType(ResourceLocation texture) {
        return RenderType.create(
            "qitb_city_border",
            DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                .setShaderState(RenderType.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
                .setDepthTestState(RenderType.LEQUAL_DEPTH_TEST)
                .setWriteMaskState(RenderType.COLOR_DEPTH_WRITE)
                .setCullState(RenderType.NO_CULL)
                .createCompositeState(false)
        );
    }

    private static boolean isBordersVisible() {
        try {
            java.lang.reflect.Field f = ClientWorldEffects.class.getDeclaredField("showBorders");
            f.setAccessible(true);
            return f.getBoolean(null);
        } catch (Exception e) {
            return true;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<WorldGlowPayload.BorderInfo> getSyncedCities() {
        try {
            java.lang.reflect.Field f = ClientWorldEffects.class.getDeclaredField("cities");
            f.setAccessible(true);
            Object obj = f.get(null);
            if (obj instanceof List) {
                return (List<WorldGlowPayload.BorderInfo>) obj;
            }
        } catch (Exception e) {
            // ignore
        }
        return Collections.emptyList();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;

            List<WorldGlowPayload.BorderInfo> cities = getSyncedCities();
            if (!isBordersVisible() || cities.isEmpty()) return;

            var textureManager = mc.getTextureManager();
            if (textureManager != null) {
                var tex = textureManager.getTexture(BORDER_TEXTURE);
                if (tex != null) {
                    tex.bind();
                    GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
                    GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
                }
            }

            PoseStack poseStack = event.getPoseStack();
            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            RenderType renderType = getBorderRenderType(BORDER_TEXTURE);
            VertexConsumer buffer = bufferSource.getBuffer(renderType);

            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float levelTime = mc.level.getGameTime();
            float scroll = ((levelTime + partialTick) * SCROLL_SPEED) % 1.0f;

            renderGeometry(poseStack, buffer, mc, scroll, cities);
            bufferSource.endBatch(renderType);
        }
    }

    private static void renderGeometry(PoseStack poseStack, VertexConsumer buffer, Minecraft mc, float vScroll, List<WorldGlowPayload.BorderInfo> cities) {
        double camX = mc.gameRenderer.getMainCamera().getPosition().x;
        double camY = mc.gameRenderer.getMainCamera().getPosition().y;
        double camZ = mc.gameRenderer.getMainCamera().getPosition().z;

        float r = CityBorderRenderer.BORDER_RADIUS;
        float minY = -16f;
        float maxY = 48f;
        float height = maxY - minY;
        float uMax = (r * 2f) / 32.0f;
        float vMax = height / 32.0f;

        float[][] edges = {
            {-r, -r, r, -r},
            {r, -r, r, r},
            {r, r, -r, r},
            {-r, r, -r, -r}
        };

        for (WorldGlowPayload.BorderInfo b : cities) {
            BlockPos flagPos = b.pos();
            double worldX = flagPos.getX() + 0.5;
            double worldZ = flagPos.getZ() + 0.5;

            poseStack.pushPose();
            poseStack.translate(worldX - camX, flagPos.getY() - camY, worldZ - camZ);

            for (float[] edge : edges) {
                float x1 = edge[0];
                float z1 = edge[1];
                float x2 = edge[2];
                float z2 = edge[3];

                float v1 = 0.0f + vScroll;
                float v2 = vMax + vScroll;

                int light = 0xF000F0;
                int overlay = 0;

                buffer.addVertex(poseStack.last().pose(), x1, minY, z1)
                      .setColor(255, 255, 255, 200)
                      .setUv(0.0f, v1)
                      .setOverlay(overlay)
                      .setLight(light)
                      .setNormal(poseStack.last(), 0, 1, 0);

                buffer.addVertex(poseStack.last().pose(), x2, minY, z2)
                      .setColor(255, 255, 255, 200)
                      .setUv(uMax, v1)
                      .setOverlay(overlay)
                      .setLight(light)
                      .setNormal(poseStack.last(), 0, 1, 0);

                buffer.addVertex(poseStack.last().pose(), x2, maxY, z2)
                      .setColor(255, 255, 255, 200)
                      .setUv(uMax, v2)
                      .setOverlay(overlay)
                      .setLight(light)
                      .setNormal(poseStack.last(), 0, 1, 0);

                buffer.addVertex(poseStack.last().pose(), x1, maxY, z1)
                      .setColor(255, 255, 255, 200)
                      .setUv(0.0f, v2)
                      .setOverlay(overlay)
                      .setLight(light)
                      .setNormal(poseStack.last(), 0, 1, 0);
            }

            poseStack.popPose();
        }
    }
}
