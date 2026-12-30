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
 * Tracks generated Rift Kraken Arena centers so each major desolate_rifts basin
 * hosts cleanly spaced arenas and tracks which arenas have had a Rift Altar placed.
 */
public class RiftKrakenArenaSavedData extends SavedData {

    private static final String DATA_NAME = "qitbcommand_kraken_arenas";
    public static final double ARENA_INNER_RADIUS = 17.0D;
    public static final double ARENA_RADIUS = 24.0D;
    public static final double ARENA_TENTACLE_RING_RADIUS = 22.0D;
    public static final double MIN_SEPARATION_SQ = 1024.0D * 1024.0D;

    private final List<BlockPos> arenas = new ArrayList<>();
    private final Set<Long> altarPlaced = new HashSet<>();

    public static RiftKrakenArenaSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(RiftKrakenArenaSavedData::new, RiftKrakenArenaSavedData::load, null),
                DATA_NAME
        );
    }

    public static RiftKrakenArenaSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        RiftKrakenArenaSavedData data = new RiftKrakenArenaSavedData();
        ListTag list = tag.getList("arenas", Tag.TAG_LONG);
        for (int i = 0; i < list.size(); i++) {
            data.arenas.add(BlockPos.of(((LongTag) list.get(i)).getAsLong()));
        }
        ListTag altarList = tag.getList("altars", Tag.TAG_LONG);
        for (int i = 0; i < altarList.size(); i++) {
            data.altarPlaced.add(((LongTag) altarList.get(i)).getAsLong());
        }
        return data;
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos p : arenas) {
            list.add(LongTag.valueOf(p.asLong()));
        }
        tag.put("arenas", list);
        ListTag altarList = new ListTag();
        for (Long posLong : altarPlaced) {
            altarList.add(LongTag.valueOf(posLong));
        }
        tag.put("altars", altarList);
        return tag;
    }

    public synchronized boolean canPlaceAt(BlockPos candidate) {
        for (BlockPos p : arenas) {
            // The deterministic arena center is recorded as soon as any of its chunks
            // generates, so the arena's own chunks must still be allowed to finish.
            if (p.equals(candidate)) {
                continue;
            }
            if (p.distSqr(candidate) < MIN_SEPARATION_SQ) {
                return false;
            }
        }
        return true;
    }

    public synchronized void recordArena(BlockPos center) {
        BlockPos immutable = center.immutable();
        if (!arenas.contains(immutable)) {
            arenas.add(immutable);
            setDirty();
        }
    }

    public synchronized boolean hasAltarPlaced(BlockPos center) {
        return altarPlaced.contains(center.asLong());
    }

    public synchronized void markAltarPlaced(BlockPos center) {
        if (altarPlaced.add(center.asLong())) {
            setDirty();
        }
    }

    public synchronized List<BlockPos> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(arenas));
    }

    public synchronized BlockPos findNearest(BlockPos origin, double maxRadius) {
        double bestSq = maxRadius * maxRadius;
        BlockPos best = null;
        for (BlockPos p : arenas) {
            double d = p.distSqr(origin);
            if (d <= bestSq) {
                bestSq = d;
                best = p;
            }
        }
        return best;
    }
}
