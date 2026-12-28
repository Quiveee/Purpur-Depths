package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.CommandLogic;
import com.qitb.qitbcommand.client.ClientCommandHandler;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("2");

        registrar.playToClient(
                SyncCommandPayload.TYPE,
                SyncCommandPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientCommandHandler.handleSync(payload))
        );

        registrar.playToServer(
                CommandActionPayload.TYPE,
                CommandActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer sp) {
                        CommandLogic.handleAction(sp, payload.action(), payload.index(), payload.text());
                    }
                })
        );
    }
}
