package com.qitb.qitbcommand.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Persists positions of activated Trench Pylons per dimension.
 * Used both for periodic biome aura ticks (light, air restore, piranha repel)
 * and as a fast lookup hook for the Step 3 Rift Kraken boss fight.
 */
public class TrenchPylonSavedData extends SavedData {

    private static final String DATA_NAME = "qitbcommand_active_pylons";
    private final Set<BlockPos> activePylons = new HashSet<>();

    public static TrenchPylonSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(TrenchPylonSavedData::new, TrenchPylonSavedData::load, null),
                DATA_NAME
        );
    }

    public static TrenchPylonSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        TrenchPylonSavedData data = new TrenchPylonSavedData();
        ListTag list = tag.getList("pylons", Tag.TAG_LONG);
        for (int i = 0; i < list.size(); i++) {
            data.activePylons.add(BlockPos.of(((LongTag) list.get(i)).getAsLong()));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos pos : activePylons) {
            list.add(LongTag.valueOf(pos.asLong()));
        }
        tag.put("pylons", list);
        return tag;
    }

    public void add(BlockPos pos) {
        if (activePylons.add(pos.immutable())) {
            setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (activePylons.remove(pos)) {
            setDirty();
        }
    }

    public Set<BlockPos> getAll() {
        return Collections.unmodifiableSet(activePylons);
    }

    public static boolean hasActivePylonWithin(ServerLevel level, BlockPos center, double radius) {
        TrenchPylonSavedData data = get(level);
        double rSq = radius * radius;
        for (BlockPos p : data.activePylons) {
            if (p.distSqr(center) <= rSq) {
                return true;
            }
        }
        return false;
    }

    public static List<BlockPos> getActivePylonsNear(ServerLevel level, BlockPos center, double radius) {
        TrenchPylonSavedData data = get(level);
        double rSq = radius * radius;
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos p : data.activePylons) {
            if (p.distSqr(center) <= rSq) {
                result.add(p);
            }
        }
        return result;
    }
}
