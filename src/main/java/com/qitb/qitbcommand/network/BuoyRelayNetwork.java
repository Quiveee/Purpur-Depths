package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.RiftBuoyRelayEvents;
import com.qitb.qitbcommand.client.BuoyNetworkScreen;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class BuoyRelayNetwork {

    private BuoyRelayNetwork() {}

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                OpenBuoyNetworkPayload.TYPE,
                OpenBuoyNetworkPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientOpenHelper.open(payload);
                    }
                })
        );
        registrar.playToServer(
                BuoyWarpPayload.TYPE,
                BuoyWarpPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer sp) {
                        RiftBuoyRelayEvents.handleWarpRequest(sp, payload.origin(), payload.destination());
                    }
                })
        );
    }

    private static final class ClientOpenHelper {
        private static void open(OpenBuoyNetworkPayload payload) {
            BuoyNetworkScreen.open(payload);
        }
    }
}
