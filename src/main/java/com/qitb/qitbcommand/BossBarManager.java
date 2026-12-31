package com.qitb.qitbcommand;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BossBarManager {
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> ALTAR_BARS = new HashMap<>();

    public static void updateAltar(ServerPlayer sp, String title, BossEvent.BossBarColor color, float progress) {
        ServerBossEvent bar = ALTAR_BARS.computeIfAbsent(sp.getUUID(), id ->
                new ServerBossEvent(Component.literal(title), color, BossEvent.BossBarOverlay.NOTCHED_10));
        bar.setName(Component.literal(title));
        bar.setColor(color);
        bar.setProgress(Math.min(1.0f, Math.max(0.0f, progress)));
        bar.addPlayer(sp);
    }

    public static void removeAltar(ServerPlayer sp) {
        ServerBossEvent bar = ALTAR_BARS.remove(sp.getUUID());
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    public static void update(ServerPlayer sp, EmpireSavedData.PlayerData pd) {
        if (pd.contractType == 0) {
            remove(sp);
            return;
        }
        ServerBossEvent bar = BARS.computeIfAbsent(sp.getUUID(), id ->
                new ServerBossEvent(Component.literal("Contract"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS));

        BossEvent.BossBarColor color = switch (pd.contractType) {
            case 1, 8 -> BossEvent.BossBarColor.RED;
            case 2 -> BossEvent.BossBarColor.BLUE;
            case 3 -> BossEvent.BossBarColor.YELLOW;
            case 4, 7 -> BossEvent.BossBarColor.GREEN;
            case 5 -> BossEvent.BossBarColor.PURPLE;
            case 6 -> BossEvent.BossBarColor.WHITE;
            default -> BossEvent.BossBarColor.YELLOW;
        };

        String tierPrefix = "[" + CommandLogic.tierName(pd.contractTier) + "] ";
        String title = tierPrefix + CommandLogic.contractTitle(pd.contractType);
        float progress;
        if (pd.contractType == 2) {
            progress = Math.min(1.0f, Math.max(0.0f, (float) ((sp.getY() - 64.0) / (pd.contractGoal - 64.0))));
            title += " [Y=" + (int) sp.getY() + "/" + pd.contractGoal + "]";
        } else if (pd.contractType == 3) {
            progress = Math.min(1.0f, Math.max(0.0f, (float) ((64.0 - sp.getY()) / (64.0 - pd.contractGoal))));
            title += " [Y=" + (int) sp.getY() + "/" + pd.contractGoal + "]";
        } else {
            progress = Math.min(1.0f, Math.max(0.0f, (float) ((double) pd.contractProgress / Math.max(1, pd.contractGoal))));
            title += " [" + pd.contractProgress + "/" + pd.contractGoal + "]";
        }

        bar.setName(Component.literal(title));
        bar.setColor(color);
        bar.setProgress(progress);
        bar.addPlayer(sp);
    }

    public static void remove(ServerPlayer sp) {
        ServerBossEvent bar = BARS.remove(sp.getUUID());
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }
}
