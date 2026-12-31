package com.qitb.qitbcommand.network;

import com.mojang.authlib.GameProfile;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.RiftBuoyRelayEvents;
import com.qitb.qitbcommand.client.BuoyNetworkScreen;
import com.qitb.qitbcommand.worldgen.RiftBuoySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class BuoyRelayNetwork {

    private static final double CHANNEL_EDIT_MAX_DIST_SQR = 32.0D * 32.0D;

    private BuoyRelayNetwork() {}

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                OpenBuoyNetworkPayload.TYPE,
                OpenBuoyNetworkPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientOpenHelper.open(payload);
                    }
                })
        );
        registrar.playToClient(
                BuoyChannelSyncPayload.TYPE,
                BuoyChannelSyncPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) {
                        ClientOpenHelper.applyChannelSync(payload);
                    }
                })
        );
        registrar.playToServer(
                BuoyWarpPayload.TYPE,
                BuoyWarpPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer sp) {
                        handleClientAction(sp, payload);
                    }
                })
        );
    }

    private static void handleClientAction(ServerPlayer sp, BuoyWarpPayload payload) {
        ServerLevel level = sp.serverLevel();
        RiftBuoySavedData data = RiftBuoySavedData.get(level);
        UUID playerUuid = sp.getUUID();

        switch (payload.action()) {
            case WARP -> {
                if (!data.canAccess(payload.origin(), playerUuid)
                        || !data.canAccess(payload.destination(), playerUuid)) {
                    sp.displayClientMessage(Component.literal("§cThis buoy route is private to its owner."), true);
                    sendChannelSync(sp, payload.origin());
                    return;
                }
                RiftBuoySavedData.BuoyNetworkSnapshot snapshot =
                        RiftBuoySavedData.getConnectedNetwork(level, payload.origin(), playerUuid);
                if (!snapshot.nodes().contains(payload.destination())) {
                    sp.displayClientMessage(Component.literal("§cDestination is unreachable on accessible buoy channels."), true);
                    sendChannelSync(sp, payload.origin());
                    return;
                }
                RiftBuoyRelayEvents.handleWarpRequest(sp, payload.origin(), payload.destination());
            }
            case QUERY_CHANNEL -> sendChannelSync(sp, payload.origin());
            case SET_CHANNEL, TOGGLE_CHANNEL -> {
                if (sp.blockPosition().distSqr(payload.origin()) > CHANNEL_EDIT_MAX_DIST_SQR) {
                    sp.displayClientMessage(Component.literal("§cMove closer to the buoy to change its channel."), true);
                    sendChannelSync(sp, payload.origin());
                    return;
                }
                boolean updated = payload.action() == BuoyWarpPayload.Action.TOGGLE_CHANNEL
                        ? data.toggleChannel(payload.origin(), playerUuid)
                        : data.setChannel(payload.origin(), playerUuid, payload.publicChannel());
                if (!updated) {
                    sp.displayClientMessage(Component.literal("§cOnly the buoy owner can change its channel."), true);
                } else {
                    boolean nowPublic = data.isPublic(payload.origin());
                    sp.displayClientMessage(Component.literal(
                            nowPublic
                                    ? "§aBuoy channel set to Public (Shared route)."
                                    : "§dBuoy channel set to Private (Owner only)."
                    ), true);
                }
                sendChannelSync(sp, payload.origin());
            }
        }
    }

    public static void sendChannelSync(ServerPlayer sp, BlockPos origin) {
        ServerLevel level = sp.serverLevel();
        RiftBuoySavedData data = RiftBuoySavedData.get(level);
        UUID viewerUuid = sp.getUUID();
        UUID ownerUuid = data.getOwner(origin);
        boolean originPublic = data.isPublic(origin);
        boolean canEditOrigin = data.canModifyChannel(origin, viewerUuid);
        boolean originOwnedBySelf = ownerUuid != null && ownerUuid.equals(viewerUuid);
        boolean originHasOwner = ownerUuid != null;
        String ownerName = resolveOwnerName(sp.getServer(), ownerUuid);

        RiftBuoySavedData.BuoyNetworkSnapshot snapshot =
                RiftBuoySavedData.getConnectedNetwork(level, origin, viewerUuid);
        List<BlockPos> accessibleNodes = new ArrayList<>(snapshot.nodes());
        List<BlockPos> privateNodes = new ArrayList<>();
        for (BlockPos node : accessibleNodes) {
            if (!data.isPublic(node)) {
                privateNodes.add(node);
            }
        }

        PacketDistributor.sendToPlayer(sp, new BuoyChannelSyncPayload(
                origin.immutable(),
                originPublic,
                canEditOrigin,
                originOwnedBySelf,
                originHasOwner,
                ownerName,
                accessibleNodes,
                privateNodes
        ));
    }

    private static String resolveOwnerName(@Nullable MinecraftServer server, @Nullable UUID ownerUuid) {
        if (ownerUuid == null) {
            return "";
        }
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(ownerUuid);
            if (online != null) {
                return online.getName().getString();
            }
            if (server.getProfileCache() != null) {
                Optional<GameProfile> profile = server.getProfileCache().get(ownerUuid);
                if (profile.isPresent() && profile.get().getName() != null) {
                    return profile.get().getName();
                }
            }
        }
        return "Player";
    }

    public record BuoyChannelSyncPayload(
            BlockPos origin,
            boolean originPublic,
            boolean canEditOrigin,
            boolean originOwnedBySelf,
            boolean originHasOwner,
            String originOwnerName,
            List<BlockPos> accessibleNodes,
            List<BlockPos> privateNodes
    ) implements CustomPacketPayload {

        public static final Type<BuoyChannelSyncPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "buoy_channel_sync"));

        public static final StreamCodec<RegistryFriendlyByteBuf, BuoyChannelSyncPayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeBlockPos(p.origin);
                    buf.writeBoolean(p.originPublic);
                    buf.writeBoolean(p.canEditOrigin);
                    buf.writeBoolean(p.originOwnedBySelf);
                    buf.writeBoolean(p.originHasOwner);
                    buf.writeUtf(p.originOwnerName, 64);
                    buf.writeVarInt(p.accessibleNodes.size());
                    for (BlockPos pos : p.accessibleNodes) {
                        buf.writeBlockPos(pos);
                    }
                    buf.writeVarInt(p.privateNodes.size());
                    for (BlockPos pos : p.privateNodes) {
                        buf.writeBlockPos(pos);
                    }
                },
                buf -> {
                    BlockPos origin = buf.readBlockPos();
                    boolean originPublic = buf.readBoolean();
                    boolean canEditOrigin = buf.readBoolean();
                    boolean originOwnedBySelf = buf.readBoolean();
                    boolean originHasOwner = buf.readBoolean();
                    String originOwnerName = buf.readUtf(64);
                    int accCount = buf.readVarInt();
                    List<BlockPos> accessible = new ArrayList<>(accCount);
                    for (int i = 0; i < accCount; i++) {
                        accessible.add(buf.readBlockPos());
                    }
                    int privCount = buf.readVarInt();
                    List<BlockPos> priv = new ArrayList<>(privCount);
                    for (int i = 0; i < privCount; i++) {
                        priv.add(buf.readBlockPos());
                    }
                    return new BuoyChannelSyncPayload(
                            origin,
                            originPublic,
                            canEditOrigin,
                            originOwnedBySelf,
                            originHasOwner,
                            originOwnerName,
                            accessible,
                            priv
                    );
                }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final class ClientOpenHelper {
        private static void open(OpenBuoyNetworkPayload payload) {
            BuoyNetworkScreen.open(payload);
        }

        private static void applyChannelSync(BuoyChannelSyncPayload payload) {
            BuoyNetworkScreen.handleChannelSync(payload);
        }
    }
}
