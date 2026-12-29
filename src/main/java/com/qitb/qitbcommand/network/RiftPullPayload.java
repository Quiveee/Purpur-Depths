package com.qitb.qitbcommand.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Adds velocity to the client's own player. A server-side push() + hurtMarked would REPLACE the
 * player's velocity each tick and cancel their sprint, making the maelstrom inescapable.
 */
@EventBusSubscriber(modid = "qitbcommand", bus = EventBusSubscriber.Bus.MOD)
public record RiftPullPayload(double x, double y, double z) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RiftPullPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_pull"));
    public static final StreamCodec<ByteBuf, RiftPullPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, RiftPullPayload::x,
            ByteBufCodecs.DOUBLE, RiftPullPayload::y,
            ByteBufCodecs.DOUBLE, RiftPullPayload::z,
            RiftPullPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (payload, context) -> context.player().push(payload.x(), payload.y(), payload.z()));
    }
}
