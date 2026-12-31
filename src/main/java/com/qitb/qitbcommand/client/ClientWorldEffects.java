package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.network.WorldGlowPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public class ClientWorldEffects {
    private static boolean showBorders = true;
    private static List<WorldGlowPayload.BorderInfo> cities = new ArrayList<>();
    private static List<BlockPos> relays = new ArrayList<>();

    private static boolean wasInDesolateRifts = false;
    private static SoundInstance activeCustomSound = null;

    public static void update(WorldGlowPayload payload) {
        showBorders = payload.showBorders();
        cities = payload.cities();
        relays = payload.relays();
    }

    public static void setActiveCustomSound(SoundInstance sound) {
        activeCustomSound = sound;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (wasInDesolateRifts) {
                mc.getMusicManager().stopPlaying();
                mc.getSoundManager().stop(null, SoundSource.MUSIC);
                mc.getSoundManager().stop(null, SoundSource.AMBIENT);
                if (activeCustomSound != null) {
                    mc.getSoundManager().stop(activeCustomSound);
                    activeCustomSound = null;
                }
            }
            wasInDesolateRifts = false;
            return;
        }

        Holder<Biome> biomeHolder = mc.level.getBiome(mc.player.blockPosition());
        boolean inDesolateRifts = biomeHolder.unwrapKey()
                .map(key -> key.location().equals(ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts")))
                .orElse(false);

        if (wasInDesolateRifts && !inDesolateRifts) {
            mc.getMusicManager().stopPlaying();
            mc.getSoundManager().stop(null, SoundSource.MUSIC);
            mc.getSoundManager().stop(null, SoundSource.AMBIENT);
            if (activeCustomSound != null) {
                mc.getSoundManager().stop(activeCustomSound);
                activeCustomSound = null;
            }
        }

        wasInDesolateRifts = inDesolateRifts;
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if ((!showBorders || cities.isEmpty()) && relays.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();

        float gameTime = mc.level.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float timeTotal = gameTime + partialTick;
        float speed = 0.05f;
        float vShift = (timeTotal * speed) % 1.0f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);

        ResourceLocation tileTex = ResourceLocation.withDefaultNamespace("textures/block/water_still.png");
        RenderSystem.setShaderTexture(0, tileTex);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);

        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        boolean drew = false;

        float animTime = timeTotal * 0.06f;

        // 1. Smooth translucent vertical City Charter border curtains
        if (showBorders) {
            double py = mc.player.getY();
            float baseBottom = (float) Math.max(mc.level.getMinBuildHeight(), py - 18.0);
            float baseTop = (float) (py + 22.0);

            for (WorldGlowPayload.BorderInfo b : cities) {
                BlockPos c = b.pos();
                if (!c.closerThan(mc.player.blockPosition(), 160.0)) continue;

                float r = b.capital() ? 0.96f : 0.22f;
                float g = b.capital() ? 0.78f : 0.85f;
                float bl = b.capital() ? 0.22f : 0.96f;
                float pulse = 0.08f + 0.03f * (float) Math.sin(animTime);

                float minX = c.getX() - 64f;
                float maxX = c.getX() + 65f;
                float minZ = c.getZ() - 64f;
                float maxZ = c.getZ() + 65f;

                addTexturedFadeQuad(buf, mat, minX, baseBottom, minZ, maxX, baseTop, minZ, r, g, bl, pulse, vShift);
                addTexturedFadeQuad(buf, mat, minX, baseBottom, maxZ, maxX, baseTop, maxZ, r, g, bl, pulse, vShift);
                addTexturedFadeQuad(buf, mat, minX, baseBottom, minZ, minX, baseTop, maxZ, r, g, bl, pulse, vShift);
                addTexturedFadeQuad(buf, mat, maxX, baseBottom, minZ, maxX, baseTop, maxZ, r, g, bl, pulse, vShift);
                drew = true;
            }
        }

        // 2. Smooth pulsing underwater light shaft above nearby Sunken Relays
        for (BlockPos rp : relays) {
            if (!rp.closerThan(mc.player.blockPosition(), 140.0)) continue;
            float pulse = 0.14f + 0.06f * (float) Math.sin(animTime * 1.4f + rp.getX());
            float cx = rp.getX() + 0.5f;
            float cz = rp.getZ() + 0.5f;
            float h = 0.34f;
            float y0 = rp.getY() + 0.95f;
            float y1 = Math.max(y0 + 14f, 62.8f);

            addTexturedFadeQuad(buf, mat, cx - h, y0, cz - h, cx + h, y1, cz - h, 0.22f, 0.94f, 1.0f, pulse, vShift);
            addTexturedFadeQuad(buf, mat, cx - h, y0, cz + h, cx + h, y1, cz + h, 0.22f, 0.94f, 1.0f, pulse, vShift);
            addTexturedFadeQuad(buf, mat, cx - h, y0, cz - h, cx - h, y1, cz + h, 0.22f, 0.94f, 1.0f, pulse, vShift);
            addTexturedFadeQuad(buf, mat, cx + h, y0, cz - h, cx + h, y1, cz + h, 0.22f, 0.94f, 1.0f, pulse, vShift);
            drew = true;
        }

        if (drew) {
            MeshData mesh = buf.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void addTexturedFadeQuad(BufferBuilder buf, Matrix4f mat,
                                            float x1, float y1, float z1,
                                            float x2, float y2, float z2,
                                            float r, float g, float b, float alpha,
                                            float vShift) {
        float widthU = 4.0f;
        float heightV = 2.0f;
        buf.addVertex(mat, x1, y1, z1).setUv(0.0f, vShift + heightV).setColor(r, g, b, alpha);
        buf.addVertex(mat, x2, y1, z2).setUv(widthU, vShift + heightV).setColor(r, g, b, alpha);
        buf.addVertex(mat, x2, y2, z2).setUv(widthU, vShift).setColor(r, g, b, 0.0f);
        buf.addVertex(mat, x1, y2, z1).setUv(0.0f, vShift).setColor(r, g, b, 0.0f);
    }
}
