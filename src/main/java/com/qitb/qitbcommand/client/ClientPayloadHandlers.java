package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.network.KrathFogPayload;
import com.qitb.qitbcommand.network.RiftMiasmaPayload;
import com.qitb.qitbcommand.network.WorldGlowPayload;

public final class ClientPayloadHandlers {
    private ClientPayloadHandlers() {}

    public static void handleWorldGlow(WorldGlowPayload payload) {
        ClientWorldEffects.update(payload);
    }

    public static void handleRiftMiasma(RiftMiasmaPayload payload) {
        RiftMiasmaHud.update(payload);
    }

    public static void handleKrathFog(KrathFogPayload payload) {
        DesolateRiftsAtmosphere.setKrathFogEnabled(payload.enabled());
    }
}
