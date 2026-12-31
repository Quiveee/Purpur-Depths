package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public final class RiftKrakenClientEvents {
    private static final double FX_RANGE_SQR = 128.0 * 128.0;
    private static final double MUSIC_RANGE_SQR = 56.0 * 56.0;
    private static final Map<Integer, KrakenFxState> KRAKEN_STATES = new HashMap<>();
    private static Object lastLevel;
    private static int clientTickCounter;
    private static net.minecraft.client.resources.sounds.SoundInstance krakenMusicInstance = null;

    private RiftKrakenClientEvents() {}

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RiftKrakenModel.LAYER_LOCATION, RiftKrakenModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RIFT_KRAKEN.get(), RiftKrakenRenderer::new);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        KRAKEN_STATES.clear();
        lastLevel = null;
        CombatFxClient.clearWorldEffects();
        if (krakenMusicInstance != null) {
            Minecraft.getInstance().getSoundManager().stop(krakenMusicInstance);
            krakenMusicInstance = null;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (!KRAKEN_STATES.isEmpty() || lastLevel != null) {
                KRAKEN_STATES.clear();
                lastLevel = null;
            }
            if (krakenMusicInstance != null) {
                mc.getSoundManager().stop(krakenMusicInstance);
                krakenMusicInstance = null;
            }
            return;
        }
        if (mc.level != lastLevel) {
            KRAKEN_STATES.clear();
            CombatFxClient.clearWorldEffects();
            lastLevel = mc.level;
            if (krakenMusicInstance != null) {
                mc.getSoundManager().stop(krakenMusicInstance);
                krakenMusicInstance = null;
            }
        }
        if (mc.isPaused()) return;

        boolean nearLivingKraken = false;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof RiftKrakenEntity kraken && kraken.isAlive() && !kraken.isInvisible()) {
                if (kraken.distanceToSqr(mc.player) <= MUSIC_RANGE_SQR) {
                    nearLivingKraken = true;
                    break;
                }
            }
        }

        if (nearLivingKraken && !mc.player.isSpectator()) {
            if (krakenMusicInstance == null || !mc.getSoundManager().isActive(krakenMusicInstance)) {
                if (krakenMusicInstance != null) {
                    mc.getSoundManager().stop(krakenMusicInstance);
                }
                krakenMusicInstance = new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                        com.qitb.qitbcommand.ModSounds.KRAKEN_BOSS_MUSIC.get().getLocation(),
                        net.minecraft.sounds.SoundSource.MUSIC,
                        1.0F, 1.0F,
                        net.minecraft.util.RandomSource.create(),
                        true, 0,
                        net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,
                        0.0D, 0.0D, 0.0D,
                        true
                );
                mc.getSoundManager().play(krakenMusicInstance);
            }
        } else {
            if (krakenMusicInstance != null) {
                mc.getSoundManager().stop(krakenMusicInstance);
                krakenMusicInstance = null;
            }
        }

        clientTickCounter++;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof RiftKrakenEntity kraken)) continue;
            if (!kraken.isAlive() || kraken.isInvisible()) continue;
            if (kraken.distanceToSqr(mc.player) > FX_RANGE_SQR) continue;

            KrakenFxState state = KRAKEN_STATES.computeIfAbsent(kraken.getId(), id -> new KrakenFxState(kraken));
            state.seenTick = clientTickCounter;

            double x = kraken.getX();
            double y = kraken.getY();
            double z = kraken.getZ();
            double coreY = y + Math.max(2.0, kraken.getBbHeight() * 0.56);

            int atkType = kraken.getAttackType();
            int atkAnim = kraken.getAttackAnim();
            boolean exposed = kraken.isExposed();
            boolean enraged = kraken.isEnraged();
            boolean shrouded = kraken.isShrouded();

            // Periodic ambient abyssal pulse / mist ring near the boss
            int ringInterval = enraged ? 18 : 28;
            if ((kraken.tickCount + kraken.getId()) % ringInterval == 0) {
                int outer = exposed ? CombatFxClient.VOID_CYAN
                        : enraged ? CombatFxClient.RIFT_MAGENTA
                        : shrouded ? CombatFxClient.DEEP_PURPLE
                        : CombatFxClient.ABYSS_TEAL;
                int inner = exposed ? CombatFxClient.CORE_FLASH
                        : enraged ? CombatFxClient.VOID_CYAN
                        : shrouded ? CombatFxClient.VOID_CYAN
                        : CombatFxClient.DEEP_PURPLE;
                CombatFxClient.spawnShockwaveRing(
                        x, y + 0.22, z,
                        1.8F, enraged ? 9.5F : 7.8F, 1.05F,
                        outer, inner, shrouded ? 0.34F : 0.44F,
                        28, enraged
                );
            }

            // Periodic subtle core aura pulse so the boss stays legible in deep darkness
            int haloInterval = enraged ? 34 : 52;
            if ((kraken.tickCount + kraken.getId() * 3) % haloInterval == 0) {
                CombatFxClient.spawnGlowHalo(
                        x, coreY, z,
                        2.6F, enraged ? 6.8F : 5.4F,
                        exposed ? CombatFxClient.CORE_FLASH : CombatFxClient.VOID_CYAN,
                        enraged ? CombatFxClient.RIFT_MAGENTA : CombatFxClient.DEEP_PURPLE,
                        shrouded ? 0.22F : 0.34F, 26
                );
            }

            // Phase & state transition bursts
            if (!state.wasEnraged && enraged) {
                CombatFxClient.spawnShockwaveRing(x, y + 0.35, z,
                        2.0F, 16.0F, 1.6F,
                        CombatFxClient.RIFT_MAGENTA, CombatFxClient.VOID_CYAN, 0.90F, 34, true);
                CombatFxClient.spawnRiftPillar(x, y, z,
                        2.4F, 0.9F, 18.0F,
                        CombatFxClient.RIFT_MAGENTA, CombatFxClient.VOID_CYAN, 0.72F, 36);
                CombatFxClient.spawnGlowHalo(x, coreY, z,
                        2.5F, 10.5F, CombatFxClient.CORE_FLASH, CombatFxClient.RIFT_MAGENTA, 0.85F, 24);
            }

            if (!state.wasExposed && exposed) {
                CombatFxClient.spawnShockwaveRing(x, y + 0.3, z,
                        1.6F, 12.5F, 1.35F,
                        CombatFxClient.VOID_CYAN, CombatFxClient.CORE_FLASH, 0.85F, 26, true);
                CombatFxClient.spawnRiftPillar(x, y, z,
                        1.9F, 0.7F, 14.5F,
                        CombatFxClient.VOID_CYAN, CombatFxClient.CORE_FLASH, 0.66F, 28);
                CombatFxClient.spawnGlowHalo(x, coreY, z,
                        2.2F, 8.8F, 0xFFFFFF, CombatFxClient.VOID_CYAN, 0.82F, 20);
            }

            if (!state.wasShrouded && shrouded) {
                CombatFxClient.spawnShockwaveRing(x, y + 0.4, z,
                        1.4F, 10.0F, 1.4F,
                        CombatFxClient.DEEP_PURPLE, CombatFxClient.VOID_CYAN, 0.62F, 28, true);
                CombatFxClient.spawnGlowHalo(x, coreY, z,
                        2.0F, 7.2F, CombatFxClient.DEEP_PURPLE, 0x1A0B38, 0.55F, 24);
            }

            // Attack event hooks
            boolean attackChanged = atkType != state.lastAttackType;
            if (attackChanged && atkType != RiftKrakenEntity.ATTACK_NONE) {
                switch (atkType) {
                    case RiftKrakenEntity.ATTACK_SLAM -> {
                        // Slam windup telegraph
                        CombatFxClient.spawnGlowHalo(x, coreY + 0.5, z,
                                1.8F, 7.4F, CombatFxClient.RIFT_MAGENTA, CombatFxClient.VOID_CYAN, 0.72F, 22);
                        CombatFxClient.spawnShockwaveRing(x, y + 0.28, z,
                                1.2F, 8.0F, 0.9F,
                                CombatFxClient.DEEP_PURPLE, CombatFxClient.RIFT_MAGENTA, 0.58F, 18, false);
                    }
                    case RiftKrakenEntity.ATTACK_LASH -> {
                        CombatFxClient.spawnShockwaveRing(x, y + 0.35, z,
                                1.5F, 8.5F, 1.1F,
                                CombatFxClient.DEEP_PURPLE, CombatFxClient.RIFT_MAGENTA, 0.70F, 22, false);
                        CombatFxClient.spawnGlowHalo(x, coreY, z,
                                1.4F, 5.0F, CombatFxClient.DEEP_PURPLE, CombatFxClient.RIFT_MAGENTA, 0.60F, 14);
                    }
                    case RiftKrakenEntity.ATTACK_PULL -> {
                        CombatFxClient.spawnGlowHalo(x, coreY, z,
                                2.2F, 7.5F, CombatFxClient.ABYSS_TEAL, CombatFxClient.VOID_CYAN, 0.78F, 24);
                        CombatFxClient.spawnShockwaveRing(x, y + 0.3, z,
                                1.6F, 10.0F, 1.2F,
                                CombatFxClient.ABYSS_TEAL, CombatFxClient.VOID_CYAN, 0.65F, 20, true);
                    }
                    case RiftKrakenEntity.ATTACK_BARRAGE -> {
                        CombatFxClient.spawnShockwaveRing(x, y + 0.4, z,
                                1.2F, 6.5F, 0.9F,
                                CombatFxClient.VOID_CYAN, CombatFxClient.CORE_FLASH, 0.65F, 18, false);
                        CombatFxClient.spawnRiftPillar(x, y, z,
                                1.5F, 0.5F, 10.0F,
                                CombatFxClient.VOID_CYAN, CombatFxClient.CORE_FLASH, 0.55F, 16);
                    }
                    case RiftKrakenEntity.ATTACK_MAELSTROM -> {
                        CombatFxClient.spawnShockwaveRing(x, y + 0.3, z,
                                2.2F, 15.0F, 1.5F,
                                CombatFxClient.VOID_CYAN, CombatFxClient.DEEP_PURPLE, 0.88F, 32, true);
                        CombatFxClient.spawnRiftPillar(x, y, z,
                                2.4F, 0.9F, 16.0F,
                                CombatFxClient.VOID_CYAN, CombatFxClient.RIFT_MAGENTA, 0.68F, 32);
                    }
                    case RiftKrakenEntity.ATTACK_SUMMON -> {
                        CombatFxClient.spawnRiftPillar(x, y, z,
                                2.2F, 0.7F, 18.0F,
                                CombatFxClient.RIFT_MAGENTA, CombatFxClient.CORE_FLASH, 0.78F, 36);
                        CombatFxClient.spawnShockwaveRing(x, y + 0.25, z,
                                2.0F, 14.0F, 1.4F,
                                CombatFxClient.DEEP_PURPLE, CombatFxClient.RIFT_MAGENTA, 0.82F, 30, true);
                    }
                }
            }

            // Slam impact crossing windup threshold (matches RiftKrakenModel.ATTACK_SLAM windup = atkAnim > 18)
            if (atkType == RiftKrakenEntity.ATTACK_SLAM
                    && state.lastAttackType == RiftKrakenEntity.ATTACK_SLAM
                    && state.lastAttackAnim > 18 && atkAnim <= 18) {
                CombatFxClient.spawnShockwaveRing(x, y + 0.22, z,
                        1.8F, 14.5F, 1.75F,
                        CombatFxClient.VOID_CYAN, CombatFxClient.RIFT_MAGENTA, 0.94F, 30, true);
                CombatFxClient.spawnRiftPillar(x, y, z,
                        2.3F, 0.8F, 15.5F,
                        CombatFxClient.VOID_CYAN, CombatFxClient.DEEP_PURPLE, 0.74F, 28);
                CombatFxClient.spawnGlowHalo(x, y + 1.2, z,
                        2.0F, 9.5F, CombatFxClient.CORE_FLASH, CombatFxClient.VOID_CYAN, 0.88F, 18);
            }

            // Sustained maelstrom / barrage cadence pulses
            if (atkType == RiftKrakenEntity.ATTACK_MAELSTROM && kraken.tickCount % 14 == 0) {
                CombatFxClient.spawnShockwaveRing(x, y + 0.26, z,
                        1.6F, 11.5F, 1.15F,
                        CombatFxClient.VOID_CYAN, CombatFxClient.RIFT_MAGENTA, 0.58F, 20, true);
            } else if (atkType == RiftKrakenEntity.ATTACK_BARRAGE && kraken.tickCount % 12 == 0) {
                CombatFxClient.spawnGlowHalo(x, coreY, z,
                        1.4F, 4.6F, CombatFxClient.CORE_FLASH, CombatFxClient.RIFT_MAGENTA, 0.48F, 12);
            }

            state.lastAttackType = atkType;
            state.lastAttackAnim = atkAnim;
            state.wasExposed = exposed;
            state.wasEnraged = enraged;
            state.wasShrouded = shrouded;
        }

        if (clientTickCounter % 40 == 0 && !KRAKEN_STATES.isEmpty()) {
            KRAKEN_STATES.entrySet().removeIf(entry -> clientTickCounter - entry.getValue().seenTick > 40);
        }
    }

    private static final class KrakenFxState {
        int lastAttackType;
        int lastAttackAnim;
        boolean wasExposed;
        boolean wasEnraged;
        boolean wasShrouded;
        int seenTick;

        KrakenFxState(RiftKrakenEntity kraken) {
            this.lastAttackType = kraken.getAttackType();
            this.lastAttackAnim = kraken.getAttackAnim();
            this.wasExposed = kraken.isExposed();
            this.wasEnraged = kraken.isEnraged();
            this.wasShrouded = kraken.isShrouded();
            this.seenTick = clientTickCounter;
        }
    }
}
