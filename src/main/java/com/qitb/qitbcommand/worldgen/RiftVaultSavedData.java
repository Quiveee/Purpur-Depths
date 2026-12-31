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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RiftVaultSavedData extends SavedData {
    private static final String NAME = "qitbcommand_rift_vaults";
    public static final double MIN_SEPARATION_SQ = 960.0D * 960.0D;

    public static final class VaultEntry {
        private final BlockPos center;
        private boolean unlocked;
        private final Set<UUID> revealedPlayers = new HashSet<>();
        private final Set<UUID> claimedVaultPlayers = new HashSet<>();
        private final Set<UUID> claimedBossPlayers = new HashSet<>();

        public VaultEntry(BlockPos center, boolean unlocked) {
            this.center = center.immutable();
            this.unlocked = unlocked;
        }

        public BlockPos center() { return center; }
        public boolean isUnlocked() { return unlocked; }
        public void setUnlocked(boolean unlocked) { this.unlocked = unlocked; }
        public Set<UUID> revealedPlayers() { return revealedPlayers; }
        public Set<UUID> claimedVaultPlayers() { return claimedVaultPlayers; }
        public Set<UUID> claimedBossPlayers() { return claimedBossPlayers; }
    }

    private final List<VaultEntry> vaults = new ArrayList<>();

    public static RiftVaultSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(RiftVaultSavedData::new, RiftVaultSavedData::load, null),
                NAME
        );
    }

    public boolean canPlaceAt(BlockPos pos) {
        for (VaultEntry existing : vaults) {
            if (existing.center.distSqr(pos) < MIN_SEPARATION_SQ) {
                return false;
            }
        }
        return true;
    }

    public void recordVault(BlockPos pos) {
        vaults.add(new VaultEntry(pos, false));
        this.setDirty();
    }

    public List<VaultEntry> getVaultEntries() {
        return Collections.unmodifiableList(vaults);
    }

    public List<BlockPos> getVaults() {
        List<BlockPos> posList = new ArrayList<>();
        for (VaultEntry v : vaults) {
            posList.add(v.center);
        }
        return Collections.unmodifiableList(posList);
    }

    public VaultEntry findNearestEntry(BlockPos origin, double maxDist) {
        VaultEntry best = null;
        double bestSq = maxDist * maxDist;
        for (VaultEntry v : vaults) {
            double d2 = origin.distSqr(v.center);
            if (d2 <= bestSq) {
                bestSq = d2;
                best = v;
            }
        }
        return best;
    }

    public BlockPos findNearest(BlockPos origin, double maxDist) {
        VaultEntry best = findNearestEntry(origin, maxDist);
        return best != null ? best.center : null;
    }

    public static RiftVaultSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        RiftVaultSavedData data = new RiftVaultSavedData();
        ListTag list = tag.getList("vaults", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            BlockPos pos = new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z"));
            boolean unlocked = c.contains("unlocked") && c.getBoolean("unlocked");
            VaultEntry entry = new VaultEntry(pos, unlocked);
            if (c.contains("revealed", Tag.TAG_LIST)) {
                ListTag revList = c.getList("revealed", Tag.TAG_COMPOUND);
                for (int j = 0; j < revList.size(); j++) {
                    CompoundTag rt = revList.getCompound(j);
                    if (rt.hasUUID("id")) {
                        entry.revealedPlayers.add(rt.getUUID("id"));
                    }
                }
            }
            if (c.contains("claimed_vault", Tag.TAG_LIST)) {
                ListTag cvList = c.getList("claimed_vault", Tag.TAG_COMPOUND);
                for (int j = 0; j < cvList.size(); j++) {
                    CompoundTag rt = cvList.getCompound(j);
                    if (rt.hasUUID("id")) {
                        entry.claimedVaultPlayers.add(rt.getUUID("id"));
                    }
                }
            }
            if (c.contains("claimed_boss", Tag.TAG_LIST)) {
                ListTag cbList = c.getList("claimed_boss", Tag.TAG_COMPOUND);
                for (int j = 0; j < cbList.size(); j++) {
                    CompoundTag rt = cbList.getCompound(j);
                    if (rt.hasUUID("id")) {
                        entry.claimedBossPlayers.add(rt.getUUID("id"));
                    }
                }
            }
            data.vaults.add(entry);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (VaultEntry v : vaults) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", v.center.getX());
            c.putInt("y", v.center.getY());
            c.putInt("z", v.center.getZ());
            c.putBoolean("unlocked", v.unlocked);
            if (!v.revealedPlayers.isEmpty()) {
                ListTag revList = new ListTag();
                for (UUID uuid : v.revealedPlayers) {
                    CompoundTag rt = new CompoundTag();
                    rt.putUUID("id", uuid);
                    revList.add(rt);
                }
                c.put("revealed", revList);
            }
            if (!v.claimedVaultPlayers.isEmpty()) {
                ListTag cvList = new ListTag();
                for (UUID uuid : v.claimedVaultPlayers) {
                    CompoundTag rt = new CompoundTag();
                    rt.putUUID("id", uuid);
                    cvList.add(rt);
                }
                c.put("claimed_vault", cvList);
            }
            if (!v.claimedBossPlayers.isEmpty()) {
                ListTag cbList = new ListTag();
                for (UUID uuid : v.claimedBossPlayers) {
                    CompoundTag rt = new CompoundTag();
                    rt.putUUID("id", uuid);
                    cbList.add(rt);
                }
                c.put("claimed_boss", cbList);
            }
            list.add(c);
        }
        tag.put("vaults", list);
        return tag;
    }
}
