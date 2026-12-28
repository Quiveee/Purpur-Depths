package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record WorldGlowPayload(
        boolean showBorders,
        List<BorderInfo> cities,
        List<BlockPos> relays
) implements CustomPacketPayload {

    public record BorderInfo(BlockPos pos, boolean capital) {}

    public static final Type<WorldGlowPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "world_glow"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WorldGlowPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBoolean(p.showBorders);
                        buf.writeVarInt(p.cities.size());
                        for (BorderInfo b : p.cities) {
                            buf.writeBlockPos(b.pos());
                            buf.writeBoolean(b.capital());
                        }
                        buf.writeVarInt(p.relays.size());
                        for (BlockPos r : p.relays) {
                            buf.writeBlockPos(r);
                        }
                    },
                    buf -> {
                        boolean show = buf.readBoolean();
                        int cCount = buf.readVarInt();
                        List<BorderInfo> cities = new ArrayList<>(cCount);
                        for (int i = 0; i < cCount; i++) {
                            cities.add(new BorderInfo(buf.readBlockPos(), buf.readBoolean()));
                        }
                        int rCount = buf.readVarInt();
                        List<BlockPos> relays = new ArrayList<>(rCount);
                        for (int i = 0; i < rCount; i++) {
                            relays.add(buf.readBlockPos());
                        }
                        return new WorldGlowPayload(show, cities, relays);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
