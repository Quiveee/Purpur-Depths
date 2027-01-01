package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.CommandLogic;
import com.qitb.qitbcommand.client.ClientCommandHandler;
import com.qitb.qitbcommand.client.ClientPayloadHandlers;
import com.qitb.qitbcommand.client.CombatFxClient;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");

        registrar.playToClient(
                WorldGlowPayload.TYPE,
                WorldGlowPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientPayloadHandlers.handleWorldGlow(payload);
                    }
                })
        );

        registrar.playToClient(
                RiftMiasmaPayload.TYPE,
                RiftMiasmaPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientPayloadHandlers.handleRiftMiasma(payload);
                    }
                })
        );

        registrar.playToClient(
                KrathFogPayload.TYPE,
                KrathFogPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientPayloadHandlers.handleKrathFog(payload);
                    }
                })
        );

        registrar.playToClient(
                SyncCommandPayload.TYPE,
                SyncCommandPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientCommandHandler.handleSync(payload))
        );

        registrar.playToClient(
                CombatFxPayload.TYPE,
                CombatFxPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> CombatFxClient.handle(payload))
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
