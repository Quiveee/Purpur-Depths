package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.entity.RiftSharkEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Hides the old entity model; the server-driven BlockDisplay rig is the visible body. */
@EventBusSubscriber(modid = "qitbcommand", value = Dist.CLIENT)
public final class RiftSharkClientHooks {
    private RiftSharkClientHooks() {
    }

    @SubscribeEvent
    public static void hideVanillaModel(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof RiftSharkEntity) {
            event.setCanceled(true);
        }
    }
}
