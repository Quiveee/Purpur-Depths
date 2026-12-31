package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.SabreCombat;
import com.qitb.qitbcommand.network.CombatFxPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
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

    private static int thrustTicks;
    private static int thrustLength = 1;

    private static int castTicks;
    private static int castLength = 1;
    private static int castStep;

    private static int meterCharge;
    private static int meterCast;
    private static int meterWindow;

    public static void handle(CombatFxPayload payload) {
        if (payload.fxType() == 8) { // charge meter and combo state
            meterCharge = (int) payload.intensity();
            meterCast = (int) payload.scale();
            meterWindow = payload.durationTicks();
            return;
        }
        if (payload.fxType() == 11) { // first-person rift pose
            castStep = (int) payload.scale();
            castLength = Math.max(1, payload.durationTicks());
            castTicks = castLength;
            return;
        }
        if (payload.fxType() == 6) { // first-person thrust pose for the local player
            thrustLength = Math.max(1, payload.durationTicks());
            thrustTicks = thrustLength;
            return;
        }
        EFFECTS.add(new Fx(payload));
    }

    /** 0..1 through the Trench Dash thrust, or -1 when idle. */
    public static float thrustProgress(float partialTick) {
        return thrustTicks <= 0 ? -1.0F
                : Mth.clamp((thrustLength - thrustTicks + partialTick) / thrustLength, 0.0F, 1.0F);
    }

    /** 0..1 through the current rift pose, or -1 when idle. */
    public static float castProgress(float partialTick) {
        return castTicks <= 0 ? -1.0F
                : Mth.clamp((castLength - castTicks + partialTick) / castLength, 0.0F, 1.0F);
    }

    /** Which combo step (0-2) the current rift pose belongs to. */
    public static int castStep() {
        return castStep;
    }

    /** Charge bar under the crosshair, with three combo pips while a chain is open. */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()
                || !(mc.player.getMainHandItem().is(ModItems.VOID_TRENCH_SABRE.get())
                || mc.player.getOffhandItem().is(ModItems.VOID_TRENCH_SABRE.get()))) {
            return;
        }
        GuiGraphics gui = event.getGuiGraphics();
        int width = 40;
        int left = gui.guiWidth() / 2 - width / 2;
        int top = gui.guiHeight() / 2 + 18;

        gui.fill(left - 1, top - 1, left + width + 1, top + 3, 0x90000000);
        int color = 0xFF7A3FC4;
        if (meterCharge >= SabreCombat.EXECUTE_COST) { // full: pulse
            color = (mc.player.tickCount / 5) % 2 == 0 ? 0xFFF0C8F8 : 0xFF9B4DFF;
        }
        gui.fill(left, top, left + width * meterCharge / SabreCombat.MAX_CHARGE, top + 2, color);

        if (meterWindow <= 0) return;
        int pipsLeft = gui.guiWidth() / 2 - 8;
        for (int i = 0; i < SabreCombat.COMBO_STEPS; i++) {
            int x = pipsLeft + i * 6;
            gui.fill(x, top + 5, x + 4, top + 8, i < meterCast ? 0xFFF0C8F8 : 0x90000000);
        }
        // time left to land the next hit
        int remaining = width * meterWindow / SabreCombat.COMBO_WINDOW_TICKS;
        gui.fill(left, top + 10, left + remaining, top + 11, 0xC09B4DFF);
    }

    /** Types 3 and up age in game ticks, so their timing does not depend on the frame rate. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            EFFECTS.clear();
            thrustTicks = 0;
            castTicks = 0;
            meterCharge = meterCast = meterWindow = 0;
            return;
        }
        if (mc.isPaused()) return;
        if (thrustTicks > 0) thrustTicks--;
        if (castTicks > 0) castTicks--;
        if (meterWindow > 0) meterWindow--;
        EFFECTS.removeIf(fx -> fx.fxType >= 3 && ++fx.age > fx.duration);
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
            if (fx.fxType < 3) {
                fx.age++;
                if (fx.age > fx.duration) {
                    it.remove();
                    continue;
                }
            }
            float life = 1.0f - (float) fx.age / (float) fx.duration;
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            switch (fx.fxType) {
                case 0 -> {
                    renderSlashArc(buf, mat, fx, life);
                    drew = true;
                }
                case 1 -> {
                    renderShockwave(buf, mat, fx, life);
                    drew = true;
                }
                case 3, 9, 10 -> {
                    renderRiftWave(buf, mat, fx, partial);
                    drew = true;
                }
                case 4 -> {
                    renderSabreCut(buf, mat, fx, partial);
                    drew = true;
                }
                case 5 -> {
                    renderImplosion(buf, mat, fx, partial);
                    drew = true;
                }
                case 7 -> {
                    renderDashStreak(buf, mat, fx, partial);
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

    // ---- Void-Trench Sabre ----

    private static final int VOID_BLACK = 0x14101C;
    private static final int DEEP_VIOLET = 0x5E3490;
    private static final int PALE_VIOLET = 0xF0C8F8;

    /** Crescent that flies along the look direction. fx.intensity carries the pitch, fx.scale the reach. */
    private static void renderRiftWave(BufferBuilder buf, Matrix4f mat, Fx fx, float partial) {
        double age = fx.age + partial;
        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        Vec3 fwd = Vec3.directionFromRotation(fx.intensity, fx.yaw);
        Vec3 side = fwd.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 top = side.cross(fwd).normalize();
        // keep roll and width in step with SabreEffectManager
        float roll = fx.fxType == 9 ? -0.38f : fx.fxType == 10 ? 0.0f : 0.38f;
        double width = fx.fxType == 10 ? 1.35 : 1.0;
        Vec3 right = side.scale(Mth.cos(roll)).add(top.scale(Mth.sin(roll)));
        Vec3 up = top.scale(Mth.cos(roll)).subtract(side.scale(Mth.sin(roll)));

        double front = Math.min(fx.scale, 1.0 + age);
        float fade = age < 8 ? 1.0f : Math.max(0.0f, 1.0f - (float) ((age - 8) / Math.max(1, fx.duration - 8)));
        double half = (1.0 + 1.3 * Math.min(1.0, front / 4.0)) * width;
        int segs = 18;
        for (int echo = 2; echo >= 0; echo--) {
            double f = front - echo * 1.1;
            if (f < 0.6) continue;
            float a = fade * (echo == 0 ? 1.0f : echo == 1 ? 0.45f : 0.2f);
            for (int i = 0; i < segs; i++) {
                double s0 = -1.0 + 2.0 * i / segs;
                double s1 = -1.0 + 2.0 * (i + 1) / segs;
                double t0 = 1.0 - s0 * s0;
                double t1 = 1.0 - s1 * s1;
                Vec3 p0 = origin.add(fwd.scale(f - s0 * s0 * 1.1)).add(right.scale(s0 * half));
                Vec3 p1 = origin.add(fwd.scale(f - s1 * s1 * 1.1)).add(right.scale(s1 * half));
                // dark wake, violet body, pale leading rim
                band(buf, mat, p0, p1, p0.subtract(fwd.scale(1.5 * t0)), p1.subtract(fwd.scale(1.5 * t1)),
                        VOID_BLACK, 0.85f * a, VOID_BLACK, 0.0f);
                band(buf, mat, p0, p1, p0.subtract(fwd.scale(0.5 * t0)), p1.subtract(fwd.scale(0.5 * t1)),
                        fx.color, 0.9f * a, DEEP_VIOLET, 0.25f * a);
                band(buf, mat, p0.add(fwd.scale(0.09 * t0)), p1.add(fwd.scale(0.09 * t1)), p0, p1,
                        PALE_VIOLET, 0.95f * a, fx.color, 0.9f * a);
                // upright fin, so the wave still reads when seen from directly behind
                band(buf, mat, p0, p1, p0.add(up.scale(0.34 * t0)), p1.add(up.scale(0.34 * t1)),
                        fx.color, 0.8f * a, VOID_BLACK, 0.0f);
                band(buf, mat, p0, p1, p0.subtract(up.scale(0.34 * t0)), p1.subtract(up.scale(0.34 * t1)),
                        fx.color, 0.8f * a, VOID_BLACK, 0.0f);
            }
        }
    }

    /** Diagonal crescent through the point of impact, facing the attacker. fx.yaw is in degrees. */
    private static void renderSabreCut(BufferBuilder buf, Matrix4f mat, Fx fx, float partial) {
        float t = Mth.clamp((fx.age + partial) / fx.duration, 0.0f, 1.0f);
        float drawn = Math.min(1.0f, t / 0.45f);
        float a = t < 0.45f ? 1.0f : 1.0f - (t - 0.45f) / 0.55f;
        Vec3 right = Vec3.directionFromRotation(0.0f, fx.yaw + 90.0f);
        Vec3 up = new Vec3(0, 1, 0);
        double radius = fx.scale * 0.75;
        double middle = Math.toRadians(130.0);
        Vec3 pivot = new Vec3(fx.x, fx.y, fx.z)
                .subtract(right.scale(Math.cos(middle) * radius)).subtract(up.scale(Math.sin(middle) * radius));
        double start = middle - Math.toRadians(75.0);
        double span = Math.toRadians(150.0);
        int segs = 16;
        for (int i = 0; i < segs; i++) {
            double k0 = (double) i / segs;
            double k1 = (double) (i + 1) / segs;
            if (k0 > drawn) break;
            Vec3 d0 = right.scale(Math.cos(start + span * k0)).add(up.scale(Math.sin(start + span * k0)));
            Vec3 d1 = right.scale(Math.cos(start + span * k1)).add(up.scale(Math.sin(start + span * k1)));
            double w0 = fx.scale * 0.3 * Math.sin(Math.PI * k0);
            double w1 = fx.scale * 0.3 * Math.sin(Math.PI * k1);
            Vec3 o0 = pivot.add(d0.scale(radius));
            Vec3 o1 = pivot.add(d1.scale(radius));
            band(buf, mat, o0, o1, pivot.add(d0.scale(radius - w0)), pivot.add(d1.scale(radius - w1)),
                    VOID_BLACK, 0.9f * a, VOID_BLACK, 0.0f);
            band(buf, mat, o0, o1, pivot.add(d0.scale(radius - w0 * 0.4)), pivot.add(d1.scale(radius - w1 * 0.4)),
                    fx.color, 0.95f * a, DEEP_VIOLET, 0.4f * a);
            band(buf, mat, o0, o1, pivot.add(d0.scale(radius + w0 * 0.12)), pivot.add(d1.scale(radius + w1 * 0.12)),
                    PALE_VIOLET, a, fx.color, 0.0f);
        }
    }

    /** Three rings collapsing onto the victim, then a pale flash ring bursting out. */
    private static void renderImplosion(BufferBuilder buf, Matrix4f mat, Fx fx, float partial) {
        float t = Mth.clamp((fx.age + partial) / fx.duration, 0.0f, 1.0f);
        Vec3 c = new Vec3(fx.x, fx.y, fx.z);
        Vec3 x = new Vec3(1, 0, 0);
        Vec3 y = new Vec3(0, 1, 0);
        Vec3 z = new Vec3(0, 0, 1);
        if (t < 0.6f) {
            float k = t / 0.6f;
            double r = fx.scale * (1.0 - k * k) + 0.15;
            ring(buf, mat, c, x, z, r, 0.3, fx.color, 0.9f);
            ring(buf, mat, c, x, y, r * 0.9, 0.22, fx.color, 0.75f);
            ring(buf, mat, c, z, y, r * 0.8, 0.22, DEEP_VIOLET, 0.75f);
        } else {
            float k = (t - 0.6f) / 0.4f;
            double r = fx.scale * 1.4 * Math.sqrt(k);
            ring(buf, mat, c, x, z, r, 0.35 * (1.0f - k), PALE_VIOLET, 1.0f - k);
            ring(buf, mat, c, x, z, r * 0.7, 0.5 * (1.0f - k), VOID_BLACK, 0.8f * (1.0f - k));
        }
    }

    private static void renderDashStreak(BufferBuilder buf, Matrix4f mat, Fx fx, float partial) {
        float age = fx.age + partial;
        float a = Math.max(0.0f, 1.0f - age / fx.duration);
        Vec3 fwd = Vec3.directionFromRotation(fx.intensity, fx.yaw);
        Vec3 side = fwd.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 top = side.cross(fwd).normalize();
        Vec3 tail = new Vec3(fx.x, fx.y - 0.35, fx.z);
        Vec3 head = tail.add(fwd.scale(fx.scale * Math.min(1.0f, age / 4.0f)));
        for (Vec3 axis : new Vec3[] {side, top}) {
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 wide = axis.scale(sign * 0.55);
                band(buf, mat, tail, head, tail, head.add(wide), fx.color, 0.55f * a, VOID_BLACK, 0.0f);
                Vec3 thin = axis.scale(sign * 0.1);
                band(buf, mat, tail, head, tail, head.add(thin), PALE_VIOLET, 0.7f * a, fx.color, 0.2f * a);
            }
        }
    }

    private static void ring(BufferBuilder buf, Matrix4f mat, Vec3 c, Vec3 u, Vec3 v,
                             double radius, double width, int color, float alpha) {
        int segs = 24;
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2.0 * i / segs;
            double a1 = Math.PI * 2.0 * (i + 1) / segs;
            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            double inner = Math.max(0.0, radius - width);
            band(buf, mat, c.add(d0.scale(radius)), c.add(d1.scale(radius)),
                    c.add(d0.scale(inner)), c.add(d1.scale(inner)), color, alpha, color, 0.0f);
        }
    }

    /** Quad between edge a0-a1 and edge b0-b1, with its own colour and alpha on each edge. */
    private static void band(BufferBuilder buf, Matrix4f mat, Vec3 a0, Vec3 a1, Vec3 b0, Vec3 b1,
                             int colorA, float alphaA, int colorB, float alphaB) {
        vertex(buf, mat, a0, colorA, alphaA);
        vertex(buf, mat, a1, colorA, alphaA);
        vertex(buf, mat, b1, colorB, alphaB);
        vertex(buf, mat, b0, colorB, alphaB);
    }

    private static void vertex(BufferBuilder buf, Matrix4f mat, Vec3 p, int color, float alpha) {
        buf.addVertex(mat, (float) p.x, (float) p.y, (float) p.z).setColor(
                ((color >> 16) & 255) / 255.0f, ((color >> 8) & 255) / 255.0f, (color & 255) / 255.0f,
                Mth.clamp(alpha, 0.0f, 1.0f));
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
