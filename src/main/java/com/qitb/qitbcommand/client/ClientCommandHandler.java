package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.network.SyncCommandPayload;
import net.minecraft.client.Minecraft;

public class ClientCommandHandler {
    public static void handleSync(SyncCommandPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CommandDeskScreen screen) {
            screen.updateData(payload);
        } else if (payload.openScreen()) {
            mc.setScreen(new CommandDeskScreen(payload));
        }
    }
}
