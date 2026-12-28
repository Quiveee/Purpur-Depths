package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class CityBorderRenderer {
    public static final int BORDER_RADIUS = 64;
    private static final DustParticleOptions CAPITAL_DUST = new DustParticleOptions(new Vector3f(0.95f, 0.78f, 0.22f), 1.35f);
    private static final DustParticleOptions CITY_DUST = new DustParticleOptions(new Vector3f(0.28f, 0.80f, 0.88f), 1.2f);
    private static final Set<UUID> HIDDEN_BORDERS = new HashSet<>();
    private static int ticks = 0;

    public static boolean toggle(UUID id) {
        if (HIDDEN_BORDERS.contains(id)) {
            HIDDEN_BORDERS.remove(id);
            return true; // now visible
        } else {
            HIDDEN_BORDERS.add(id);
            return false; // now hidden
        }
    }

    public static boolean isVisible(UUID id) {
        return !HIDDEN_BORDERS.contains(id);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ticks++;
        if (ticks % 8 != 0) return;

        ServerLevel overworld = event.getServer().overworld();
        EmpireSavedData data = EmpireSavedData.get(overworld);

        for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
            if (sp.serverLevel() != overworld) continue;
            if (HIDDEN_BORDERS.contains(sp.getUUID())) continue;

            EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
            if (pd.cities.isEmpty()) continue;

            double px = sp.getX();
            double py = sp.getY();
            double pz = sp.getZ();

            for (EmpireSavedData.CityEntry ce : pd.cities) {
                BlockPos c = ce.pos;
                int minX = c.getX() - BORDER_RADIUS;
                int maxX = c.getX() + BORDER_RADIUS;
                int minZ = c.getZ() - BORDER_RADIUS;
                int maxZ = c.getZ() + BORDER_RADIUS;

                // Quick reject if player is far from this city's square perimeter
                if (px < minX - 32 || px > maxX + 32 || pz < minZ - 32 || pz > maxZ + 32) continue;

                DustParticleOptions dust = ce.capital ? CAPITAL_DUST : CITY_DUST;
                double baseY = Math.max(overworld.getMinBuildHeight(), py - 2.0);

                // Draw only the nearby perimeter edges with soft, sparse vertical curtain dots
                if (Math.abs(px - minX) <= 32) drawEdgeZ(overworld, sp, dust, minX, minZ, maxZ, pz, baseY);
                if (Math.abs(px - maxX) <= 32) drawEdgeZ(overworld, sp, dust, maxX, minZ, maxZ, pz, baseY);
                if (Math.abs(pz - minZ) <= 32) drawEdgeX(overworld, sp, dust, minZ, minX, maxX, px, baseY);
                if (Math.abs(pz - maxZ) <= 32) drawEdgeX(overworld, sp, dust, maxZ, minX, maxX, px, baseY);
            }
        }
    }

    private static void drawEdgeZ(ServerLevel level, ServerPlayer sp, DustParticleOptions dust,
                                  int x, int minZ, int maxZ, double pz, double baseY) {
        int start = Math.max(minZ, (int) pz - 26);
        int end = Math.min(maxZ, (int) pz + 26);
        for (int z = start; z <= end; z += 4) {
            for (int h = 0; h <= 8; h += 4) {
                level.sendParticles(sp, dust, false, x + 0.5, baseY + h, z + 0.5, 1, 0.0, 0.15, 0.0, 0.0);
            }
        }
    }

    private static void drawEdgeX(ServerLevel level, ServerPlayer sp, DustParticleOptions dust,
                                  int z, int minX, int maxX, double px, double baseY) {
        int start = Math.max(minX, (int) px - 26);
        int end = Math.min(maxX, (int) px + 26);
        for (int x = start; x <= end; x += 4) {
            for (int h = 0; h <= 8; h += 4) {
                level.sendParticles(sp, dust, false, x + 0.5, baseY + h, z + 0.5, 1, 0.0, 0.15, 0.0, 0.0);
            }
        }
    }
}
