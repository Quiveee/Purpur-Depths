package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.network.CombatFxPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CombatFxClient {
    private static final List<Fx> EFFECTS = new ArrayList<>();
    private static int tick;
    private static final Random RANDOM = new Random();

    public static void handle(CombatFxPayload payload) {
        EFFECTS.add(new Fx(payload));
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        tick++;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean drew = false;
        Iterator<Fx> it = EFFECTS.iterator();
        while (it.hasNext()) {
            Fx fx = it.next();
            fx.age++;
            if (fx.age > fx.duration) {
                it.remove();
                continue;
            }
            float life = 1.0f - (float) fx.age / (float) fx.duration;
            switch (fx.fxType) {
                case 0 -> {
                    renderSlashArc(buf, mat, fx, life);
                    drew = true;
                }
                case 1 -> {
                    renderShockwave(buf, mat, fx, life);
                    drew = true;
                }
            }
        }
        if (drew) {
            MeshData mesh = buf.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float shake = 0.0f;
        for (Fx fx : EFFECTS) {
            if (fx.fxType == 2 && fx.age <= fx.duration) {
                float life = 1.0f - (float) fx.age / (float) fx.duration;
                shake = Math.max(shake, fx.intensity * life);
            }
        }
        if (shake > 0.001f) {
            RANDOM.setSeed(tick);
            float jitter = (RANDOM.nextFloat() - 0.5f) * shake * 3.0f;
            event.setRoll(event.getRoll() + jitter);
            event.setYaw(event.getYaw() + jitter * 0.5f);
            event.setPitch(event.getPitch() - jitter * 0.5f);
        }
    }

    private static void renderSlashArc(BufferBuilder buf, Matrix4f mat, Fx fx, float life) {
        float r = ((fx.color >> 16) & 255) / 255.0f;
        float g = ((fx.color >> 8) & 255) / 255.0f;
        float b = (fx.color & 255) / 255.0f;
        float a = 0.5f * life;
        double cx = fx.x, cy = fx.y, cz = fx.z;
        float yaw = fx.yaw;
        float inner = fx.scale * 0.30f;
        float outer = fx.scale * 1.05f;
        int segs = 12;
        float span = 1.7f;
        float start = yaw - span * 0.5f;
        for (int i = 0; i < segs; i++) {
            float a0 = start + span * i / segs;
            float a1 = start + span * (i + 1) / segs;
            addQuad(buf, mat,
                    cx + Math.cos(a0) * inner, cy, cz + Math.sin(a0) * inner,
                    cx + Math.cos(a0) * outer, cy, cz + Math.sin(a0) * outer,
                    cx + Math.cos(a1) * outer, cy, cz + Math.sin(a1) * outer,
                    cx + Math.cos(a1) * inner, cy, cz + Math.sin(a1) * inner,
                    r, g, b, a);
        }
    }

    private static void renderShockwave(BufferBuilder buf, Matrix4f mat, Fx fx, float life) {
        float r = ((fx.color >> 16) & 255) / 255.0f;
        float g = ((fx.color >> 8) & 255) / 255.0f;
        float b = (fx.color & 255) / 255.0f;
        float a = 0.45f * life;
        double cx = fx.x, cy = fx.y, cz = fx.z;
        float radius = fx.scale * (1.0f - life);
        float thickness = 0.08f * fx.scale;
        int segs = 24;
        for (int i = 0; i < segs; i++) {
            float ang0 = (float) (Math.PI * 2.0) * i / segs;
            float ang1 = (float) (Math.PI * 2.0) * (i + 1) / segs;
            float innerR = Math.max(0.0f, radius - thickness);
            float outerR = radius + thickness;
            addQuad(buf, mat,
                    cx + Math.cos(ang0) * innerR, cy, cz + Math.sin(ang0) * innerR,
                    cx + Math.cos(ang0) * outerR, cy, cz + Math.sin(ang0) * outerR,
                    cx + Math.cos(ang1) * outerR, cy, cz + Math.sin(ang1) * outerR,
                    cx + Math.cos(ang1) * innerR, cy, cz + Math.sin(ang1) * innerR,
                    r, g, b, a);
        }
    }

    private static void addQuad(BufferBuilder buf, Matrix4f mat,
                                double x1, double y1, double z1,
                                double x2, double y2, double z2,
                                double x3, double y3, double z3,
                                double x4, double y4, double z4,
                                float r, float g, float b, float a) {
        buf.addVertex(mat, (float) x1, (float) y1, (float) z1).setColor(r, g, b, a);
        buf.addVertex(mat, (float) x2, (float) y2, (float) z2).setColor(r, g, b, a);
        buf.addVertex(mat, (float) x3, (float) y3, (float) z3).setColor(r, g, b, a);
        buf.addVertex(mat, (float) x4, (float) y4, (float) z4).setColor(r, g, b, a);
    }

    private static final class Fx {
        final int fxType;
        final double x, y, z;
        final float yaw;
        final int color;
        final float scale;
        final float intensity;
        final int duration;
        int age;

        Fx(CombatFxPayload p) {
            this.fxType = p.fxType();
            this.x = p.x();
            this.y = p.y();
            this.z = p.z();
            this.yaw = p.yaw();
            this.color = p.color();
            this.scale = p.scale();
            this.intensity = p.intensity();
            this.duration = Math.max(1, p.durationTicks());
            this.age = 0;
        }
    }
}
