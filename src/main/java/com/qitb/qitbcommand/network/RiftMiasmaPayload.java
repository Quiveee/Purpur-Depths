package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the player's own Rift Miasma gauge (0..100). */
public record RiftMiasmaPayload(int percent, boolean shielded, boolean inKrath) implements CustomPacketPayload {
    public static final Type<RiftMiasmaPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_miasma"));

    public static final StreamCodec<ByteBuf, RiftMiasmaPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RiftMiasmaPayload::percent,
            ByteBufCodecs.BOOL, RiftMiasmaPayload::shielded,
            ByteBufCodecs.BOOL, RiftMiasmaPayload::inKrath,
            RiftMiasmaPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
