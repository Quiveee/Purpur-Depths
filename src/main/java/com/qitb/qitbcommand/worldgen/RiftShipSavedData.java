package com.qitb.qitbcommand.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

public class RiftShipSavedData extends SavedData {
    private static final String NAME = "qitbcommand_rift_ships";
    private final List<BlockPos> ships = new ArrayList<>();

    public static RiftShipSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(RiftShipSavedData::new, RiftShipSavedData::load, null),
                NAME
        );
    }

    public int countWithin(BlockPos pos, double radius) {
        double r2 = radius * radius;
        int n = 0;
        for (BlockPos s : ships) {
            if (s.distSqr(pos) <= r2) n++;
        }
        return n;
    }

    public boolean canPlaceAt(BlockPos pos, double minSpacing, double biomeRadius, int maxPerBiome) {
        double minSq = minSpacing * minSpacing;
        for (BlockPos s : ships) {
            if (s.distSqr(pos) < minSq) return false;
        }
        return countWithin(pos, biomeRadius) < maxPerBiome;
    }

    public void recordShip(BlockPos pos) {
        for (BlockPos existing : ships) {
            if (existing.distSqr(pos) < 16.0D * 16.0D) return;
        }
        ships.add(pos.immutable());
        this.setDirty();
    }

    public BlockPos findNearest(BlockPos origin, double maxDist) {
        BlockPos best = null;
        double bestSq = maxDist * maxDist;
        for (BlockPos s : ships) {
            double d2 = origin.distSqr(s);
            if (d2 <= bestSq) {
                bestSq = d2;
                best = s;
            }
        }
        return best;
    }

    public static RiftShipSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        RiftShipSavedData data = new RiftShipSavedData();
        ListTag list = tag.getList("ships", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            data.ships.add(new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos p : ships) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", p.getX());
            c.putInt("y", p.getY());
            c.putInt("z", p.getZ());
            list.add(c);
        }
        tag.put("ships", list);
        return tag;
    }
}
