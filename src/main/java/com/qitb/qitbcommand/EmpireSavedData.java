package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

public class EmpireSavedData extends SavedData {
    public static final String NAME = "qitb_empire_data";

    public static final Factory<EmpireSavedData> FACTORY = new Factory<>(
            EmpireSavedData::new,
            EmpireSavedData::load,
            null
    );

    public static class CityEntry {
        public BlockPos pos;
        public String name;
        public boolean capital;

        public CityEntry(BlockPos pos, String name, boolean capital) {
            this.pos = pos;
            this.name = name;
            this.capital = capital;
        }
    }

    public static class PendingDrop {
        public UUID owner;
        public BlockPos landPos;
        public int ticksLeft;
        public int tier; // 0=Industrial, 1=Expedition, 2=Sovereign

        public PendingDrop(UUID owner, BlockPos landPos, int ticksLeft, int tier) {
            this.owner = owner;
            this.landPos = landPos;
            this.ticksLeft = ticksLeft;
            this.tier = tier;
        }
    }

    public static class PlayerData {
        public boolean kitClaimed = false;
        public int contractsDone = 0;
        public int dropsCalled = 0;
        public int dropCooldownTicks = 0;
        public int warpCooldownTicks = 0;
        public int rationCooldownTicks = 0;
        public int rerollCooldownTicks = 0;
        public int contractCooldownTicks = 0;
        // 0=none, 1=kills, 2=sky, 3=deep, 4=march, 5=ores, 6=smelt, 7=logs, 8=apex
        public int contractType = 0;
        public int contractTier = 0; // 0=STANDARD, 1=HAZARD, 2=ELITE
        public int contractProgress = 0;
        public int contractGoal = 0;
        // Lifetime stats
        public int totalOresMined = 0;
        public int totalKills = 0;
        public int totalMeters = 0;
        public List<CityEntry> cities = new ArrayList<>();
        public double lastX = Double.NaN;
        public double lastZ = Double.NaN;
        public double walkAccum = 0.0;
    }

    private final Map<UUID, PlayerData> players = new HashMap<>();
    private final List<PendingDrop> pendingDrops = new ArrayList<>();

    public static EmpireSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public PlayerData getOrCreate(UUID id) {
        return players.computeIfAbsent(id, k -> new PlayerData());
    }

    public List<PendingDrop> getPendingDrops() {
        return pendingDrops;
    }

    public static EmpireSavedData load(CompoundTag tag, HolderLookup.Provider lookup) {
        EmpireSavedData data = new EmpireSavedData();
        ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
        for (Tag raw : list) {
            CompoundTag p = (CompoundTag) raw;
            UUID id = p.getUUID("uuid");
            PlayerData pd = new PlayerData();
            pd.kitClaimed = p.getBoolean("kitClaimed");
            pd.contractsDone = p.getInt("contractsDone");
            pd.dropsCalled = p.getInt("dropsCalled");
            pd.dropCooldownTicks = p.getInt("dropCooldownTicks");
            pd.warpCooldownTicks = p.getInt("warpCooldownTicks");
            pd.rationCooldownTicks = p.getInt("rationCooldownTicks");
            pd.rerollCooldownTicks = p.getInt("rerollCooldownTicks");
            pd.contractCooldownTicks = p.getInt("contractCooldownTicks");
            pd.contractType = p.getInt("contractType");
            pd.contractTier = p.getInt("contractTier");
            pd.contractProgress = p.getInt("contractProgress");
            pd.contractGoal = p.getInt("contractGoal");
            pd.totalOresMined = p.getInt("totalOresMined");
            pd.totalKills = p.getInt("totalKills");
            pd.totalMeters = p.getInt("totalMeters");

            ListTag cityList = p.getList("cities", Tag.TAG_COMPOUND);
            int idx = 1;
            for (Tag cRaw : cityList) {
                CompoundTag c = (CompoundTag) cRaw;
                BlockPos pos = new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z"));
                String name = c.contains("name") ? c.getString("name") : ("Charter #" + idx);
                boolean cap = c.getBoolean("capital");
                pd.cities.add(new CityEntry(pos, name, cap));
                idx++;
            }
            if (!pd.cities.isEmpty() && pd.cities.stream().noneMatch(ci -> ci.capital)) {
                pd.cities.get(0).capital = true;
            }
            data.players.put(id, pd);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (var entry : players.entrySet()) {
            CompoundTag p = new CompoundTag();
            PlayerData pd = entry.getValue();
            p.putUUID("uuid", entry.getKey());
            p.putBoolean("kitClaimed", pd.kitClaimed);
            p.putInt("contractsDone", pd.contractsDone);
            p.putInt("dropsCalled", pd.dropsCalled);
            p.putInt("dropCooldownTicks", pd.dropCooldownTicks);
            p.putInt("warpCooldownTicks", pd.warpCooldownTicks);
            p.putInt("rationCooldownTicks", pd.rationCooldownTicks);
            p.putInt("rerollCooldownTicks", pd.rerollCooldownTicks);
            p.putInt("contractCooldownTicks", pd.contractCooldownTicks);
            p.putInt("contractType", pd.contractType);
            p.putInt("contractTier", pd.contractTier);
            p.putInt("contractProgress", pd.contractProgress);
            p.putInt("contractGoal", pd.contractGoal);
            p.putInt("totalOresMined", pd.totalOresMined);
            p.putInt("totalKills", pd.totalKills);
            p.putInt("totalMeters", pd.totalMeters);

            ListTag cityList = new ListTag();
            for (CityEntry ce : pd.cities) {
                CompoundTag c = new CompoundTag();
                c.putInt("x", ce.pos.getX());
                c.putInt("y", ce.pos.getY());
                c.putInt("z", ce.pos.getZ());
                c.putString("name", ce.name);
                c.putBoolean("capital", ce.capital);
                cityList.add(c);
            }
            p.put("cities", cityList);
            list.add(p);
        }
        tag.put("players", list);
        return tag;
    }
}
