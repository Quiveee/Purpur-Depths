package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.EmpireSavedData;
import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record SyncCommandPayload(
        boolean openScreen,
        boolean kitClaimed,
        int contractsDone,
        int dropsCalled,
        int dropCooldownSec,
        int warpCooldownSec,
        int rationCooldownSec,
        int rerollCooldownSec,
        int contractType,
        int contractTier,
        int contractProgress,
        int contractGoal,
        int totalOresMined,
        int totalKills,
        int totalMeters,
        String rankName,
        String contractTitle,
        List<CityInfo> cities
) implements CustomPacketPayload {

    public record CityInfo(BlockPos pos, String name, boolean capital) {}

    public static final Type<SyncCommandPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "sync_command"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncCommandPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBoolean(p.openScreen);
                        buf.writeBoolean(p.kitClaimed);
                        buf.writeVarInt(p.contractsDone);
                        buf.writeVarInt(p.dropsCalled);
                        buf.writeVarInt(p.dropCooldownSec);
                        buf.writeVarInt(p.warpCooldownSec);
                        buf.writeVarInt(p.rationCooldownSec);
                        buf.writeVarInt(p.rerollCooldownSec);
                        buf.writeVarInt(p.contractType);
                        buf.writeVarInt(p.contractTier);
                        buf.writeVarInt(p.contractProgress);
                        buf.writeVarInt(p.contractGoal);
                        buf.writeVarInt(p.totalOresMined);
                        buf.writeVarInt(p.totalKills);
                        buf.writeVarInt(p.totalMeters);
                        buf.writeUtf(p.rankName);
                        buf.writeUtf(p.contractTitle);
                        buf.writeVarInt(p.cities.size());
                        for (CityInfo c : p.cities) {
                            buf.writeBlockPos(c.pos());
                            buf.writeUtf(c.name());
                            buf.writeBoolean(c.capital());
                        }
                    },
                    buf -> {
                        boolean open = buf.readBoolean();
                        boolean kit = buf.readBoolean();
                        int done = buf.readVarInt();
                        int drops = buf.readVarInt();
                        int dCd = buf.readVarInt();
                        int wCd = buf.readVarInt();
                        int raCd = buf.readVarInt();
                        int reCd = buf.readVarInt();
                        int cType = buf.readVarInt();
                        int cTier = buf.readVarInt();
                        int cProg = buf.readVarInt();
                        int cGoal = buf.readVarInt();
                        int ores = buf.readVarInt();
                        int kills = buf.readVarInt();
                        int meters = buf.readVarInt();
                        String rank = buf.readUtf();
                        String cTitle = buf.readUtf();
                        int count = buf.readVarInt();
                        List<CityInfo> cities = new ArrayList<>(count);
                        for (int i = 0; i < count; i++) {
                            cities.add(new CityInfo(buf.readBlockPos(), buf.readUtf(), buf.readBoolean()));
                        }
                        return new SyncCommandPayload(open, kit, done, drops, dCd, wCd, raCd, reCd,
                                cType, cTier, cProg, cGoal, ores, kills, meters, rank, cTitle, cities);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static List<CityInfo> fromEntries(List<EmpireSavedData.CityEntry> entries) {
        List<CityInfo> out = new ArrayList<>(entries.size());
        for (EmpireSavedData.CityEntry e : entries) {
            out.add(new CityInfo(e.pos, e.name, e.capital));
        }
        return out;
    }
}
