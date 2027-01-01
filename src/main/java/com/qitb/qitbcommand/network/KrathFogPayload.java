package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: toggles Krath's thick pitch-black abyss fog. */
public record KrathFogPayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<KrathFogPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "krath_fog"));

    public static final StreamCodec<ByteBuf, KrathFogPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, KrathFogPayload::enabled,
            KrathFogPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
