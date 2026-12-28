package com.qitb.qitbcommand;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.*;

public class WaveEffectManager {
    private static final DustColorTransitionOptions WAVE_BODY =
            new DustColorTransitionOptions(new Vector3f(0.08f, 0.42f, 0.68f), new Vector3f(0.24f, 0.88f, 0.96f), 1.8f);
    private static final DustColorTransitionOptions WAVE_CREST =
            new DustColorTransitionOptions(new Vector3f(0.76f, 0.98f, 1.0f), new Vector3f(0.28f, 0.82f, 0.92f), 1.55f);

    private static class ActiveWave {
        final ServerLevel level;
        final UUID ownerId;
        Vec3 pos;
        final Vec3 dir;
        final Vec3 right;
        int stepsLeft = 18;
        final Set<UUID> hitEntities = new HashSet<>();

        ActiveWave(ServerLevel level, UUID ownerId, Vec3 start, Vec3 dir) {
            this.level = level;
            this.ownerId = ownerId;
            this.pos = start;
            this.dir = dir;
            this.right = new Vec3(-dir.z, 0, dir.x);
        }
    }

    private static final List<ActiveWave> WAVES = new ArrayList<>();

    public static void spawnWave(ServerLevel level, ServerPlayer owner, Vec3 start, Vec3 dir) {
        WAVES.add(new ActiveWave(level, owner.getUUID(), start, dir));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (WAVES.isEmpty()) return;
        Iterator<ActiveWave> it = WAVES.iterator();
        while (it.hasNext()) {
            ActiveWave w = it.next();
            w.stepsLeft--;
            w.pos = w.pos.add(w.dir.scale(1.0));

            for (double side = -2.6; side <= 2.6; side += 0.65) {
                Vec3 p = w.pos.add(w.right.scale(side));
                // Curved wave arch: taller in center, sweeping down at edges
                double arch = 1.0 - (Math.abs(side) / 3.2);
                double maxH = 2.0 + arch * 1.8;

                for (double h = 0.25; h < maxH; h += 0.85) {
                    w.level.sendParticles(WAVE_BODY, p.x, p.y + h, p.z, 2, 0.16, 0.18, 0.16, 0.0);
                }
                w.level.sendParticles(WAVE_CREST, p.x, p.y + maxH, p.z, 2, 0.2, 0.1, 0.2, 0.0);
                w.level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + maxH * 0.7, p.z, 3, 0.18, 0.2, 0.18, 0.14);
                w.level.sendParticles(ParticleTypes.FALLING_WATER, p.x, p.y + maxH * 0.85, p.z, 2, 0.2, 0.12, 0.2, 0.05);
                w.level.sendParticles(ParticleTypes.CLOUD, p.x, p.y + maxH + 0.1, p.z, 1, 0.15, 0.05, 0.15, 0.01);
            }

            AABB box = new AABB(
                    w.pos.x - 2.8, w.pos.y - 1.0, w.pos.z - 2.8,
                    w.pos.x + 2.8, w.pos.y + 3.8, w.pos.z + 2.8
            );
            ServerPlayer owner = w.level.getServer().getPlayerList().getPlayer(w.ownerId);
            List<LivingEntity> mobs = w.level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUUID().equals(w.ownerId) && !w.hitEntities.contains(e.getUUID()));
            for (LivingEntity e : mobs) {
                w.hitEntities.add(e.getUUID());
                if (owner != null) {
                    e.hurt(w.level.damageSources().playerAttack(owner), 9.0f);
                } else {
                    e.hurt(w.level.damageSources().magic(), 9.0f);
                }
                e.push(w.dir.x * 1.4, 0.55, w.dir.z * 1.4);
                e.hurtMarked = true;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1, false, true));
            }

            if (w.stepsLeft <= 0) {
                it.remove();
            }
        }
    }
}
