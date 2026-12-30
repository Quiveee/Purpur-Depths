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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class RiftBuoySavedData extends SavedData {

    private static final String DATA_NAME = "qitbcommand_active_buoys";
    public static final double BASE_LINK_RANGE = 48.0D;
    public static final double BOOSTED_LINK_RANGE = 72.0D;
    private static final int RELAY_SCAN_RADIUS = 12;

    private final Set<BlockPos> activeBuoys = new HashSet<>();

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
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos pos : activeBuoys) {
            list.add(LongTag.valueOf(pos.asLong()));
        }
        tag.put("buoys", list);
        return tag;
    }

    public void add(BlockPos pos) {
        if (activeBuoys.add(pos.immutable())) {
            setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (activeBuoys.remove(pos)) {
            setDirty();
        }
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
        RiftBuoySavedData data = get(level);
        List<BlockPos> linked = new ArrayList<>();
        for (BlockPos candidate : data.activeBuoys) {
            if (candidate.equals(origin)) {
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
        RiftBuoySavedData data = get(level);
        Set<BlockPos> universe = new HashSet<>(data.activeBuoys);
        universe.add(origin.immutable());

        Map<BlockPos, Integer> hopDistances = new HashMap<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = origin.immutable();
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
