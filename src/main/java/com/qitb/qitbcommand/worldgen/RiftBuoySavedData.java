package com.qitb.qitbcommand.worldgen;

import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public class RiftBuoySavedData extends SavedData {

    private static final String DATA_NAME = "qitbcommand_active_buoys";
    public static final double BASE_LINK_RANGE = 48.0D;
    public static final double BOOSTED_LINK_RANGE = 72.0D;
    private static final int RELAY_SCAN_RADIUS = 12;

    public static final class BuoyChannelData {
        @Nullable
        private final UUID owner;
        private final boolean isPublic;

        public BuoyChannelData(@Nullable UUID owner, boolean isPublic) {
            this.owner = owner;
            this.isPublic = isPublic;
        }

        @Nullable
        public UUID owner() {
            return owner;
        }

        public boolean isPublic() {
            return isPublic;
        }
    }

    private final Set<BlockPos> activeBuoys = new HashSet<>();
    private final Map<BlockPos, BuoyChannelData> channelData = new HashMap<>();

    public static RiftBuoySavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(RiftBuoySavedData::new, RiftBuoySavedData::load, null),
                DATA_NAME
        );
    }

    public static RiftBuoySavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        RiftBuoySavedData data = new RiftBuoySavedData();
        ListTag list = tag.getList("buoys", Tag.TAG_LONG);
        for (int i = 0; i < list.size(); i++) {
            data.activeBuoys.add(BlockPos.of(((LongTag) list.get(i)).getAsLong()));
        }
        if (tag.contains("buoy_channels", Tag.TAG_LIST)) {
            ListTag metaList = tag.getList("buoy_channels", Tag.TAG_COMPOUND);
            for (int i = 0; i < metaList.size(); i++) {
                CompoundTag entry = metaList.getCompound(i);
                if (!entry.contains("pos", Tag.TAG_LONG)) {
                    continue;
                }
                BlockPos pos = BlockPos.of(entry.getLong("pos"));
                if (!data.activeBuoys.contains(pos)) {
                    continue;
                }
                UUID owner = entry.hasUUID("owner") ? entry.getUUID("owner") : null;
                boolean isPublic = !entry.contains("public") || entry.getBoolean("public");
                data.channelData.put(pos, new BuoyChannelData(owner, isPublic));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos pos : activeBuoys) {
            list.add(LongTag.valueOf(pos.asLong()));
        }
        tag.put("buoys", list);

        ListTag metaList = new ListTag();
        for (Map.Entry<BlockPos, BuoyChannelData> entry : channelData.entrySet()) {
            BlockPos pos = entry.getKey();
            if (!activeBuoys.contains(pos)) {
                continue;
            }
            BuoyChannelData channel = entry.getValue();
            if (channel.owner() == null && channel.isPublic()) {
                continue;
            }
            CompoundTag entryTag = new CompoundTag();
            entryTag.putLong("pos", pos.asLong());
            if (channel.owner() != null) {
                entryTag.putUUID("owner", channel.owner());
            }
            entryTag.putBoolean("public", channel.isPublic());
            metaList.add(entryTag);
        }
        if (!metaList.isEmpty()) {
            tag.put("buoy_channels", metaList);
        }
        return tag;
    }

    public void add(BlockPos pos) {
        BlockPos immutable = pos.immutable();
        if (activeBuoys.add(immutable)) {
            channelData.putIfAbsent(immutable, new BuoyChannelData(null, true));
            setDirty();
        }
    }

    public void add(BlockPos pos, @Nullable UUID owner, boolean isPublic) {
        BlockPos immutable = pos.immutable();
        boolean added = activeBuoys.add(immutable);
        BuoyChannelData existing = channelData.get(immutable);
        if (existing == null || !Objects.equals(existing.owner(), owner) || existing.isPublic() != isPublic) {
            channelData.put(immutable, new BuoyChannelData(owner, isPublic));
            setDirty();
        } else if (added) {
            setDirty();
        }
    }

    public void remove(BlockPos pos) {
        boolean removed = activeBuoys.remove(pos);
        boolean removedMeta = channelData.remove(pos) != null;
        if (removed || removedMeta) {
            setDirty();
        }
    }

    @Nullable
    public UUID getOwner(BlockPos pos) {
        BuoyChannelData entry = channelData.get(pos);
        return entry != null ? entry.owner() : null;
    }

    public boolean isPublic(BlockPos pos) {
        BuoyChannelData entry = channelData.get(pos);
        return entry == null || entry.isPublic();
    }

    public boolean canModifyChannel(BlockPos pos, @Nullable UUID playerUuid) {
        if (playerUuid == null) {
            return false;
        }
        UUID owner = getOwner(pos);
        return owner == null || owner.equals(playerUuid);
    }

    public boolean canAccess(BlockPos pos, @Nullable UUID viewerUuid) {
        if (isPublic(pos)) {
            return true;
        }
        UUID owner = getOwner(pos);
        if (owner == null) {
            return true;
        }
        return viewerUuid != null && owner.equals(viewerUuid);
    }

    public boolean setChannel(BlockPos pos, UUID actorUuid, boolean isPublic) {
        if (!activeBuoys.contains(pos)) {
            return false;
        }
        UUID currentOwner = getOwner(pos);
        if (currentOwner != null && !currentOwner.equals(actorUuid)) {
            return false;
        }
        UUID newOwner = currentOwner != null ? currentOwner : actorUuid;
        channelData.put(pos.immutable(), new BuoyChannelData(newOwner, isPublic));
        setDirty();
        return true;
    }

    public boolean toggleChannel(BlockPos pos, UUID actorUuid) {
        return setChannel(pos, actorUuid, !isPublic(pos));
    }

    public Set<BlockPos> getAll() {
        return Collections.unmodifiableSet(activeBuoys);
    }

    public static boolean hasRelayAmplifier(ServerLevel level, BlockPos center) {
        if (!level.isLoaded(center)) {
            return false;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -RELAY_SCAN_RADIUS; dx <= RELAY_SCAN_RADIUS; dx += 2) {
            for (int dy = -6; dy <= 6; dy += 2) {
                for (int dz = -RELAY_SCAN_RADIUS; dz <= RELAY_SCAN_RADIUS; dz += 2) {
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (level.getBlockState(cursor).is(ModBlocks.SUNKEN_RELAY.get())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static double effectiveLinkRange(ServerLevel level, BlockPos a, BlockPos b) {
        return (hasRelayAmplifier(level, a) || hasRelayAmplifier(level, b))
                ? BOOSTED_LINK_RANGE
                : BASE_LINK_RANGE;
    }

    public static List<BlockPos> getLinkedBuoys(ServerLevel level, BlockPos origin) {
        return getLinkedBuoysInternal(level, origin, null, false);
    }

    public static List<BlockPos> getLinkedBuoys(ServerLevel level, BlockPos origin, @Nullable UUID viewer) {
        return getLinkedBuoysInternal(level, origin, viewer, true);
    }

    private static List<BlockPos> getLinkedBuoysInternal(
            ServerLevel level,
            BlockPos origin,
            @Nullable UUID viewer,
            boolean filterByViewer
    ) {
        RiftBuoySavedData data = get(level);
        if (filterByViewer && !data.canAccess(origin, viewer)) {
            return List.of();
        }
        List<BlockPos> linked = new ArrayList<>();
        for (BlockPos candidate : data.activeBuoys) {
            if (candidate.equals(origin)) {
                continue;
            }
            if (filterByViewer && !data.canAccess(candidate, viewer)) {
                continue;
            }
            double maxRange = effectiveLinkRange(level, origin, candidate);
            if (candidate.distSqr(origin) <= maxRange * maxRange) {
                linked.add(candidate);
            }
        }
        linked.sort(Comparator.comparingLong(BlockPos::asLong));
        return linked;
    }

    public record BuoyEdge(int fromIndex, int toIndex) {}

    public record BuoyNetworkSnapshot(List<BlockPos> nodes, List<BuoyEdge> edges, Map<BlockPos, Integer> hopDistances) {}

    /**
     * Traverses the entire connected buoy graph via BFS so chains like A-B-C-D
     * expose D directly from A along with hop distance and every link edge.
     */
    public static BuoyNetworkSnapshot getConnectedNetwork(ServerLevel level, BlockPos origin) {
        return getConnectedNetworkInternal(level, origin, null, false);
    }

    public static BuoyNetworkSnapshot getConnectedNetwork(ServerLevel level, BlockPos origin, @Nullable UUID viewer) {
        return getConnectedNetworkInternal(level, origin, viewer, true);
    }

    private static BuoyNetworkSnapshot getConnectedNetworkInternal(
            ServerLevel level,
            BlockPos origin,
            @Nullable UUID viewer,
            boolean filterByViewer
    ) {
        RiftBuoySavedData data = get(level);
        BlockPos start = origin.immutable();
        if (filterByViewer && !data.canAccess(start, viewer)) {
            return new BuoyNetworkSnapshot(List.of(), List.of(), Map.of());
        }

        Set<BlockPos> universe = new HashSet<>();
        for (BlockPos candidate : data.activeBuoys) {
            if (!filterByViewer || data.canAccess(candidate, viewer)) {
                universe.add(candidate);
            }
        }
        universe.add(start);

        Map<BlockPos, Integer> hopDistances = new HashMap<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        hopDistances.put(start, 0);
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            int nextHop = hopDistances.get(current) + 1;
            for (BlockPos candidate : universe) {
                if (hopDistances.containsKey(candidate)) {
                    continue;
                }
                double maxRange = effectiveLinkRange(level, current, candidate);
                if (candidate.distSqr(current) <= maxRange * maxRange) {
                    hopDistances.put(candidate, nextHop);
                    queue.add(candidate);
                }
            }
        }

        List<BlockPos> nodes = new ArrayList<>(hopDistances.keySet());
        nodes.sort(Comparator.comparingInt((BlockPos p) -> hopDistances.getOrDefault(p, Integer.MAX_VALUE))
                .thenComparingLong(BlockPos::asLong));

        List<BuoyEdge> edges = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            BlockPos a = nodes.get(i);
            for (int j = i + 1; j < nodes.size(); j++) {
                BlockPos b = nodes.get(j);
                double maxRange = effectiveLinkRange(level, a, b);
                if (a.distSqr(b) <= maxRange * maxRange) {
                    edges.add(new BuoyEdge(i, j));
                }
            }
        }
        return new BuoyNetworkSnapshot(nodes, edges, hopDistances);
    }
}
