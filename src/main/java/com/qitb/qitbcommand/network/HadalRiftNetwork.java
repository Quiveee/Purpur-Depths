package com.qitb.qitbcommand.network;

import com.qitb.qitbcommand.HadalRiftArmorItem;
import com.qitb.qitbcommand.QitBCommandMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HadalRiftNetwork {
    private static final Map<UUID, Long> BLINK_COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    private static final long BLINK_COOLDOWN_TICKS = 120L; // 6s
    private static final double BLINK_DISTANCE = 6.0D;

    public record BlinkPayload() implements CustomPacketPayload {
        public static final Type<BlinkPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_blink"));
        public static final StreamCodec<ByteBuf, BlinkPayload> STREAM_CODEC =
                StreamCodec.unit(new BlinkPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
                BlinkPayload.TYPE,
                BlinkPayload.STREAM_CODEC,
                HadalRiftNetwork::handleBlink
        );
    }

    private static void handleBlink(BlinkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!HadalRiftArmorItem.hasFullSet(player)) return;

            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            long readyAt = BLINK_COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L);
            if (now < readyAt) return;

            Vec3 start = player.position();
            Vec3 look = player.getLookAngle().normalize();
            Vec3 dest = start;

            for (double d = 0.5D; d <= BLINK_DISTANCE; d += 0.5D) {
                Vec3 probe = start.add(look.scale(d));
                var box = player.getBoundingBox().move(probe.subtract(start));
                if (level.noCollision(player, box)) {
                    dest = probe;
                } else {
                    break;
                }
            }

            if (dest.distanceToSqr(start) < 0.25D) return;

            spawnBlinkParticles(level, start.add(0, 1.0, 0));
            player.teleportTo(dest.x, dest.y, dest.z);
            player.fallDistance = 0.0F;
            spawnBlinkParticles(level, dest.add(0, 1.0, 0));
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 0.85F);
            BLINK_COOLDOWN_UNTIL.put(player.getUUID(), now + BLINK_COOLDOWN_TICKS);
        });
    }

    private static void spawnBlinkParticles(ServerLevel level, Vec3 center) {
        level.sendParticles(ParticleTypes.PORTAL, center.x, center.y, center.z, 24, 0.35, 0.65, 0.35, 0.15);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 10, 0.25, 0.5, 0.25, 0.08);
        level.sendParticles(ParticleTypes.SQUID_INK, center.x, center.y, center.z, 6, 0.25, 0.4, 0.25, 0.02);
    }

    private HadalRiftNetwork() {}
}
