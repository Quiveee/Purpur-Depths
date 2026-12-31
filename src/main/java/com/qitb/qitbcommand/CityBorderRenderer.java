package com.qitb.qitbcommand;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.qitb.qitbcommand.client.ClientWorldEffects;
import com.qitb.qitbcommand.network.WorldGlowPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.opengl.GL11;

import java.util.*;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public class CityBorderRenderer {
    public static final int BORDER_RADIUS = 64;
    private static final Set<UUID> HIDDEN_BORDERS = new HashSet<>();
    private static int ticks = 0;

    private static final ResourceLocation BORDER_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/forcefield.png");
    private static final float SCROLL_SPEED = 0.05f;

    public static boolean toggle(UUID id) {
        if (HIDDEN_BORDERS.contains(id)) {
            HIDDEN_BORDERS.remove(id);
            return true;
        } else {
            HIDDEN_BORDERS.add(id);
            return false;
        }
    }

    public static boolean isVisible(UUID id) {
        return !HIDDEN_BORDERS.contains(id);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ticks++;
        if (ticks % 20 != 0) return;

        ServerLevel overworld = event.getServer().overworld();
        EmpireSavedData data = EmpireSavedData.get(overworld);
        var relays = List.copyOf(OceanSalvageSpawner.getRelays());

        for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
            EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
            List<WorldGlowPayload.BorderInfo> borders = new ArrayList<>(pd.cities.size());
            for (EmpireSavedData.CityEntry ce : pd.cities) {
                borders.add(new WorldGlowPayload.BorderInfo(ce.pos, ce.capital));
            }
            PacketDistributor.sendToPlayer(sp, new WorldGlowPayload(isVisible(sp.getUUID()), borders, relays));
        }
    }

    @EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
    public static class ClientHandler {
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

                // Bind tileable texture with REPEAT wrapping enabled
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
                // Shift u and/or v texture coordinates each frame using (level.getGameTime() + partialTick) * speed (modulo 1.0f)
                float scroll = ((levelTime + partialTick) * SCROLL_SPEED) % 1.0f;

                renderGeometry(poseStack, buffer, mc, scroll, cities);

                bufferSource.endBatch(renderType);
            }
        }

        private static void renderGeometry(PoseStack poseStack, VertexConsumer buffer, Minecraft mc, float vScroll, List<WorldGlowPayload.BorderInfo> cities) {
            double camX = mc.gameRenderer.getMainCamera().getPosition().x;
            double camY = mc.gameRenderer.getMainCamera().getPosition().y;
            double camZ = mc.gameRenderer.getMainCamera().getPosition().z;

            int segments = 32;
            float height = 128f;
            float minY = -64f;
            float maxY = minY + height;

            for (WorldGlowPayload.BorderInfo b : cities) {
                BlockPos flagPos = b.pos();
                double worldX = flagPos.getX() + 0.5;
                double worldZ = flagPos.getZ() + 0.5;

                poseStack.pushPose();
                poseStack.translate(worldX - camX, -camY, worldZ - camZ);

                for (int i = 0; i < segments; i++) {
                    double angle1 = (i / (double) segments) * Math.PI * 2.0;
                    double angle2 = ((i + 1) / (double) segments) * Math.PI * 2.0;

                    float x1 = (float) (Math.cos(angle1) * BORDER_RADIUS);
                    float z1 = (float) (Math.sin(angle1) * BORDER_RADIUS);
                    float x2 = (float) (Math.cos(angle2) * BORDER_RADIUS);
                    float z2 = (float) (Math.sin(angle2) * BORDER_RADIUS);

                    float u1 = (float) i / segments * 4.0f;
                    float u2 = (float) (i + 1) / segments * 4.0f;

                    // Animate texture using UV scrolling with vScroll = ((level.getGameTime() + partialTick) * speed) % 1.0f
                    float v1 = 0.0f + vScroll;
                    float v2 = 4.0f + vScroll;

                    int light = 0xF000F0;
                    int overlay = 0;

                    buffer.addVertex(poseStack.last().pose(), x1, minY, z1)
                          .setColor(255, 255, 255, 200)
                          .setUv(u1, v1)
                          .setOverlay(overlay)
                          .setLight(light)
                          .setNormal(poseStack.last(), 0, 1, 0);

                    buffer.addVertex(poseStack.last().pose(), x2, minY, z2)
                          .setColor(255, 255, 255, 200)
                          .setUv(u2, v1)
                          .setOverlay(overlay)
                          .setLight(light)
                          .setNormal(poseStack.last(), 0, 1, 0);

                    buffer.addVertex(poseStack.last().pose(), x2, maxY, z2)
                          .setColor(255, 255, 255, 200)
                          .setUv(u2, v2)
                          .setOverlay(overlay)
                          .setLight(light)
                          .setNormal(poseStack.last(), 0, 1, 0);

                    buffer.addVertex(poseStack.last().pose(), x1, maxY, z1)
                          .setColor(255, 255, 255, 200)
                          .setUv(u1, v2)
                          .setOverlay(overlay)
                          .setLight(light)
                          .setNormal(poseStack.last(), 0, 1, 0);
                }

                poseStack.popPose();
            }
        }
    }
}
