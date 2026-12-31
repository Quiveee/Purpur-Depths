package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.SabreCombat;
import com.qitb.qitbcommand.network.CombatFxPayload;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CombatFxClient {
    public static final int VOID_CYAN = 0x22E8FF;
    public static final int DEEP_PURPLE = 0x6A22CC;
    public static final int RIFT_MAGENTA = 0xD84CFF;
    public static final int ABYSS_TEAL = 0x0FA8B8;
    public static final int CORE_FLASH = 0xC8FAFF;

    private static final int MAX_EFFECTS = 160;
    private static final int MAX_WORLD_VFX = 96;
    private static final int FX_PRESSURE_GEYSER = 12; // keep in step with TidebreakerCombat
    private static final int FX_TIDAL_SURGE = 13;     // keep in step with TidebreakerCombat

    private static final List<Fx> EFFECTS = new ArrayList<>();
    private static final List<WorldVfx> WORLD_VFX = new ArrayList<>();
    private static Object lastLevel;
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

    public static RenderType additiveColorRenderType() {
        return FxRenderTypes.ADDITIVE_COLOR;
    }

    public static RenderType additiveEntityRenderType(ResourceLocation texture) {
        return FxRenderTypes.additiveEntity(texture);
    }

    public static void clearWorldEffects() {
        EFFECTS.clear();
        WORLD_VFX.clear();
        thrustTicks = 0;
        castTicks = 0;
        meterCharge = meterCast = meterWindow = 0;
        lastLevel = null;
    }

    public static void spawnShockwaveRing(double x, double y, double z,
                                          float startRadius, float endRadius, float ringWidth,
                                          int outerColor, int innerColor,
                                          float alpha, int durationTicks, boolean dualPulse) {
        addWorldVfx(WorldVfx.shockwave(x, y, z, startRadius, endRadius, ringWidth,
                outerColor, innerColor, alpha, durationTicks, dualPulse));
    }

    public static void spawnRiftPillar(double x, double y, double z,
                                       float baseRadius, float topRadius, float height,
                                       int baseColor, int tipColor,
                                       float alpha, int durationTicks) {
        addWorldVfx(WorldVfx.pillar(x, y, z, baseRadius, topRadius, height,
                baseColor, tipColor, alpha, durationTicks));
    }

    public static void spawnGlowHalo(double x, double y, double z,
                                     float startSize, float endSize,
                                     int coreColor, int edgeColor,
                                     float alpha, int durationTicks) {
        addWorldVfx(WorldVfx.halo(x, y, z, startSize, endSize,
                coreColor, edgeColor, alpha, durationTicks));
    }

    /** Pressure Geyser: cyan/teal dual shockwave ring plus a rising hydro-rift plume. */
    public static void spawnPressureGeyserFx(double x, double y, double z, float radius, int durationTicks) {
        float size = Math.max(1.0F, radius);
        int duration = Math.max(6, durationTicks);
        // Primary expanding ring with a delayed second pulse
        spawnShockwaveRing(x, y + 0.05, z, size * 0.12F, size * 1.45F, size * 0.26F,
                VOID_CYAN, ABYSS_TEAL, 0.95F, duration, true);
        // Tight inner pressure ring
        spawnShockwaveRing(x, y + 0.10, z, size * 0.06F, size * 0.9F, size * 0.16F,
                CORE_FLASH, VOID_CYAN, 0.78F, Math.max(6, (int) (duration * 0.8F)), false);
        // Vertical hydro-rift plume
        spawnRiftPillar(x, y, z, size * 0.22F, size * 0.52F, size * 2.8F,
                ABYSS_TEAL, VOID_CYAN, 0.9F, duration);
        // Core flash halo
        spawnGlowHalo(x, y + 0.3F, z, size * 0.35F, size * 1.35F,
                CORE_FLASH, ABYSS_TEAL, 0.85F, Math.max(4, (int) (duration * 0.62F)));
    }

    /** Tidal Surge: wide layered surge rings along yaw, a hydro crest, and a bright flash halo. */
    public static void spawnTidalSurgeFx(double x, double y, double z, float yaw,
                                         float radius, int durationTicks) {
        float size = Math.max(1.5F, radius);
        int duration = Math.max(8, durationTicks);
        double heading = Math.toRadians(yaw);
        double fx = -Math.sin(heading);
        double fz = Math.cos(heading);
        // Layered rings marching ahead to read as a wide crescent-like surge
        spawnShockwaveRing(x, y + 0.05, z, size * 0.18F, size * 1.65F, size * 0.30F,
                VOID_CYAN, ABYSS_TEAL, 0.9F, duration, true);
        spawnShockwaveRing(x + fx * 0.45, y + 0.12, z + fz * 0.45, size * 0.12F, size * 1.3F, size * 0.24F,
                CORE_FLASH, VOID_CYAN, 0.72F, Math.max(6, (int) (duration * 0.82F)), false);
        spawnShockwaveRing(x + fx * 0.9, y + 0.2, z + fz * 0.9, size * 0.08F, size * 0.95F, size * 0.18F,
                VOID_CYAN, ABYSS_TEAL, 0.55F, Math.max(6, (int) (duration * 0.68F)), false);
        // Vertical hydro crest
        spawnRiftPillar(x + fx * 0.3, y, z + fz * 0.3, size * 0.3F, size * 0.68F, size * 2.3F,
                ABYSS_TEAL, VOID_CYAN, 0.85F, duration);
        // Flash halo at the surge crest
        spawnGlowHalo(x + fx * 0.45, y + 0.55, z + fz * 0.45, size * 0.45F, size * 1.75F,
                CORE_FLASH, VOID_CYAN, 0.9F, Math.max(4, (int) (duration * 0.58F)));
    }

    private static void addWorldVfx(WorldVfx vfx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != lastLevel) {
            clearWorldEffects();
            lastLevel = mc.level;
        }
        while (WORLD_VFX.size() >= MAX_WORLD_VFX) {
            WORLD_VFX.remove(0);
        }
        WORLD_VFX.add(vfx);
    }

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
        if (payload.fxType() == FX_PRESSURE_GEYSER) {
            spawnPressureGeyserFx(payload.x(), payload.y(), payload.z(), payload.scale(), payload.durationTicks());
            return;
        }
        if (payload.fxType() == FX_TIDAL_SURGE) {
            spawnTidalSurgeFx(payload.x(), payload.y(), payload.z(), payload.yaw(),
                    payload.scale(), payload.durationTicks());
            return;
        }
        while (EFFECTS.size() >= MAX_EFFECTS) {
            EFFECTS.remove(0);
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

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clearWorldEffects();
        }
    }

    /** Types 3 and up age in game ticks, so their timing does not depend on the frame rate. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clearWorldEffects();
            return;
        }
        if (mc.level != lastLevel) {
            clearWorldEffects();
            lastLevel = mc.level;
        }
        if (mc.isPaused()) return;
        if (thrustTicks > 0) thrustTicks--;
        if (castTicks > 0) castTicks--;
        if (meterWindow > 0) meterWindow--;
        EFFECTS.removeIf(fx -> fx.fxType >= 3 && ++fx.age > fx.duration);
        WORLD_VFX.removeIf(vfx -> ++vfx.age > vfx.duration);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (mc.level != lastLevel) {
            clearWorldEffects();
            lastLevel = mc.level;
            return;
        }
        tick++;

        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();

        if (!EFFECTS.isEmpty()) {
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
        }

        if (!WORLD_VFX.isEmpty()) {
            renderWorldVfxBatch(mc, event.getCamera().rotation(), mat, partial);
        }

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

    // ---- Shared Additive World VFX (RenderType-backed) ----

    private static void renderWorldVfxBatch(Minecraft mc, Quaternionf camRot, Matrix4f mat, float partial) {
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(FxRenderTypes.ADDITIVE_COLOR);
        Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);

        for (WorldVfx vfx : WORLD_VFX) {
            float t = Mth.clamp((vfx.age + partial) / vfx.duration, 0.0F, 1.0F);
            switch (vfx.kind) {
                case SHOCKWAVE -> renderWorldShockwave(vc, mat, vfx, t);
                case PILLAR -> renderWorldPillar(vc, mat, vfx, t);
                case HALO -> renderWorldHalo(vc, mat, vfx, t, right, up);
            }
        }
        bufferSource.endBatch(FxRenderTypes.ADDITIVE_COLOR);
    }

    private static void renderWorldShockwave(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t) {
        float inv = 1.0F - t;
        float eased = 1.0F - inv * inv * inv;
        float env = t < 0.14F ? (t / 0.14F) : (1.0F - (t - 0.14F) / 0.86F);
        float alpha = vfx.alpha * env * env;
        if (alpha <= 0.004F) return;

        float radius = Mth.lerp(eased, vfx.sizeA, vfx.sizeB);
        float width = vfx.sizeC * (1.0F - 0.35F * t);
        float innerR = Math.max(0.02F, radius - width);

        // Primary expanding ring: soft trailing inner wash + bright outer leading crest
        drawHorizontalShockRing(vc, mat, vfx.x, vfx.y, vfx.z, innerR, radius,
                vfx.colorB, vfx.colorA, alpha * 0.25F, alpha, 28);
        drawHorizontalShockRing(vc, mat, vfx.x, vfx.y, vfx.z, radius, radius + width * 0.26F,
                vfx.colorA, CORE_FLASH, alpha * 0.95F, 0.0F, 28);
        // Subtle vertical skirt so shockwaves remain striking at shallow eye-level angles
        drawVerticalTaperedPillar(vc, mat, vfx.x, vfx.y, vfx.z,
                radius, radius + width * 0.15F, 0.42F + 0.35F * inv,
                vfx.colorA, vfx.colorB, alpha * 0.48F, 0.0F, 24);

        if (vfx.dualPulse && t > 0.10F) {
            float t2 = Mth.clamp((t - 0.10F) / 0.90F, 0.0F, 1.0F);
            float inv2 = 1.0F - t2;
            float eased2 = 1.0F - inv2 * inv2 * inv2;
            float env2 = t2 < 0.16F ? (t2 / 0.16F) : (1.0F - (t2 - 0.16F) / 0.84F);
            float alpha2 = vfx.alpha * 0.72F * env2 * env2;
            if (alpha2 > 0.004F) {
                float r2 = Mth.lerp(eased2, vfx.sizeA * 0.82F, vfx.sizeB * 0.86F);
                float w2 = vfx.sizeC * 0.78F * (1.0F - 0.3F * t2);
                drawHorizontalShockRing(vc, mat, vfx.x, vfx.y + 0.09, vfx.z,
                        Math.max(0.02F, r2 - w2), r2,
                        vfx.colorA, vfx.colorB, 0.0F, alpha2, 24);
                drawHorizontalShockRing(vc, mat, vfx.x, vfx.y + 0.09, vfx.z,
                        r2, r2 + w2 * 0.22F,
                        vfx.colorB, vfx.colorA, alpha2 * 0.85F, 0.0F, 24);
            }
        }
    }

    private static void renderWorldPillar(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t) {
        float env = t < 0.12F ? (t / 0.12F) : (1.0F - (t - 0.12F) / 0.88F);
        float alpha = vfx.alpha * env;
        if (alpha <= 0.004F) return;

        float rise = 1.0F - (1.0F - Math.min(1.0F, t * 2.2F)) * (1.0F - Math.min(1.0F, t * 2.2F));
        float shrink = 1.0F - 0.55F * t * t;
        float baseR = vfx.sizeA * shrink;
        float topR = vfx.sizeB * (0.75F + 0.35F * t);
        float height = vfx.sizeC * (0.35F + 0.65F * rise);

        // Outer translucent void sheath
        drawVerticalTaperedPillar(vc, mat, vfx.x, vfx.y, vfx.z,
                baseR, topR * 1.45F, height,
                vfx.colorA, vfx.colorB, alpha * 0.52F, 0.0F, 12);
        // Tight high-energy core beam
        drawVerticalTaperedPillar(vc, mat, vfx.x, vfx.y, vfx.z,
                baseR * 0.48F, topR * 0.52F, height * 0.92F,
                CORE_FLASH, vfx.colorA, alpha * 0.88F, 0.0F, 8);

        // Four slowly twisting vertical energy vane ribbons
        float spin = t * 1.45F;
        for (int i = 0; i < 4; i++) {
            float ang = spin + i * (float) (Math.PI * 0.5);
            float dx = Mth.cos(ang);
            float dz = Mth.sin(ang);
            float x0 = (float) vfx.x;
            float z0 = (float) vfx.z;
            float y0 = (float) vfx.y;
            float y1 = (float) (vfx.y + height * 0.95F);
            float wBase = baseR * 1.25F;
            float wTop = topR * 0.60F;

            addColoredQuad(vc, mat,
                    x0, y0, z0,
                    x0 + dx * wBase, y0, z0 + dz * wBase,
                    x0 + dx * wTop, y1, z0 + dz * wTop,
                    x0, y1, z0,
                    CORE_FLASH, alpha * 0.55F, vfx.colorA, alpha * 0.16F,
                    vfx.colorB, 0.0F, vfx.colorA, 0.0F);
        }
    }

    private static void renderWorldHalo(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t,
                                        Vector3f right, Vector3f up) {
        float inv = 1.0F - t;
        float eased = 1.0F - inv * inv;
        float env = t < 0.18F ? (t / 0.18F) : inv;
        float alpha = vfx.alpha * env * env;
        if (alpha <= 0.004F) return;

        float size = Mth.lerp(eased, vfx.sizeA, vfx.sizeB);
        drawBillboardGlow(vc, mat, (float) vfx.x, (float) vfx.y, (float) vfx.z,
                right, up, size, vfx.colorA, vfx.colorB, alpha, 18);
        // Inner hot core flash
        drawBillboardGlow(vc, mat, (float) vfx.x, (float) vfx.y, (float) vfx.z,
                right, up, size * 0.42F, CORE_FLASH, vfx.colorA, Math.min(1.0F, alpha * 1.2F), 14);
    }

    /** Horizontal additive/gradient ring on the XZ plane centered at (cx, cy, cz). */
    public static void drawHorizontalShockRing(VertexConsumer vc, Matrix4f mat,
                                               double cx, double cy, double cz,
                                               float innerR, float outerR,
                                               int innerColor, int outerColor,
                                               float innerAlpha, float outerAlpha,
                                               int segments) {
        if (outerR <= innerR || (innerAlpha <= 0.001F && outerAlpha <= 0.001F)) return;
        float y = (float) cy;
        float fx = (float) cx;
        float fz = (float) cz;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0) * i / segments;
            float a1 = (float) (Math.PI * 2.0) * (i + 1) / segments;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            addColoredQuad(vc, mat,
                    fx + c0 * innerR, y, fz + s0 * innerR,
                    fx + c0 * outerR, y, fz + s0 * outerR,
                    fx + c1 * outerR, y, fz + s1 * outerR,
                    fx + c1 * innerR, y, fz + s1 * innerR,
                    innerColor, innerAlpha, outerColor, outerAlpha,
                    outerColor, outerAlpha, innerColor, innerAlpha);
        }
    }

    /** Vertical tapered translucent/additive cylinder sheath rising from (cx, cy, cz). */
    public static void drawVerticalTaperedPillar(VertexConsumer vc, Matrix4f mat,
                                                 double cx, double cy, double cz,
                                                 float baseRadius, float topRadius, float height,
                                                 int baseColor, int topColor,
                                                 float baseAlpha, float topAlpha,
                                                 int segments) {
        if (height <= 0.01F || (baseAlpha <= 0.001F && topAlpha <= 0.001F)) return;
        float fx = (float) cx;
        float y0 = (float) cy;
        float y1 = (float) (cy + height);
        float fz = (float) cz;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0) * i / segments;
            float a1 = (float) (Math.PI * 2.0) * (i + 1) / segments;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            addColoredQuad(vc, mat,
                    fx + c0 * baseRadius, y0, fz + s0 * baseRadius,
                    fx + c1 * baseRadius, y0, fz + s1 * baseRadius,
                    fx + c1 * topRadius, y1, fz + s1 * topRadius,
                    fx + c0 * topRadius, y1, fz + s0 * topRadius,
                    baseColor, baseAlpha, baseColor, baseAlpha,
                    topColor, topAlpha, topColor, topAlpha);
        }
    }

    /** Camera-aligned glow disc in a pose stack already rotated with cameraOrientation(). */
    public static void drawBillboardGlow(VertexConsumer vc, Matrix4f mat,
                                         float cx, float cy, float cz,
                                         float radius, int coreColor, int edgeColor,
                                         float alpha, int segments) {
        if (radius <= 0.005F || alpha <= 0.001F) return;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0) * i / segments;
            float a1 = (float) (Math.PI * 2.0) * (i + 1) / segments;
            float x0 = cx + Mth.cos(a0) * radius;
            float y0 = cy + Mth.sin(a0) * radius;
            float x1 = cx + Mth.cos(a1) * radius;
            float y1 = cy + Mth.sin(a1) * radius;
            addColoredQuad(vc, mat,
                    cx, cy, cz,
                    x0, y0, cz,
                    x1, y1, cz,
                    cx, cy, cz,
                    coreColor, alpha, edgeColor, 0.0F,
                    edgeColor, 0.0F, coreColor, alpha);
        }
    }

    /** World-space camera-facing glow disc aligned using explicit camera right/up basis vectors. */
    public static void drawBillboardGlow(VertexConsumer vc, Matrix4f mat,
                                         float cx, float cy, float cz,
                                         Vector3f right, Vector3f up,
                                         float radius, int coreColor, int edgeColor,
                                         float alpha, int segments) {
        if (radius <= 0.005F || alpha <= 0.001F) return;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0) * i / segments;
            float a1 = (float) (Math.PI * 2.0) * (i + 1) / segments;
            float c0 = Mth.cos(a0) * radius, s0 = Mth.sin(a0) * radius;
            float c1 = Mth.cos(a1) * radius, s1 = Mth.sin(a1) * radius;
            float x0 = cx + right.x * c0 + up.x * s0;
            float y0 = cy + right.y * c0 + up.y * s0;
            float z0 = cz + right.z * c0 + up.z * s0;
            float x1 = cx + right.x * c1 + up.x * s1;
            float y1 = cy + right.y * c1 + up.y * s1;
            float z1 = cz + right.z * c1 + up.z * s1;
            addColoredQuad(vc, mat,
                    cx, cy, cz,
                    x0, y0, z0,
                    x1, y1, z1,
                    cx, cy, cz,
                    coreColor, alpha, edgeColor, 0.0F,
                    edgeColor, 0.0F, coreColor, alpha);
        }
    }

    private static void addColoredQuad(VertexConsumer vc, Matrix4f mat,
                                       float x0, float y0, float z0,
                                       float x1, float y1, float z1,
                                       float x2, float y2, float z2,
                                       float x3, float y3, float z3,
                                       int c0, float a0, int c1, float a1,
                                       int c2, float a2, int c3, float a3) {
        putColorVertex(vc, mat, x0, y0, z0, c0, a0);
        putColorVertex(vc, mat, x1, y1, z1, c1, a1);
        putColorVertex(vc, mat, x2, y2, z2, c2, a2);
        putColorVertex(vc, mat, x3, y3, z3, c3, a3);
    }

    private static void putColorVertex(VertexConsumer vc, Matrix4f mat,
                                       float x, float y, float z, int color, float alpha) {
        vc.addVertex(mat, x, y, z).setColor(
                ((color >> 16) & 255) / 255.0F,
                ((color >> 8) & 255) / 255.0F,
                (color & 255) / 255.0F,
                Mth.clamp(alpha, 0.0F, 1.0F));
    }

    private enum WorldVfxKind {
        SHOCKWAVE,
        PILLAR,
        HALO
    }

    private static final class WorldVfx {
        final WorldVfxKind kind;
        final double x, y, z;
        final float sizeA, sizeB, sizeC;
        final int colorA, colorB;
        final float alpha;
        final int duration;
        final boolean dualPulse;
        int age;

        private WorldVfx(WorldVfxKind kind, double x, double y, double z,
                         float sizeA, float sizeB, float sizeC,
                         int colorA, int colorB, float alpha, int duration, boolean dualPulse) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.sizeA = sizeA;
            this.sizeB = sizeB;
            this.sizeC = sizeC;
            this.colorA = colorA;
            this.colorB = colorB;
            this.alpha = Mth.clamp(alpha, 0.0F, 1.0F);
            this.duration = Math.max(1, duration);
            this.dualPulse = dualPulse;
            this.age = 0;
        }

        static WorldVfx shockwave(double x, double y, double z,
                                  float startRadius, float endRadius, float width,
                                  int outerColor, int innerColor,
                                  float alpha, int duration, boolean dualPulse) {
            return new WorldVfx(WorldVfxKind.SHOCKWAVE, x, y, z,
                    startRadius, endRadius, width, outerColor, innerColor, alpha, duration, dualPulse);
        }

        static WorldVfx pillar(double x, double y, double z,
                               float baseRadius, float topRadius, float height,
                               int baseColor, int tipColor, float alpha, int duration) {
            return new WorldVfx(WorldVfxKind.PILLAR, x, y, z,
                    baseRadius, topRadius, height, baseColor, tipColor, alpha, duration, false);
        }

        static WorldVfx halo(double x, double y, double z,
                             float startSize, float endSize,
                             int coreColor, int edgeColor, float alpha, int duration) {
            return new WorldVfx(WorldVfxKind.HALO, x, y, z,
                    startSize, endSize, 0.0F, coreColor, edgeColor, alpha, duration, false);
        }
    }

    private static final class FxRenderTypes extends RenderType {
        private static final TransparencyStateShard ADDITIVE_ALPHA_TRANSPARENCY =
                new TransparencyStateShard("qitb_additive_alpha", () -> {
                    RenderSystem.enableBlend();
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                }, () -> {
                    RenderSystem.disableBlend();
                    RenderSystem.defaultBlendFunc();
                });

        private static final RenderType ADDITIVE_COLOR = create(
                "qitb_additive_color",
                DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                false,
                CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER)
                        .setTransparencyState(ADDITIVE_ALPHA_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setTextureState(NO_TEXTURE)
                        .createCompositeState(false)
        );

        private static final Map<ResourceLocation, RenderType> ADDITIVE_ENTITY_CACHE = new HashMap<>();

        static RenderType additiveEntity(ResourceLocation texture) {
            return ADDITIVE_ENTITY_CACHE.computeIfAbsent(texture, tex -> create(
                    "qitb_additive_entity",
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    1536,
                    false,
                    false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new TextureStateShard(tex, false, false))
                            .setTransparencyState(ADDITIVE_ALPHA_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setOverlayState(OVERLAY)
                            .createCompositeState(false)
            ));
        }

        private FxRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                              boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
        }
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
