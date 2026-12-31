package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record BuoyWarpPayload(
        BlockPos origin,
        BlockPos destination,
        Action action,
        boolean publicChannel
) implements CustomPacketPayload {

    public enum Action {
        WARP,
        QUERY_CHANNEL,
        SET_CHANNEL,
        TOGGLE_CHANNEL
    }

    public BuoyWarpPayload(BlockPos origin, BlockPos destination) {
        this(origin, destination, Action.WARP, true);
    }

    public static final Type<BuoyWarpPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "buoy_warp"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BuoyWarpPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.origin);
                buf.writeBlockPos(p.destination);
                buf.writeEnum(p.action);
                buf.writeBoolean(p.publicChannel);
            },
            buf -> new BuoyWarpPayload(
                    buf.readBlockPos(),
                    buf.readBlockPos(),
                    buf.readEnum(Action.class),
                    buf.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
