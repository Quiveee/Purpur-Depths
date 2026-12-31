package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record OpenBuoyNetworkPayload(
        BlockPos origin,
        int minX,
        int minZ,
        int maxX,
        int maxZ,
        int mapGridSize,
        int[] mapColors,
        List<BlockPos> nodes,
        int[] hops,
        int[] edgeFrom,
        int[] edgeTo,
        int cooldownSeconds,
        int cooldownTicksRemaining) implements CustomPacketPayload {

    public static final Type<OpenBuoyNetworkPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "open_buoy_network"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBuoyNetworkPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.origin);
                buf.writeInt(p.minX);
                buf.writeInt(p.minZ);
                buf.writeInt(p.maxX);
                buf.writeInt(p.maxZ);
                buf.writeVarInt(p.mapGridSize);
                buf.writeVarInt(p.mapColors.length);
                for (int c : p.mapColors) {
                    buf.writeInt(c);
                }
                buf.writeVarInt(p.nodes.size());
                for (int i = 0; i < p.nodes.size(); i++) {
                    buf.writeBlockPos(p.nodes.get(i));
                    buf.writeVarInt(p.hops[i]);
                }
                buf.writeVarInt(p.edgeFrom.length);
                for (int i = 0; i < p.edgeFrom.length; i++) {
                    buf.writeVarInt(p.edgeFrom[i]);
                    buf.writeVarInt(p.edgeTo[i]);
                }
                buf.writeVarInt(p.cooldownSeconds);
                buf.writeVarInt(p.cooldownTicksRemaining);
            },
            buf -> {
                BlockPos origin = buf.readBlockPos();
                int minX = buf.readInt();
                int minZ = buf.readInt();
                int maxX = buf.readInt();
                int maxZ = buf.readInt();
                int grid = buf.readVarInt();
                int colorLen = buf.readVarInt();
                int[] colors = new int[colorLen];
                for (int i = 0; i < colorLen; i++) {
                    colors[i] = buf.readInt();
                }
                int nodeCount = buf.readVarInt();
                List<BlockPos> nodes = new ArrayList<>(nodeCount);
                int[] hops = new int[nodeCount];
                for (int i = 0; i < nodeCount; i++) {
                    nodes.add(buf.readBlockPos());
                    hops[i] = buf.readVarInt();
                }
                int edgeCount = buf.readVarInt();
                int[] edgeFrom = new int[edgeCount];
                int[] edgeTo = new int[edgeCount];
                for (int i = 0; i < edgeCount; i++) {
                    edgeFrom[i] = buf.readVarInt();
                    edgeTo[i] = buf.readVarInt();
                }
                int cooldown = buf.readVarInt();
                return new OpenBuoyNetworkPayload(
                        origin,
                        minX,
                        minZ,
                        maxX,
                        maxZ,
                        grid,
                        colors,
                        nodes,
                        hops,
                        edgeFrom,
                        edgeTo,
                        cooldown,
                        buf.readVarInt());
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
