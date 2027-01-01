package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.RiftMiasmaPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative depth pressure ("Rift Miasma"). The gauge (0..100) lives in the player's
 * persistent data: it survives a relog and is dropped on respawn.
 */
public final class RiftMiasmaEvents {
    public static final int LOW_THRESHOLD = 25;
    public static final int MID_THRESHOLD = 50;
    public static final int HIGH_THRESHOLD = 80;

    private static final String GAUGE_KEY = QitBCommandMod.MODID + ":rift_miasma";
    private static final String IMMUNITY_KEY = QitBCommandMod.MODID + ":rift_miasma_immunity";

    /** Logic runs once per step; all "per step" rates below are therefore per second. */
    private static final int STEP_TICKS = 20;
    private static final int SHALLOW_Y = 40;
    private static final int DEEP_Y = 20;
    private static final float SHALLOW_GAIN = 0.4F;
    private static final float DEEP_GAIN = 0.8F;
    private static final float HADAL_GAIN_MULTIPLIER = 0.35F;
    private static final float DECAY = 2.0F;
    private static final float VENT_DECAY = 1.0F;
    private static final float FLASK_DECAY = 10.0F;
    private static final int FLASK_IMMUNITY_TICKS = 2400;

    private static final int MID_WARNING_TICKS = 300;
    private static final int HIGH_WARNING_TICKS = 200;
    private static final int DAMAGE_INTERVAL_TICKS = 80;
    private static final int DARKNESS_INTERVAL_TICKS = 160;

    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));
    private static final ResourceKey<DamageType> RIFT_PRESSURE =
            ResourceKey.create(Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_pressure"));

    private static final Map<UUID, RiftMiasmaPayload> LAST_SENT = new HashMap<>();

    public static void grantFlaskImmunity(ServerPlayer player) {
        player.getPersistentData().putInt(IMMUNITY_KEY, FLASK_IMMUNITY_TICKS);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.tickCount % STEP_TICKS != 0
                || !player.isAlive()) {
            return;
        }
        CompoundTag data = player.getPersistentData();
        if (!ModConfig.riftMiasmaEnabled.get() || player.isCreative() || player.isSpectator()) {
            data.remove(GAUGE_KEY);
            data.remove(IMMUNITY_KEY);
            sync(player, 0.0F, false);
            return;
        }

        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        float previous = data.getFloat(GAUGE_KEY);
        int immunity = data.getInt(IMMUNITY_KEY);
        boolean immune = immunity > 0;
        if (immune) {
            data.putInt(IMMUNITY_KEY, Math.max(0, immunity - STEP_TICKS));
        }

        boolean atDepth = player.isUnderWater()
                && player.getY() < SHALLOW_Y
                && level.getBiome(pos).is(DESOLATE_RIFTS);
        // The block scans only run when they can change the outcome.
        boolean pylon = atDepth && !immune && TrenchPylonEvents.isInAura(level, player);
        boolean vent = atDepth && !immune && !pylon && isNearVent(level, pos);
        boolean exposed = atDepth && !immune && !pylon && !vent;

        float change;
        if (immune) {
            change = -FLASK_DECAY;
        } else if (exposed) {
            change = player.getY() < DEEP_Y ? DEEP_GAIN : SHALLOW_GAIN;
            if (HadalRiftArmorItem.hasFullSet(player)) {
                change *= HADAL_GAIN_MULTIPLIER;
            }
        } else {
            change = vent ? -VENT_DECAY : -DECAY;
        }
        float gauge = Mth.clamp(previous + change, 0.0F, 100.0F);
        data.putFloat(GAUGE_KEY, gauge);
        sync(player, gauge, immune || pylon || vent);

        // Penalties stop as soon as the player surfaces, shelters or drinks; the gauge then drains.
        if (exposed) {
            applyPenalties(player, previous, gauge);
        }
    }

    private static void applyPenalties(ServerPlayer player, float previous, float gauge) {
        if (gauge < MID_THRESHOLD) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, true, false, true));

        boolean high = gauge >= HIGH_THRESHOLD;
        int threshold = high ? HIGH_THRESHOLD : MID_THRESHOLD;
        int interval = high ? HIGH_WARNING_TICKS : MID_WARNING_TICKS;
        if (previous < threshold || player.tickCount % interval == 0) {
            player.displayClientMessage(Component.translatable(high
                            ? "message.qitbcommand.rift_miasma.high"
                            : "message.qitbcommand.rift_miasma.mid")
                    .withStyle(high ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE), true);
        }
        if (!high) {
            return;
        }
        if (player.tickCount % DARKNESS_INTERVAL_TICKS == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, true, false, true));
        }
        if (player.tickCount % DAMAGE_INTERVAL_TICKS == 0) {
            player.hurt(new DamageSource(player.level().registryAccess()
                    .registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(RIFT_PRESSURE)), 1.0F);
        }
    }

    private static boolean isNearVent(ServerLevel level, BlockPos center) {
        return BlockPos.betweenClosedStream(center.offset(-4, -12, -4), center.offset(4, 2, 4))
                .anyMatch(pos -> {
                    if (!level.isLoaded(pos)) {
                        return false;
                    }
                    BlockState state = level.getBlockState(pos);
                    return state.is(ModBlocks.OXYGEN_GEYSER.get()) || state.is(ModBlocks.HYDRO_VENT.get());
                });
    }

    private static void sync(ServerPlayer player, float gauge, boolean shielded) {
        RiftMiasmaPayload payload = new RiftMiasmaPayload(Mth.ceil(gauge), shielded && gauge > 0.0F);
        if (!payload.equals(LAST_SENT.put(player.getUUID(), payload))) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        LAST_SENT.clear();
    }

    private RiftMiasmaEvents() {}
}
