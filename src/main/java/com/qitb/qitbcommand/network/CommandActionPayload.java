package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CommandActionPayload(int action, int index, String text) implements CustomPacketPayload {
    public static final Type<CommandActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "command_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CommandActionPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.action);
                        buf.writeVarInt(p.index);
                        buf.writeUtf(p.text);
                    },
                    buf -> new CommandActionPayload(buf.readVarInt(), buf.readVarInt(), buf.readUtf())
            );

    public CommandActionPayload(int action) {
        this(action, 0, "");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
