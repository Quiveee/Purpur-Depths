package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.WorldGlowPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public class CityBorderRenderer {
    public static final int BORDER_RADIUS = 64;
    private static final Set<UUID> HIDDEN_BORDERS = new HashSet<>();
    private static int ticks = 0;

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
}
