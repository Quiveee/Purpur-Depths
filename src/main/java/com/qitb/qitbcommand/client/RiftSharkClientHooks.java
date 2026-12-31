package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.entity.RiftSharkEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Hides the old entity model; the server-driven BlockDisplay rig is the visible body. */
@EventBusSubscriber(modid = "qitbcommand", value = Dist.CLIENT)
public final class RiftSharkClientHooks {
    private static final int STATE_DASH = 1;
    private static final int STATE_LUNGE = 1 << 1;
    private static final int STATE_WAVE = 1 << 2;
    private static final int STATE_FRENZY = 1 << 3;
    private static final Map<Integer, Integer> LAST_STATE = new HashMap<>();
    private static final Map<Integer, Integer> LAST_WAVE_TICK = new HashMap<>();

    private RiftSharkClientHooks() {
    }

    @SubscribeEvent
    public static void hideVanillaModel(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof RiftSharkEntity shark) {
            updateSharkFx(shark);
            event.setCanceled(true);
        }
    }

    private static void updateSharkFx(RiftSharkEntity shark) {
        int entityId = shark.getId();
        int state = computeState(shark);
        Integer previousBoxed = LAST_STATE.put(entityId, state);
        if (previousBoxed == null) {
            return;
        }
        int previous = previousBoxed;
        double x = shark.getX();
        double y = shark.getY() + shark.getBbHeight() * 0.52;
        double z = shark.getZ();

        if (entered(state, previous, STATE_DASH)) {
            CombatFxClient.spawnShockwaveRing(x, y, z, 0.35f, 2.0f, 0.12f,
                    CombatFxClient.RIFT_MAGENTA, CombatFxClient.VOID_CYAN, 0.60f, 12, false);
        }
        if (entered(state, previous, STATE_LUNGE)) {
            CombatFxClient.spawnShockwaveRing(x, y, z, 0.45f, 2.65f, 0.16f,
                    CombatFxClient.RIFT_MAGENTA, CombatFxClient.CORE_FLASH, 0.78f, 16, true);
            spawnGlowBurst(x, y, z, 0.95f, CombatFxClient.CORE_FLASH, 10);
        }
        if (entered(state, previous, STATE_WAVE)) {
            CombatFxClient.spawnShockwaveRing(x, y, z, 0.40f, 1.80f, 0.10f,
                    CombatFxClient.ABYSS_TEAL, CombatFxClient.VOID_CYAN, 0.55f, 18, false);
        }
        if (entered(state, previous, STATE_FRENZY)) {
            CombatFxClient.spawnShockwaveRing(x, y, z, 0.60f, 3.25f, 0.20f,
                    CombatFxClient.RIFT_MAGENTA, CombatFxClient.DEEP_PURPLE, 0.85f, 22, true);
            spawnGlowBurst(x, y, z, 1.45f, CombatFxClient.RIFT_MAGENTA, 14);
        }

        if ((state & STATE_WAVE) != 0) {
            Integer lastWave = LAST_WAVE_TICK.get(entityId);
            if (lastWave == null || shark.tickCount - lastWave >= 24) {
                LAST_WAVE_TICK.put(entityId, shark.tickCount);
                CombatFxClient.spawnShockwaveRing(x, y, z, 0.25f, 1.45f, 0.08f,
                        CombatFxClient.VOID_CYAN, CombatFxClient.ABYSS_TEAL, 0.36f, 14, false);
            }
        } else {
            LAST_WAVE_TICK.remove(entityId);
        }
    }

    private static int computeState(RiftSharkEntity shark) {
        Vec3 motion = shark.getDeltaMovement();
        double speed = motion.horizontalDistance();
        Entity target = shark.getTarget();
        int state = 0;
        if (speed > 0.24) {
            state |= STATE_DASH;
        }
        if (target != null && (speed > 0.12 || shark.distanceToSqr(target) < 64.0)) {
            state |= STATE_LUNGE;
        }
        if (shark.isInWater() && (speed > 0.03 || Math.abs(motion.y) > 0.025)) {
            state |= STATE_WAVE;
        }
        if (shark.getMaxHealth() > 0.0f
                && shark.getHealth() <= shark.getMaxHealth() * 0.35f) {
            state |= STATE_FRENZY;
        }
        return state;
    }

    private static void spawnGlowBurst(double x, double y, double z,
                                       float radius, int color, int duration) {
        CombatFxClient.spawnShockwaveRing(x, y, z, 0.05f, radius, 0.18f,
                color, CombatFxClient.CORE_FLASH, 0.55f, duration, true);
        CombatFxClient.spawnShockwaveRing(x, y, z, 0.18f, radius * 0.65f,
                Math.max(0.12f, radius * 0.30f),
                CombatFxClient.RIFT_MAGENTA, color, 0.38f, duration + 2, false);
    }

    private static boolean entered(int state, int previous, int flag) {
        return (state & flag) != 0 && (previous & flag) == 0;
    }
}
