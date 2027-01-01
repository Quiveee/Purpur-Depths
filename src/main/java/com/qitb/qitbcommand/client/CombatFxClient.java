package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.SabreCombat;
import com.qitb.qitbcommand.SlasherCombat;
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
    private static final int DEEP_OCEAN = 0x063E55;
    private static final int OCEAN_BLUE = 0x0B6E94;
    private static final int SEAFOAM_CYAN = 0x9AF7E8;
    private static final int INDIGO_DEEP = 0x171A5E;
    private static final int ELECTRIC_CYAN = 0x18C8F4;
    private static final int FOAM_WHITE = 0xE6FFFF;

    private static final int MAX_EFFECTS = 160;
    private static final int MAX_WORLD_VFX = 96;
    private static final int FX_PRESSURE_GEYSER = 12; // keep in step with TidebreakerCombat
    private static final int FX_TIDAL_SURGE = 13;     // keep in step with TidebreakerCombat
    private static final int FX_RIFT_BURST = 14;      // Rift Shark maelstrom / fissure burst
    private static final int FX_TERRAIN_BOLT = 16;    // Desolate Rifts sky-to-terrain bolt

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

    // Abyssal Slasher: ticks left on each cooldown, plus the finisher's first-person pose
    private static final float SOFT_ALPHA = 0.58F; // ceiling for every Slasher vertex, so nothing blows out
    private static int slasherCleaveLeft;
    private static int slasherSurgeLeft;
    private static int slasherSeverLeft;
    private static int severPoseTicks;
    private static int severPoseLength = 1;

    // Ground-slam / plunge first-person pose for Trench Surge, Pressure Geyser and the Sabre finisher.
    // 16 ticks = 0.8s: raise/vertical tip, deep slam, planted hold through the burst, then heavy pull-out.
    private static final int PLUNGE_POSE_TICKS = 16;
    private static int plungePoseTicks;
    private static int plungePoseLength = PLUNGE_POSE_TICKS;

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
        slasherCleaveLeft = slasherSurgeLeft = slasherSeverLeft = 0;
        severPoseTicks = 0;
        plungePoseTicks = 0;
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
                CORE_FLASH, ABYSS_TEAL, 0.62F, Math.max(4, (int) (duration * 0.62F)));
    }

    /** Tidal Surge: a wide breaking wave wall with layered foam crest and trailing wake. */
    public static void spawnTidalSurgeFx(double x, double y, double z, float yaw,
                                         float radius, int durationTicks) {
        spawnTidalSurgeFx(x, y, z, yaw, radius, durationTicks, 0.0F);
    }

    /**
     * Overload used when the server supplies travel speed (blocks/tick) so the visual wave
     * advances in lockstep with the server-side Wave hitbox. A speed <= 0 keeps legacy motion.
     */
    public static void spawnTidalSurgeFx(double x, double y, double z, float yaw,
                                         float radius, int durationTicks, float travelSpeed) {
        float size = Math.max(2.0F, radius);
        int duration = Math.max(8, durationTicks);
        double startX = x;
        double startZ = z;
        float speed = Math.max(0.0F, travelSpeed);
        if (speed <= 0.0F) {
            double heading = Math.toRadians(yaw);
            startX = x - Math.sin(heading) * 1.5;
            startZ = z + Math.cos(heading) * 1.5;
        }
        addWorldVfx(WorldVfx.tidalSurge(startX, y, startZ, yaw, size, duration, speed));
    }

    /** Rift Shark maelstrom / fissure: deep-purple + void-cyan shockwave rings with short vertical rifts. */
    public static void spawnRiftBurstFx(double x, double y, double z, float radius, int durationTicks) {
        float size = Math.max(2.0F, radius);
        int duration = Math.max(8, durationTicks);
        spawnShockwaveRing(x, y + 0.05, z, size * 0.14F, size * 1.38F, size * 0.24F,
                DEEP_PURPLE, VOID_CYAN, 0.88F, duration, true);
        spawnShockwaveRing(x, y + 0.10, z, size * 0.06F, size * 0.92F, size * 0.15F,
                VOID_CYAN, CORE_FLASH, 0.72F, Math.max(6, (int) (duration * 0.78F)), false);
        float height = Math.max(3.0F, size * 1.25F);
        spawnRiftPillar(x, y, z, size * 0.18F, size * 0.34F, height,
                DEEP_PURPLE, VOID_CYAN, 0.80F, Math.max(6, (int) (duration * 0.72F)));
        spawnRiftPillar(x + 0.45F, y, z - 0.35F, size * 0.09F, size * 0.16F, height * 0.72F,
                RIFT_MAGENTA, VOID_CYAN, 0.62F, Math.max(5, (int) (duration * 0.58F)));
        spawnGlowHalo(x, y + 0.25F, z, size * 0.26F, size * 1.02F,
                CORE_FLASH, DEEP_PURPLE, 0.54F, Math.max(4, (int) (duration * 0.50F)));
    }

    /** Terrain bolt: a descending rift column that strikes from the sky all the way down to its ground anchor. */
    public static void spawnTerrainBoltFx(double x, double y, double z, float thickness, float height,
                                          int durationTicks, int color) {
        float width = Math.max(0.35F, thickness);
        float columnHeight = Math.max(8.0F, height);
        addWorldVfx(WorldVfx.bolt(x, y, z, width, columnHeight, color,
                Math.max(8, durationTicks)));
    }

    private static void addWorldVfx(WorldVfx vfx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != lastLevel) {
            clearWorldEffects();
            lastLevel = mc.level;
        }
        while (WORLD_VFX.size() >= MAX_WORLD_VFX) {
            WORLD_VFX.removeFirst();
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
            if (castStep == 2) { // Sabre finisher collapse drives the shared ground-plunge
                triggerPlungePose();
            }
            return;
        }
        if (payload.fxType() == 6) { // first-person thrust pose for the local player
            thrustLength = Math.max(1, payload.durationTicks());
            thrustTicks = thrustLength;
            return;
        }
        if (payload.fxType() == FX_PRESSURE_GEYSER) {
            triggerPlungePose(payload.x(), payload.y(), payload.z());
            spawnPressureGeyserFx(payload.x(), payload.y(), payload.z(), payload.scale(), payload.durationTicks());
            return;
        }
        if (payload.fxType() == FX_TIDAL_SURGE) {
            spawnTidalSurgeFx(payload.x(), payload.y(), payload.z(), payload.yaw(),
                    payload.scale(), payload.durationTicks(), payload.intensity());
            return;
        }
        if (payload.fxType() == FX_RIFT_BURST) {
            spawnRiftBurstFx(payload.x(), payload.y(), payload.z(),
                    payload.scale(), payload.durationTicks());
            return;
        }
        if (payload.fxType() == FX_TERRAIN_BOLT) {
            spawnTerrainBoltFx(payload.x(), payload.y(), payload.z(),
                    payload.scale(), payload.intensity(), payload.durationTicks(), payload.color());
            return;
        }
        if (payload.fxType() >= SlasherCombat.FX_STATUS && payload.fxType() <= SlasherCombat.FX_BLINK) {
            handleSlasher(payload);
            return;
        }
        addEffect(payload);
    }

    private static void addEffect(CombatFxPayload payload) {
        while (EFFECTS.size() >= MAX_EFFECTS) {
            EFFECTS.removeFirst();
        }
        EFFECTS.add(new Fx(payload));
    }

    // ---- Abyssal Slasher ----

    private static void handleSlasher(CombatFxPayload p) {
        double x = p.x(), y = p.y(), z = p.z();
        float size = p.scale();
        int duration = Math.max(1, p.durationTicks());
        switch (p.fxType()) {
            case SlasherCombat.FX_STATUS -> {
                slasherCleaveLeft = (int) p.scale();
                slasherSurgeLeft = (int) p.intensity();
                slasherSeverLeft = p.durationTicks();
            }
            case SlasherCombat.FX_SEVER_POSE -> {
                severPoseLength = duration;
                severPoseTicks = duration;
            }
            case SlasherCombat.FX_CRESCENT -> {
                addEffect(p); // dark wake, drawn with normal blending under the glow
                addWorldVfx(WorldVfx.slash(WorldVfxKind.CRESCENT, x, y, z, p.yaw(), size, p.intensity(),
                        p.color(), duration));
                spawnGlowHalo(x, y, z, 0.3F, 1.4F, p.color(), DEEP_PURPLE, 0.34F, 8);
            }
            case SlasherCombat.FX_CROSS -> {
                addWorldVfx(WorldVfx.slash(WorldVfxKind.CROSS, x, y, z, p.yaw(), size, p.intensity(),
                        p.color(), duration));
                if (p.intensity() < 0.5F) { // the execution cross, not a plain hit
                    spawnGlowHalo(x, y, z, size * 0.2F, size * 0.9F, p.color(), DEEP_PURPLE, 0.40F, duration);
                }
            }
            case SlasherCombat.FX_BLINK -> {
                addWorldVfx(WorldVfx.slash(WorldVfxKind.STREAK, x, y, z, p.yaw(), size, p.intensity(),
                        p.color(), duration));
                Vec3 end = new Vec3(x, y, z)
                        .add(Vec3.directionFromRotation(p.intensity(), p.yaw()).scale(size));
                spawnGlowHalo(x, y, z, 0.4F, 1.6F, p.color(), DEEP_PURPLE, 0.40F, 10);
                spawnGlowHalo(end.x, end.y, end.z, 0.5F, 2.0F, RIFT_MAGENTA, DEEP_PURPLE, 0.40F, 10);
            }
            case SlasherCombat.FX_RIFT_MARK -> {
                spawnShockwaveRing(x, y, z, size * 1.3F, size * 0.25F, 0.18F,
                        p.color(), DEEP_PURPLE, 0.50F, duration, false);
                spawnGlowHalo(x, y, z, size * 0.2F, size * 0.55F, p.color(), DEEP_PURPLE, 0.28F, duration);
            }
            case SlasherCombat.FX_SURGE -> {
                triggerPlungePose(x, y, z);
                spawnTrenchSurge(x, y, z, size, duration);
            }
            case SlasherCombat.FX_BURST -> spawnExecutionBurst(x, y, z, size, duration);
            default -> {
            }
        }
    }

    private static void spawnTrenchSurge(double x, double y, double z, float radius, int duration) {
        spawnShockwaveRing(x, y, z, 0.8F, radius, 1.4F, VOID_CYAN, DEEP_PURPLE, 0.50F, duration, true);
        spawnShockwaveRing(x, y + 0.08, z, 0.4F, radius * 0.7F, 0.9F, RIFT_MAGENTA, VOID_CYAN,
                0.34F, duration - 4, false);
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2.0 * i / 10.0;
            spawnRiftPillar(x + Math.cos(a) * radius * 0.75, y, z + Math.sin(a) * radius * 0.75,
                    0.28F, 0.5F, 2.8F, DEEP_PURPLE, VOID_CYAN, 0.42F, duration - 2);
        }
        spawnGlowHalo(x, y + 1.0, z, 0.8F, 3.2F, VOID_CYAN, DEEP_PURPLE, 0.34F, 12);
    }

    private static void spawnExecutionBurst(double x, double y, double z, float radius, int duration) {
        spawnShockwaveRing(x, y + 0.06, z, 0.6F, radius, 1.1F, RIFT_MAGENTA, VOID_CYAN, 0.48F, duration, true);
        spawnShockwaveRing(x, y + 0.14, z, 0.3F, radius * 0.65F, 0.7F, VOID_CYAN, RIFT_MAGENTA,
                0.34F, duration - 6, false);
        spawnRiftPillar(x, y, z, 0.7F, 1.4F, radius, DEEP_PURPLE, RIFT_MAGENTA, 0.45F, duration - 2);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2.0 * i / 6.0 + 0.4;
            spawnRiftPillar(x + Math.cos(a) * radius * 0.6, y, z + Math.sin(a) * radius * 0.6,
                    0.2F, 0.36F, 2.2F + (i % 2), DEEP_PURPLE, VOID_CYAN, 0.40F, duration - 6);
        }
        spawnGlowHalo(x, y + 1.1, z, 0.8F, radius * 0.6F, RIFT_MAGENTA, DEEP_PURPLE, 0.40F, 14);
    }

    public static int slasherCleaveLeft() {
        return slasherCleaveLeft;
    }

    public static int slasherSurgeLeft() {
        return slasherSurgeLeft;
    }

    public static int slasherSeverLeft() {
        return slasherSeverLeft;
    }

    /** 0..1 through the finisher's follow-through pose, or -1 when idle. */
    public static float severPoseProgress(float partialTick) {
        return severPoseTicks <= 0 ? -1.0F
                : Mth.clamp((severPoseLength - severPoseTicks + partialTick) / severPoseLength, 0.0F, 1.0F);
    }

    /** 0..1 through the ground-slam plunge pose, or -1 when idle. */
    public static float plungePoseProgress(float partialTick) {
        return plungePoseTicks <= 0 ? -1.0F
                : Mth.clamp((plungePoseLength - plungePoseTicks + partialTick) / plungePoseLength, 0.0F, 1.0F);
    }

    /** Starts the plunge on the caster's client only; nearby players still get the world VFX. */
    private static void triggerPlungePose(double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.position().distanceToSqr(x, y, z) > 4.0D) {
            return;
        }
        triggerPlungePose();
    }

    /** Direct trigger for payloads that are already owner-only. */
    private static void triggerPlungePose() {
        plungePoseLength = PLUNGE_POSE_TICKS;
        plungePoseTicks = plungePoseLength;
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
        if (slasherCleaveLeft > 0) slasherCleaveLeft--;
        if (slasherSurgeLeft > 0) slasherSurgeLeft--;
        if (slasherSeverLeft > 0) slasherSeverLeft--;
        if (severPoseTicks > 0) severPoseTicks--;
        if (plungePoseTicks > 0) plungePoseTicks--;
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
                    case 15 -> {
                        renderCrescentSlashRibbon(buf, mat, fx, partial);
                        drew = true;
                    }
                    case SlasherCombat.FX_CRESCENT -> {
                        renderCrescentWake(buf, mat, fx, partial);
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
    private static final int RIBBON_DEEP_PURPLE = 0x3A1466;
    private static final int RIBBON_VIOLET = 0x7C3AED;
    private static final int RIBBON_CYAN = 0x6EF5EB;
    private static final int RIBBON_WHITE_CYAN = 0xEAFFFF;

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

    /** Sweeping crescent ribbon: deep-purple outer rim, electric inner edge, white-cyan leading tip. */
    private static void renderCrescentSlashRibbon(BufferBuilder buf, Matrix4f mat, Fx fx, float partial) {
        float t = Mth.clamp((fx.age + partial) / fx.duration, 0.0f, 1.0f);
        float ease = 1.0f - (float) Math.pow(1.0f - t, 3.0f);
        float fade = t < 0.14f ? t / 0.14f
                : (float) Math.pow(1.0f - (t - 0.14f) / 0.86f, 1.65f);
        float alphaCap = 0.58f * fade;
        if (alphaCap <= 0.002f) {
            return;
        }
        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        Vec3 fwd = Vec3.directionFromRotation(0.0f, fx.yaw);
        if (fwd.lengthSqr() < 1.0E-4) {
            fwd = new Vec3(0.0, 0.0, 1.0);
        }
        fwd = fwd.normalize();
        Vec3 side = new Vec3(-fwd.z, 0.0, fwd.x);
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        float tilt = (float) Math.toRadians(Mth.clamp(fx.intensity, -55.0f, 55.0f));
        Vec3 tiltedSide = side.scale(Mth.cos(tilt)).add(up.scale(Mth.sin(tilt)));
        Vec3 center = origin.add(fwd.scale(fx.scale * 0.28 * ease)).add(up.scale(0.05));
        float reach = fx.scale * (0.82f + 0.18f * ease);
        float width = Math.max(0.32f, fx.scale * 0.23f);
        float span = (float) Math.toRadians(150.0);
        float head = 1.0f - (float) Math.pow(1.0f - Math.min(1.0f, t / 0.62f), 2.2f);
        float start = -span * 0.5f;
        float end = start + span * head;
        int accent = fx.color != 0 ? fx.color : RIBBON_CYAN;
        int segs = 22;
        for (int i = 0; i < segs; i++) {
            float a0 = start + span * i / segs;
            float a1 = start + span * (i + 1) / segs;
            if (a0 >= end) {
                break;
            }
            float a1c = Math.min(a1, end);
            float k0 = (float) i / segs;
            float k1 = (a1c - start) / span;
            float w0 = width * (float) Math.sin(Math.PI * Mth.clamp(k0, 0.0f, 1.0f));
            float w1 = width * (float) Math.sin(Math.PI * Mth.clamp(k1, 0.0f, 1.0f));
            Vec3 d0 = fwd.scale(Math.cos(a0)).add(tiltedSide.scale(Math.sin(a0)));
            Vec3 d1 = fwd.scale(Math.cos(a1c)).add(tiltedSide.scale(Math.sin(a1c)));
            Vec3 outer0 = center.add(d0.scale(reach));
            Vec3 outer1 = center.add(d1.scale(reach));
            Vec3 mid0 = center.add(d0.scale(reach - w0 * 0.55));
            Vec3 mid1 = center.add(d1.scale(reach - w1 * 0.55));
            Vec3 inner0 = center.add(d0.scale(reach - w0));
            Vec3 inner1 = center.add(d1.scale(reach - w1));
            band(buf, mat, outer0, outer1, mid0, mid1,
                    RIBBON_DEEP_PURPLE, alphaCap * 0.94f, RIBBON_VIOLET, alphaCap * 0.70f);
            band(buf, mat, mid0, mid1, inner0, inner1,
                    RIBBON_VIOLET, alphaCap * 0.72f, accent, alphaCap * 0.80f);
        }
        // Bright white-cyan leading tip at the forward edge of the sweep.
        if (head > 0.02f) {
            float tipStart = Math.max(start, end - span * 0.07f);
            float kt0 = (tipStart - start) / span;
            float kt1 = (end - start) / span;
            float w0 = width * (float) Math.sin(Math.PI * Mth.clamp(kt0, 0.0f, 1.0f));
            float w1 = width * (float) Math.sin(Math.PI * Mth.clamp(kt1, 0.0f, 1.0f));
            Vec3 d0 = fwd.scale(Math.cos(tipStart)).add(tiltedSide.scale(Math.sin(tipStart)));
            Vec3 d1 = fwd.scale(Math.cos(end)).add(tiltedSide.scale(Math.sin(end)));
            Vec3 outer0 = center.add(d0.scale(reach));
            Vec3 outer1 = center.add(d1.scale(reach));
            Vec3 inner0 = center.add(d0.scale(reach - w0));
            Vec3 inner1 = center.add(d1.scale(reach - w1));
            band(buf, mat, outer0, outer1, inner0, inner1,
                    RIBBON_WHITE_CYAN, alphaCap, RIBBON_CYAN, alphaCap * 0.52f);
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
    private static void band(VertexConsumer buf, Matrix4f mat, Vec3 a0, Vec3 a1, Vec3 b0, Vec3 b1,
                             int colorA, float alphaA, int colorB, float alphaB) {
        vertex(buf, mat, a0, colorA, alphaA);
        vertex(buf, mat, a1, colorA, alphaA);
        vertex(buf, mat, b1, colorB, alphaB);
        vertex(buf, mat, b0, colorB, alphaB);
    }

    private static void vertex(VertexConsumer buf, Matrix4f mat, Vec3 p, int color, float alpha) {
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
                case TIDAL_SURGE -> renderWorldTidalSurge(vc, mat, vfx, t);
                case BOLT -> renderWorldBolt(vc, mat, vfx, t, right, up);
                case CRESCENT -> renderCrescent(vc, mat, vfx, partial);
                case CROSS -> renderCross(vc, mat, vfx, t);
                case STREAK -> renderStreak(vc, mat, vfx, t);
            }
        }
        bufferSource.endBatch(FxRenderTypes.ADDITIVE_COLOR);
    }

    /** Point on a flying void crescent; s runs -1..1 across it and front is the distance travelled. */
    private static Vec3 crescentPoint(Vec3 origin, Vec3 forward, Vec3 across, double front, double half, double s) {
        return origin.add(forward.scale(front - s * s * 1.4)).add(across.scale(s * half));
    }

    /** Travel direction and the rolled sideways axis of a crescent. */
    private static Vec3[] crescentAxes(float pitch, float yaw) {
        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 side = forward.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 top = side.cross(forward).normalize();
        return new Vec3[] {forward, side.scale(Mth.cos(0.32F)).add(top.scale(Mth.sin(0.32F)))};
    }

    private static double crescentFront(double age, double reach) {
        return Math.min(reach, 1.5 + age * reach / 7.0);
    }

    private static float crescentFade(double age, int duration) {
        return age < 7 ? 1.0F : Math.max(0.0F, 1.0F - (float) ((age - 7) / Math.max(1, duration - 7)));
    }

    /** The black body of the cleave; normal blending, because additive light cannot darken. */
    private static void renderCrescentWake(BufferBuilder buf, Matrix4f mat, Fx fx, float partial) {
        double age = fx.age + partial;
        Vec3[] axes = crescentAxes(fx.intensity, fx.yaw);
        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        double front = crescentFront(age, fx.scale);
        double half = 1.2 + 1.4 * Math.min(1.0, front / 4.0);
        float a = 0.52F * crescentFade(age, fx.duration);
        for (int i = 0; i < 18; i++) {
            double s0 = -1.0 + 2.0 * i / 18.0;
            double s1 = -1.0 + 2.0 * (i + 1) / 18.0;
            Vec3 p0 = crescentPoint(origin, axes[0], axes[1], front, half, s0);
            Vec3 p1 = crescentPoint(origin, axes[0], axes[1], front, half, s1);
            band(buf, mat, p0, p1, p0.subtract(axes[0].scale(2.0 * (1.0 - s0 * s0))),
                    p1.subtract(axes[0].scale(2.0 * (1.0 - s1 * s1))), VOID_BLACK, a, VOID_BLACK, 0.0F);
        }
    }

    /** Glowing rim of the cleave, with two fading echoes behind it. */
    private static void renderCrescent(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float partial) {
        double age = vfx.age + partial;
        Vec3[] axes = crescentAxes(vfx.sizeB, vfx.yaw);
        Vec3 forward = axes[0];
        Vec3 origin = new Vec3(vfx.x, vfx.y, vfx.z);
        double front = crescentFront(age, vfx.sizeA);
        double half = 1.2 + 1.4 * Math.min(1.0, front / 4.0);
        float fade = crescentFade(age, vfx.duration);
        for (int echo = 2; echo >= 0; echo--) {
            double f = front - echo * 1.3;
            if (f < 0.8) continue;
            float a = SOFT_ALPHA * fade * (echo == 0 ? 1.0F : echo == 1 ? 0.42F : 0.2F);
            for (int i = 0; i < 20; i++) {
                double s0 = -1.0 + 2.0 * i / 20.0;
                double s1 = -1.0 + 2.0 * (i + 1) / 20.0;
                double t0 = 1.0 - s0 * s0;
                double t1 = 1.0 - s1 * s1;
                Vec3 p0 = crescentPoint(origin, forward, axes[1], f, half, s0);
                Vec3 p1 = crescentPoint(origin, forward, axes[1], f, half, s1);
                band(vc, mat, p0, p1, p0.subtract(forward.scale(1.1 * t0)), p1.subtract(forward.scale(1.1 * t1)),
                        vfx.colorA, a * 0.9F, DEEP_PURPLE, 0.0F);
                band(vc, mat, p0.add(forward.scale(0.14 * t0)), p1.add(forward.scale(0.14 * t1)), p0, p1,
                        CORE_FLASH, a * 0.7F, vfx.colorA, a);
                band(vc, mat, p0.subtract(forward.scale(0.45 * t0)), p1.subtract(forward.scale(0.45 * t1)),
                        p0.subtract(forward.scale(0.75 * t0)), p1.subtract(forward.scale(0.75 * t1)),
                        VOID_CYAN, a * 0.7F, VOID_CYAN, 0.0F);
            }
        }
    }

    /** The execution X, set just behind the victim. sizeB = 1 draws the single cut of an ordinary hit. */
    private static void renderCross(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t) {
        boolean single = vfx.sizeB > 0.5F;
        Vec3 right = Vec3.directionFromRotation(0.0F, vfx.yaw + 90.0F);
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 center = new Vec3(vfx.x, vfx.y, vfx.z);
        if (!single) {
            center = center.add(Vec3.directionFromRotation(0.0F, vfx.yaw).scale(0.5));
        }
        float a = SOFT_ALPHA * (t < 0.55F ? 1.0F : (1.0F - t) / 0.45F);
        Vec3 rising = right.add(up).normalize();
        Vec3 falling = right.scale(-1.0).add(up).normalize();
        cutStroke(vc, mat, center, rising, falling, vfx.sizeA, Mth.clamp(t / 0.25F, 0.0F, 1.0F), a, vfx.colorA);
        if (!single) {
            cutStroke(vc, mat, center, falling, rising, vfx.sizeA,
                    Mth.clamp((t - 0.14F) / 0.25F, 0.0F, 1.0F), a, vfx.colorA);
        }
    }

    private static void cutStroke(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 along, Vec3 bend,
                                  double size, double drawn, float a, int color) {
        int segs = 14;
        for (int i = 0; i < segs; i++) {
            double k0 = (double) i / segs;
            double k1 = (double) (i + 1) / segs;
            if (k0 >= drawn) break;
            double b0 = Math.sin(Math.PI * k0);
            double b1 = Math.sin(Math.PI * k1);
            Vec3 p0 = center.add(along.scale((2.0 * k0 - 1.0) * size)).add(bend.scale(b0 * size * 0.16));
            Vec3 p1 = center.add(along.scale((2.0 * k1 - 1.0) * size)).add(bend.scale(b1 * size * 0.16));
            Vec3 w0 = bend.scale(b0 * size * 0.17);
            Vec3 w1 = bend.scale(b1 * size * 0.17);
            band(vc, mat, p0, p1, p0.subtract(w0), p1.subtract(w1), color, a, DEEP_PURPLE, 0.0F);
            band(vc, mat, p0, p1, p0.add(w0.scale(0.35)), p1.add(w1.scale(0.35)), CORE_FLASH, a * 0.62F, color, 0.0F);
        }
    }

    /** Blink trail from the start point, cyan bleeding into magenta. */
    private static void renderStreak(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t) {
        Vec3 forward = Vec3.directionFromRotation(vfx.sizeB, vfx.yaw);
        Vec3 side = forward.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 top = side.cross(forward).normalize();
        Vec3 tail = new Vec3(vfx.x, vfx.y, vfx.z);
        Vec3 head = tail.add(forward.scale(vfx.sizeA));
        float a = 0.50F * (1.0F - t);
        for (Vec3 axis : new Vec3[] {side, top}) {
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 wide = axis.scale(sign * 0.7 * (1.0F - 0.6F * t));
                Vec3 edgeTail = tail.add(wide.scale(0.3));
                Vec3 edgeHead = head.add(wide);
                addColoredQuad(vc, mat,
                        (float) tail.x, (float) tail.y, (float) tail.z,
                        (float) head.x, (float) head.y, (float) head.z,
                        (float) edgeHead.x, (float) edgeHead.y, (float) edgeHead.z,
                        (float) edgeTail.x, (float) edgeTail.y, (float) edgeTail.z,
                        VOID_CYAN, a, RIFT_MAGENTA, a, RIFT_MAGENTA, 0.0F, VOID_CYAN, 0.0F);
            }
        }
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

    private static void renderWorldBolt(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t,
                                        Vector3f right, Vector3f up) {
        float strike = Mth.clamp(t / 0.16F, 0.0F, 1.0F);
        float fade = t < 0.08F ? t / 0.08F : 1.0F - (t - 0.08F) / 0.92F;
        float alpha = vfx.alpha * Mth.clamp(fade, 0.0F, 1.0F);
        if (alpha <= 0.004F) return;

        float topY = (float) vfx.y + vfx.sizeB;
        float bottomY = (float) vfx.y + vfx.sizeB * (1.0F - strike);
        float visibleHeight = topY - bottomY;
        if (visibleHeight > 0.05F) {
            drawVerticalTaperedPillar(vc, mat, vfx.x, bottomY, vfx.z,
                    vfx.sizeA, vfx.sizeA * 0.6F, visibleHeight,
                    vfx.colorA, vfx.colorB, alpha * 0.55F, 0.0F, 12);
            drawVerticalTaperedPillar(vc, mat, vfx.x, bottomY, vfx.z,
                    vfx.sizeA * 0.34F, vfx.sizeA * 0.22F, visibleHeight,
                    CORE_FLASH, vfx.colorA, alpha * 0.95F, 0.0F, 8);
        }

        if (strike >= 0.95F) {
            float impactT = Mth.clamp((t - 0.16F) / 0.84F, 0.0F, 1.0F);
            float radius = vfx.sizeA * (1.6F + impactT * 6.5F);
            float width = vfx.sizeA * 0.85F;
            drawHorizontalShockRing(vc, mat, vfx.x, vfx.y + 0.08D, vfx.z,
                    Math.max(0.05F, radius - width), radius,
                    vfx.colorB, vfx.colorA, alpha * 0.55F, 0.0F, 24);
            drawBillboardGlow(vc, mat, (float) vfx.x, (float) vfx.y + 0.6F, (float) vfx.z,
                    right, up, vfx.sizeA * 4.5F, CORE_FLASH, vfx.colorB, alpha * 0.62F, 14);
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

    private static void renderWorldTidalSurge(VertexConsumer vc, Matrix4f mat, WorldVfx vfx, float t) {
        float inv = 1.0F - t;
        float envelope = t < 0.10F ? t / 0.10F
                : t > 0.76F ? Mth.clamp((1.0F - t) / 0.24F, 0.0F, 1.0F)
                : 1.0F;
        float alpha = Math.min(0.56F, vfx.alpha) * envelope;
        if (alpha <= 0.004F) return;

        float radius = Math.max(2.0F, vfx.sizeA);
        double heading = Math.toRadians(vfx.yaw);
        Vec3 forward = new Vec3(-Math.sin(heading), 0.0D, Math.cos(heading));
        Vec3 side = new Vec3(Math.cos(heading), 0.0D, Math.sin(heading));
        Vec3 base = new Vec3(vfx.x, vfx.y, vfx.z);

        double travel = vfx.sizeB > 0.0F
                ? t * vfx.sizeB * vfx.duration
                : (1.0D - inv * inv) * Math.max(6.0D, radius * 2.6D);
        float halfWidth = Math.max(4.4F, radius * 1.72F);
        float wallHeight = Math.max(2.5F, radius * 0.70F);
        float curl = Math.max(1.0F, radius * 0.34F);
        int acrossSegments = 32;
        Vec3 waveCenter = base.add(forward.scale(travel));

        // Two lower trailing spray / wake ribbons behind the advancing wall.
        double wakeFront = Math.max(0.0D, travel - radius * 0.34D);
        if (wakeFront > 0.05D) {
            int wakeSteps = 7;
            for (int layer = 0; layer < 2; layer++) {
                float widthFactor = layer == 0 ? 0.90F : 0.48F;
                float wakeLift = layer == 0 ? 0.08F : 0.26F;
                float wakeAlpha = Math.min(0.42F, alpha * (layer == 0 ? 0.58F : 0.46F));
                int backColor = layer == 0 ? DEEP_OCEAN : INDIGO_DEEP;
                int frontColor = layer == 0 ? ABYSS_TEAL : SEAFOAM_CYAN;
                for (int step = 0; step < wakeSteps; step++) {
                    float k0 = (float) step / wakeSteps;
                    float k1 = (float) (step + 1) / wakeSteps;
                    double dist0 = wakeFront * k0;
                    double dist1 = wakeFront * k1;
                    for (int i = 0; i < acrossSegments; i++) {
                        float s0 = -1.0F + 2.0F * i / acrossSegments;
                        float s1 = -1.0F + 2.0F * (i + 1) / acrossSegments;
                        float p0 = Math.max(0.0F, 1.0F - s0 * s0);
                        float p1 = Math.max(0.0F, 1.0F - s1 * s1);
                        float edge0 = (float) Math.pow(p0, 1.5D);
                        float edge1 = (float) Math.pow(p1, 1.5D);
                        if (edge0 <= 0.001F && edge1 <= 0.001F) continue;
                        double curve0 = p0 * radius * 0.34D;
                        double curve1 = p1 * radius * 0.34D;
                        float und0 = 0.5F + 0.5F * Mth.sin(
                                s0 * 7.5F + t * 11.0F + layer * 1.7F + step * 0.35F);
                        float und1 = 0.5F + 0.5F * Mth.sin(
                                s1 * 7.5F + t * 11.0F + layer * 1.7F + step * 0.35F);
                        double lift0 = wakeLift * (0.35D + 0.65D * edge0) * (0.55D + 0.45D * und0);
                        double lift1 = wakeLift * (0.35D + 0.65D * edge1) * (0.55D + 0.45D * und1);
                        Vec3 a0 = base.add(side.scale(s0 * halfWidth * widthFactor))
                                .add(forward.scale(dist0 + curve0)).add(0.0D, 0.025D + lift0, 0.0D);
                        Vec3 a1 = base.add(side.scale(s1 * halfWidth * widthFactor))
                                .add(forward.scale(dist0 + curve1)).add(0.0D, 0.025D + lift1, 0.0D);
                        Vec3 b0 = base.add(side.scale(s0 * halfWidth * widthFactor))
                                .add(forward.scale(dist1 + curve0)).add(0.0D, 0.025D + lift0 * 0.7D, 0.0D);
                        Vec3 b1 = base.add(side.scale(s1 * halfWidth * widthFactor))
                                .add(forward.scale(dist1 + curve1)).add(0.0D, 0.025D + lift1 * 0.7D, 0.0D);
                        addColoredQuad(vc, mat,
                                (float) a0.x, (float) a0.y, (float) a0.z,
                                (float) b0.x, (float) b0.y, (float) b0.z,
                                (float) b1.x, (float) b1.y, (float) b1.z,
                                (float) a1.x, (float) a1.y, (float) a1.z,
                                backColor, wakeAlpha * edge0 * k0,
                                frontColor, wakeAlpha * edge0 * k1,
                                frontColor, wakeAlpha * edge1 * k1,
                                backColor, wakeAlpha * edge1 * k0);
                    }
                }
            }
        }

        // Back sheet gives the breaking wave real 3D thickness behind the bright face.
        drawTidalWallSheet(vc, mat, waveCenter, forward, side, halfWidth * 0.96F,
                wallHeight * 0.94F, curl * 0.82F, radius, t, alpha * 0.46F, true);
        // Front breaking face: deep indigo/ocean base, electric-cyan body, forward-curling crest.
        drawTidalWallSheet(vc, mat, waveCenter, forward, side, halfWidth,
                wallHeight, curl, radius, t, alpha, false);

        // Crisp white-cyan foam ribbons riding the breaking lip plus loose trailing spray.
        for (int i = 0; i < acrossSegments; i++) {
            float s0 = -1.0F + 2.0F * i / acrossSegments;
            float s1 = -1.0F + 2.0F * (i + 1) / acrossSegments;
            float p0 = Math.max(0.0F, 1.0F - s0 * s0);
            float p1 = Math.max(0.0F, 1.0F - s1 * s1);
            float edge0 = (float) Math.pow(p0, 1.2D);
            float edge1 = (float) Math.pow(p1, 1.2D);
            if (edge0 <= 0.001F && edge1 <= 0.001F) continue;
            float h0 = wallHeight * (0.24F + 0.76F * (float) Math.sqrt(p0)) * tidalCrestProfile(s0, t);
            float h1 = wallHeight * (0.24F + 0.76F * (float) Math.sqrt(p1)) * tidalCrestProfile(s1, t);
            double bulge0 = p0 * radius * 0.68D;
            double bulge1 = p1 * radius * 0.68D;
            double curl0 = p0 * curl;
            double curl1 = p1 * curl;

            Vec3 f0 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.955F, bulge0, curl0, 0.62F, 0.03F);
            Vec3 f1 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.955F, bulge1, curl1, 0.62F, 0.03F);
            Vec3 g0 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    1.00F, bulge0, curl0, 0.90F, 0.0F);
            Vec3 g1 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    1.00F, bulge1, curl1, 0.90F, 0.0F);
            Vec3 q0 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.93F, bulge0, curl0, 1.10F, -0.05F);
            Vec3 q1 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.93F, bulge1, curl1, 1.10F, -0.05F);
            float foamA0 = Math.min(0.58F, alpha * 1.02F * edge0);
            float foamA1 = Math.min(0.58F, alpha * 1.02F * edge1);
            tidalBand(vc, mat, f0, f1, g0, g1, SEAFOAM_CYAN, FOAM_WHITE,
                    foamA0 * 0.78F, foamA1 * 0.78F, foamA0, foamA1);
            tidalBand(vc, mat, g0, g1, q0, q1, FOAM_WHITE, SEAFOAM_CYAN,
                    foamA0, foamA1, foamA0 * 0.66F, foamA1 * 0.66F);

            Vec3 sA0 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.72F, bulge0, curl0, -0.08F, 0.0F);
            Vec3 sA1 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.72F, bulge1, curl1, -0.08F, 0.0F);
            Vec3 sB0 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.82F, bulge0, curl0, -0.24F, 0.0F);
            Vec3 sB1 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.82F, bulge1, curl1, -0.24F, 0.0F);
            float sprayA0 = Math.min(0.44F, alpha * 0.62F * edge0);
            float sprayA1 = Math.min(0.44F, alpha * 0.62F * edge1);
            tidalBand(vc, mat, sA0, sA1, sB0, sB1, SEAFOAM_CYAN, ELECTRIC_CYAN,
                    sprayA0, sprayA1, sprayA0 * 0.65F, sprayA1 * 0.65F);
        }
    }

    private static void drawTidalWallSheet(VertexConsumer vc, Matrix4f mat,
                                           Vec3 waveCenter, Vec3 forward, Vec3 side,
                                           float halfWidth, float wallHeight, float curl,
                                           float radius, float t, float alpha, boolean backSheet) {
        int acrossSegments = 32;
        Vec3 backShift = forward.scale(backSheet ? -radius * 0.14D : 0.0D);
        for (int i = 0; i < acrossSegments; i++) {
            float s0 = -1.0F + 2.0F * i / acrossSegments;
            float s1 = -1.0F + 2.0F * (i + 1) / acrossSegments;
            float p0 = Math.max(0.0F, 1.0F - s0 * s0);
            float p1 = Math.max(0.0F, 1.0F - s1 * s1);
            float edge0 = (float) Math.pow(p0, 1.2D);
            float edge1 = (float) Math.pow(p1, 1.2D);
            if (edge0 <= 0.001F && edge1 <= 0.001F) continue;
            float h0 = wallHeight * (0.24F + 0.76F * (float) Math.sqrt(p0)) * tidalCrestProfile(s0, t);
            float h1 = wallHeight * (0.24F + 0.76F * (float) Math.sqrt(p1)) * tidalCrestProfile(s1, t);
            double bulge0 = p0 * radius * 0.68D;
            double bulge1 = p1 * radius * 0.68D;
            double curl0 = p0 * curl;
            double curl1 = p1 * curl;

            Vec3 l0 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.00F, bulge0, curl0, 0.00F, 0.0F).add(backShift);
            Vec3 r0 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.00F, bulge1, curl1, 0.00F, 0.0F).add(backShift);
            Vec3 l1 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.20F, bulge0, curl0, 0.01F, 0.0F).add(backShift);
            Vec3 r1 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.20F, bulge1, curl1, 0.01F, 0.0F).add(backShift);
            Vec3 l2 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.44F, bulge0, curl0, 0.04F, 0.0F).add(backShift);
            Vec3 r2 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.44F, bulge1, curl1, 0.04F, 0.0F).add(backShift);
            Vec3 l3 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.68F, bulge0, curl0, 0.12F, 0.0F).add(backShift);
            Vec3 r3 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.68F, bulge1, curl1, 0.12F, 0.0F).add(backShift);
            Vec3 l4 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.86F, bulge0, curl0, 0.34F, 0.01F).add(backShift);
            Vec3 r4 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.86F, bulge1, curl1, 0.34F, 0.01F).add(backShift);
            Vec3 l5 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.96F, bulge0, curl0, 0.60F, 0.03F).add(backShift);
            Vec3 r5 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.96F, bulge1, curl1, 0.60F, 0.03F).add(backShift);
            Vec3 l6 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    1.00F, bulge0, curl0, 0.88F, 0.0F).add(backShift);
            Vec3 r6 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    1.00F, bulge1, curl1, 0.88F, 0.0F).add(backShift);
            Vec3 l7 = tidalWallPoint(waveCenter, forward, side, s0, halfWidth, h0,
                    0.93F, bulge0, curl0, 1.10F, -0.05F).add(backShift);
            Vec3 r7 = tidalWallPoint(waveCenter, forward, side, s1, halfWidth, h1,
                    0.93F, bulge1, curl1, 1.10F, -0.05F).add(backShift);

            float a0 = Math.min(0.44F, alpha * 0.72F * edge0);
            float a1 = Math.min(0.44F, alpha * 0.72F * edge1);
            float b0 = Math.min(0.46F, alpha * 0.80F * edge0);
            float b1 = Math.min(0.46F, alpha * 0.80F * edge1);
            float c0 = Math.min(0.48F, alpha * 0.86F * edge0);
            float c1 = Math.min(0.48F, alpha * 0.86F * edge1);
            float d0 = Math.min(0.50F, alpha * 0.92F * edge0);
            float d1 = Math.min(0.50F, alpha * 0.92F * edge1);
            float e0 = Math.min(0.52F, alpha * 0.98F * edge0);
            float e1 = Math.min(0.52F, alpha * 0.98F * edge1);
            float f0 = Math.min(0.54F, alpha * 1.02F * edge0);
            float f1 = Math.min(0.54F, alpha * 1.02F * edge1);

            tidalBand(vc, mat, l0, r0, l1, r1, DEEP_OCEAN, INDIGO_DEEP, a0, a1, b0, b1);
            tidalBand(vc, mat, l1, r1, l2, r2, INDIGO_DEEP, OCEAN_BLUE, b0, b1, c0, c1);
            tidalBand(vc, mat, l2, r2, l3, r3, OCEAN_BLUE, ABYSS_TEAL, c0, c1, d0, d1);
            tidalBand(vc, mat, l3, r3, l4, r4, ABYSS_TEAL, ELECTRIC_CYAN, d0, d1, e0, e1);
            tidalBand(vc, mat, l4, r4, l5, r5, ELECTRIC_CYAN, VOID_CYAN, e0, e1, f0, f1);
            tidalBand(vc, mat, l5, r5, l6, r6, VOID_CYAN, SEAFOAM_CYAN, f0, f1,
                    f0 * 0.94F, f1 * 0.94F);
            tidalBand(vc, mat, l6, r6, l7, r7, SEAFOAM_CYAN, FOAM_WHITE,
                    f0 * 0.94F, f1 * 0.94F, f0 * 0.72F, f1 * 0.72F);
        }
    }

    private static float tidalCrestProfile(float s, float t) {
        float waveA = 0.15F * Mth.sin(s * 5.6F + t * 6.8F);
        float waveB = 0.085F * Mth.sin(s * 11.7F - t * 9.5F + 1.3F);
        float waveC = 0.045F * Mth.sin(s * 19.0F + t * 13.0F + 0.4F);
        float jag = (float) Math.pow(Math.abs(Mth.sin(s * 14.5F + 0.7F + t * 2.5F)), 3.0D) * 0.075F;
        return Mth.clamp(1.0F + waveA + waveB + waveC + jag, 0.72F, 1.42F);
    }

    private static Vec3 tidalWallPoint(Vec3 origin, Vec3 forward, Vec3 side,
                                       double s, float halfWidth, float height,
                                       float heightFrac, double bulge, double curl,
                                       float curlFrac, float liftFrac) {
        double across = s * halfWidth;
        double depth = bulge + curl * curlFrac;
        return new Vec3(
                origin.x + side.x * across + forward.x * depth,
                origin.y + height * (heightFrac + liftFrac),
                origin.z + side.z * across + forward.z * depth);
    }

    private static void tidalBand(VertexConsumer vc, Matrix4f mat,
                                  Vec3 l0, Vec3 r0, Vec3 l1, Vec3 r1,
                                  int lowerColor, int upperColor,
                                  float lowerAlpha0, float lowerAlpha1,
                                  float upperAlpha0, float upperAlpha1) {
        addColoredQuad(vc, mat,
                (float) l0.x, (float) l0.y, (float) l0.z,
                (float) r0.x, (float) r0.y, (float) r0.z,
                (float) r1.x, (float) r1.y, (float) r1.z,
                (float) l1.x, (float) l1.y, (float) l1.z,
                lowerColor, lowerAlpha0,
                lowerColor, lowerAlpha1,
                upperColor, upperAlpha1,
                upperColor, upperAlpha0);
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
        HALO,
        TIDAL_SURGE,
        BOLT,
        CRESCENT,
        CROSS,
        STREAK
    }

    private static final class WorldVfx {
        final WorldVfxKind kind;
        final double x, y, z;
        final float yaw;
        final float sizeA, sizeB, sizeC;
        final int colorA, colorB;
        final float alpha;
        final int duration;
        final boolean dualPulse;
        int age;

        private WorldVfx(WorldVfxKind kind, double x, double y, double z, float yaw,
                         float sizeA, float sizeB, float sizeC,
                         int colorA, int colorB, float alpha, int duration, boolean dualPulse) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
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
            return new WorldVfx(WorldVfxKind.SHOCKWAVE, x, y, z, 0.0F,
                    startRadius, endRadius, width, outerColor, innerColor, alpha, duration, dualPulse);
        }

        static WorldVfx pillar(double x, double y, double z,
                               float baseRadius, float topRadius, float height,
                               int baseColor, int tipColor, float alpha, int duration) {
            return new WorldVfx(WorldVfxKind.PILLAR, x, y, z, 0.0F,
                    baseRadius, topRadius, height, baseColor, tipColor, alpha, duration, false);
        }

        static WorldVfx halo(double x, double y, double z,
                             float startSize, float endSize,
                             int coreColor, int edgeColor, float alpha, int duration) {
            return new WorldVfx(WorldVfxKind.HALO, x, y, z, 0.0F,
                    startSize, endSize, 0.0F, coreColor, edgeColor, alpha, duration, false);
        }

        static WorldVfx tidalSurge(double x, double y, double z, float yaw,
                                   float radius, int duration, float travelSpeed) {
            return new WorldVfx(WorldVfxKind.TIDAL_SURGE, x, y, z, yaw,
                    radius, travelSpeed, 0.0F, DEEP_OCEAN, SEAFOAM_CYAN, 0.56F, duration, false);
        }

        /** Slasher shapes: sizeA is reach, radius or length; sizeB is pitch or cut count. */
        static WorldVfx slash(WorldVfxKind kind, double x, double y, double z, float yaw,
                              float sizeA, float sizeB, int color, int duration) {
            return new WorldVfx(kind, x, y, z, yaw, sizeA, sizeB, 0.0F,
                    color, DEEP_PURPLE, SOFT_ALPHA, duration, false);
        }

        static WorldVfx bolt(double x, double y, double z, float thickness, float height,
                             int colorA, int duration) {
            return new WorldVfx(WorldVfxKind.BOLT, x, y, z, 0.0F,
                    thickness, height, 0.0F, colorA, VOID_CYAN, 0.95F, duration, false);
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
