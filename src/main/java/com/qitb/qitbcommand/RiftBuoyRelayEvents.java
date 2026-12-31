package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.OpenBuoyNetworkPayload;
import com.qitb.qitbcommand.worldgen.RiftBuoySavedData;
import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class RiftBuoyRelayEvents {

    private static final double AIR_RADIUS = 14.0D;
    private static final double REPEL_RADIUS = 12.0D;
    private static final long WARP_COOLDOWN_TICKS = 120L;
    private static final int MAP_GRID = 32;
    private static final Map<UUID, Long> LAST_WARP_TICK = new HashMap<>();
    private static final ResourceLocation PIRANHA_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_piranha");

    private RiftBuoyRelayEvents() {}

    @SubscribeEvent
    public static void onBuoyPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel sl
                && event.getPlacedBlock().is(ModBlocks.RIFT_BUOY.get())) {
            RiftBuoySavedData.get(sl).add(event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBuoyBroken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel sl
                && event.getState().is(ModBlocks.RIFT_BUOY.get())) {
            RiftBuoySavedData.get(sl).remove(event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBuoyRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel sl)) {
            return;
        }
        BlockPos pos = event.getPos();
        if (!sl.getBlockState(pos).is(ModBlocks.RIFT_BUOY.get())) {
            return;
        }
        if (!event.getItemStack().isEmpty()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        RiftBuoySavedData.get(sl).add(pos);
        if (event.getEntity() instanceof ServerPlayer sp) {
            openNetworkGui(sl, sp, pos.immutable());
        }
    }

    private static void openNetworkGui(ServerLevel sl, ServerPlayer sp, BlockPos origin) {
        RiftBuoySavedData.BuoyNetworkSnapshot snap = RiftBuoySavedData.getConnectedNetwork(sl, origin);
        List<BlockPos> nodes = snap.nodes();

        int minX = origin.getX() - 48;
        int maxX = origin.getX() + 48;
        int minZ = origin.getZ() - 48;
        int maxZ = origin.getZ() + 48;
        for (BlockPos p : nodes) {
            minX = Math.min(minX, p.getX() - 32);
            maxX = Math.max(maxX, p.getX() + 32);
            minZ = Math.min(minZ, p.getZ() - 32);
            maxZ = Math.max(maxZ, p.getZ() + 32);
        }

        int[] colors = sampleMapColors(sl, minX, minZ, maxX, maxZ, MAP_GRID);
        int[] hops = new int[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            hops[i] = snap.hopDistances().getOrDefault(nodes.get(i), 0);
        }
        int[] edgeFrom = new int[snap.edges().size()];
        int[] edgeTo = new int[snap.edges().size()];
        for (int i = 0; i < snap.edges().size(); i++) {
            edgeFrom[i] = snap.edges().get(i).fromIndex();
            edgeTo[i] = snap.edges().get(i).toIndex();
        }

        long now = sl.getGameTime();
        long last = LAST_WARP_TICK.getOrDefault(sp.getUUID(), -WARP_COOLDOWN_TICKS);
        int cdSeconds = (now - last < WARP_COOLDOWN_TICKS)
                ? (int) Math.max(1L, (WARP_COOLDOWN_TICKS - (now - last) + 19L) / 20L)
                : 0;

        PacketDistributor.sendToPlayer(sp, new OpenBuoyNetworkPayload(
                origin, minX, minZ, maxX, maxZ, MAP_GRID,
                colors, nodes, hops, edgeFrom, edgeTo, cdSeconds,
                        (int) Math.max(0L, WARP_COOLDOWN_TICKS - Math.max(0L, sl.getGameTime() - LAST_WARP_TICK.getOrDefault(sp.getUUID(), -WARP_COOLDOWN_TICKS)))));
    }

    private static int[] sampleMapColors(ServerLevel sl, int minX, int minZ, int maxX, int maxZ, int grid) {
        int[] colors = new int[grid * grid];
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        double spanX = Math.max(1.0D, maxX - minX);
        double spanZ = Math.max(1.0D, maxZ - minZ);
        for (int gz = 0; gz < grid; gz++) {
            int wz = minZ + (int) Math.round(((gz + 0.5D) / grid) * spanZ);
            for (int gx = 0; gx < grid; gx++) {
                int wx = minX + (int) Math.round(((gx + 0.5D) / grid) * spanX);
                sample.set(wx, sl.getSeaLevel(), wz);
                if (!sl.isLoaded(sample)) {
                    colors[gz * grid + gx] = 0x1A1533;
                    continue;
                }
                int topY = sl.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                sample.set(wx, Math.max(sl.getMinBuildHeight(), topY), wz);
                BlockState state = sl.getBlockState(sample);
                MapColor mc = state.getMapColor(sl, sample);
                colors[gz * grid + gx] = (mc != null && mc.col != 0) ? mc.col : 0x203562;
            }
        }
        return colors;
    }

    public static void handleWarpRequest(ServerPlayer sp, BlockPos origin, BlockPos destination) {
        ServerLevel sl = sp.serverLevel();
        if (origin.equals(destination)) {
            return;
        }
        long now = sl.getGameTime();
        long last = LAST_WARP_TICK.getOrDefault(sp.getUUID(), -WARP_COOLDOWN_TICKS);
        if (now - last < WARP_COOLDOWN_TICKS) {
            return;
        }
        RiftBuoySavedData.BuoyNetworkSnapshot snap = RiftBuoySavedData.getConnectedNetwork(sl, origin);
        if (!snap.hopDistances().containsKey(destination)) {
            sp.displayClientMessage(Component.literal("§c✦ Target buoy is not connected to this network"), true);
            return;
        }

        LAST_WARP_TICK.put(sp.getUUID(), now);
        sl.sendParticles(ParticleTypes.PORTAL,
                sp.getX(), sp.getY() + 1.0D, sp.getZ(), 24, 0.35D, 0.65D, 0.35D, 0.15D);
        sl.playSound(null, origin, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.9F, 1.15F);
        sp.teleportTo(sl, destination.getX() + 0.5D, destination.getY() + 1.1D, destination.getZ() + 0.5D,
                sp.getYRot(), sp.getXRot());
        sp.setAirSupply(sp.getMaxAirSupply());
        sl.sendParticles(ParticleTypes.END_ROD,
                destination.getX() + 0.5D, destination.getY() + 1.2D, destination.getZ() + 0.5D,
                24, 0.4D, 0.65D, 0.4D, 0.05D);
        sl.playSound(null, destination, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 0.95F, 1.25F);
        int hops = snap.hopDistances().getOrDefault(destination, 1);
        int dist = (int) Math.round(Math.sqrt(destination.distSqr(origin)));
        sp.displayClientMessage(
                Component.literal("§b✦ Relayed " + dist + "m (" + hops + " hop" + (hops == 1 ? "" : "s") + ")"), true);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            RiftVaultSavedData riftVaultSavedData = RiftVaultSavedData.get(level);
            for (RiftVaultSavedData.VaultEntry entry : riftVaultSavedData.getVaultEntries()) {
                if (!entry.isUnlocked()) {
                    continue;
                }
                BlockPos center = entry.center();
                if (!level.isLoaded(center)) {
                    continue;
                }
                AABB coreBox = new AABB(center).inflate(4.0D, 3.0D, 4.0D);
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, coreBox)) {
                    if (entry.revealedPlayers().add(player.getUUID())) {
                        riftVaultSavedData.setDirty();
                        level.playSound(null, center, SoundEvents.VAULT_ACTIVATE, SoundSource.BLOCKS, 0.95f, 1.15f);
                        level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f, 1.25f);
                        level.sendParticles(ParticleTypes.GLOW,
                                center.getX() + 0.5D, center.getY() + 0.5D, center.getZ() + 0.5D,
                                35, 1.8D, 1.2D, 1.8D, 0.05D);
                        level.sendParticles(ParticleTypes.END_ROD,
                                center.getX() + 0.5D, center.getY() + 0.5D, center.getZ() + 0.5D,
                                18, 1.2D, 0.8D, 1.2D, 0.03D);
                        player.displayClientMessage(
                                Component.literal("§d✦ Vault Core Unsealed"), true);
                    }
                }
            }

            RiftBuoySavedData data = RiftBuoySavedData.get(level);
            if (data.getAll().isEmpty()) {
                continue;
            }
            List<BlockPos> stale = null;
            for (BlockPos pos : new ArrayList<>(data.getAll())) {
                if (!level.isLoaded(pos)) {
                    continue;
                }
                if (!level.getBlockState(pos).is(ModBlocks.RIFT_BUOY.get())) {
                    if (stale == null) stale = new ArrayList<>();
                    stale.add(pos);
                    continue;
                }

                double cx = pos.getX() + 0.5D;
                double cy = pos.getY() + 0.75D;
                double cz = pos.getZ() + 0.5D;

                level.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 2, 0.35D, 0.55D, 0.35D, 0.01D);
                level.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.4D, cz, 1, 0.15D, 0.3D, 0.15D, 0.02D);

                List<BlockPos> linked = RiftBuoySavedData.getLinkedBuoys(level, pos);
                for (BlockPos other : linked) {
                    if (other.asLong() <= pos.asLong()) {
                        continue;
                    }
                    double ox = other.getX() + 0.5D;
                    double oy = other.getY() + 0.75D;
                    double oz = other.getZ() + 0.5D;
                    int steps = 10;
                    for (int s = 1; s < steps; s++) {
                        double t = s / (double) steps;
                        level.sendParticles(ParticleTypes.END_ROD,
                                cx + (ox - cx) * t,
                                cy + (oy - cy) * t,
                                cz + (oz - cz) * t,
                                1, 0.03D, 0.03D, 0.03D, 0.0D);
                    }
                }

                int airGain = linked.isEmpty() ? 18 : 36;
                AABB airBox = new AABB(pos).inflate(AIR_RADIUS);
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, airBox)) {
                    if (player.isUnderWater() && player.getAirSupply() < player.getMaxAirSupply()) {
                        player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + airGain));
                        level.sendParticles(ParticleTypes.BUBBLE,
                                player.getX(), player.getEyeY(), player.getZ(),
                                2, 0.25D, 0.2D, 0.25D, 0.03D);
                    }
                }

                AABB repelBox = new AABB(pos).inflate(REPEL_RADIUS);
                Vec3 centerVec = new Vec3(cx, cy, cz);
                for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, repelBox)) {
                    ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
                    if (!PIRANHA_ID.equals(id)) {
                        continue;
                    }
                    Vec3 diff = mob.position().subtract(centerVec);
                    double dist = diff.length();
                    if (dist < 0.01D || dist > REPEL_RADIUS) {
                        continue;
                    }
                    Vec3 push = diff.normalize().scale(0.32D);
                    mob.setDeltaMovement(mob.getDeltaMovement().add(push.x, push.y * 0.35D, push.z));
                    mob.hurtMarked = true;
                }
            }
            if (stale != null) {
                for (BlockPos p : stale) {
                    data.remove(p);
                }
            }
        }
    }
}
