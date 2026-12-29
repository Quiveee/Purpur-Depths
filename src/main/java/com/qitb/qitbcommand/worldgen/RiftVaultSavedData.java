package com.qitb.qitbcommand.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RiftVaultSavedData extends SavedData {
    private static final String NAME = "qitbcommand_rift_vaults";
    public static final double MIN_SEPARATION_SQ = 960.0D * 960.0D;

    private final List<BlockPos> vaults = new ArrayList<>();

    public static RiftVaultSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(RiftVaultSavedData::new, RiftVaultSavedData::load, null),
                NAME
        );
    }

    public boolean canPlaceAt(BlockPos pos) {
        for (BlockPos existing : vaults) {
            if (existing.distSqr(pos) < MIN_SEPARATION_SQ) {
                return false;
            }
        }
        return true;
    }

    public void recordVault(BlockPos pos) {
        vaults.add(pos.immutable());
        this.setDirty();
    }

    public List<BlockPos> getVaults() {
        return Collections.unmodifiableList(vaults);
    }

    public BlockPos findNearest(BlockPos origin, double maxDist) {
        BlockPos best = null;
        double bestSq = maxDist * maxDist;
        for (BlockPos v : vaults) {
            double d2 = origin.distSqr(v);
            if (d2 <= bestSq) {
                bestSq = d2;
                best = v;
            }
        }
        return best;
    }

    public static RiftVaultSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        RiftVaultSavedData data = new RiftVaultSavedData();
        ListTag list = tag.getList("vaults", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            data.vaults.add(new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos p : vaults) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", p.getX());
            c.putInt("y", p.getY());
            c.putInt("z", p.getZ());
            list.add(c);
        }
        tag.put("vaults", list);
        return tag;
    }
}
