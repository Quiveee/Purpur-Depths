package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.RiftMiasmaEvents;
import com.qitb.qitbcommand.network.RiftMiasmaPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Holds the synced Rift Miasma gauge and draws a compact meter in the top-left corner. */
@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public final class RiftMiasmaHud {
    private static final int BAR_WIDTH = 72;

    private static int percent;
    private static boolean shielded;
    private static boolean inKrath;

    static void update(RiftMiasmaPayload payload) {
        percent = payload.percent();
        shielded = payload.shielded();
        inKrath = payload.inKrath();
    }

    static int percent() {
        return percent;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (percent <= 0 || mc.player == null || mc.options.hideGui || mc.player.isSpectator()
                || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        int color = shielded ? 0xFF6EF5EB
                : percent >= RiftMiasmaEvents.HIGH_THRESHOLD ? 0xFFFF5555
                : percent >= RiftMiasmaEvents.MID_THRESHOLD ? 0xFFFFAA33
                : inKrath ? 0xFFFFCC44 : 0xFFB080FF;
        GuiGraphics gui = event.getGuiGraphics();
        int x = 6;
        int y = 6;
        String titleKey = inKrath ? "hud.qitbcommand.krathic_crush" : "hud.qitbcommand.rift_miasma";
        gui.drawString(mc.font,
                Component.translatable(titleKey, percent), x, y, color);
        gui.fill(x - 1, y + 10, x + BAR_WIDTH + 1, y + 15, 0x90000000);
        gui.fill(x, y + 11, x + BAR_WIDTH * Math.min(percent, 100) / 100, y + 14, color);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        percent = 0;
        shielded = false;
        inKrath = false;
    }

    private RiftMiasmaHud() {}
}
