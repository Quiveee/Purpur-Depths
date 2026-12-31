package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.RiftBuoySavedData;
import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.List;

public class RecallBeaconItem extends Item {
    public enum Variant {
        CAPITAL,
        PYLON,
        DEEP
    }

    private static final int PYLON_COOLDOWN_TICKS = 200;
    private static final int DEEP_COOLDOWN_TICKS = 400;

    private final Variant variant;

    public RecallBeaconItem(Properties properties) {
        this(properties, Variant.CAPITAL);
    }

    public RecallBeaconItem(Properties properties, Variant variant) {
        super(properties);
        this.variant = variant;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            switch (variant) {
                case CAPITAL -> CommandLogic.teleportToCapital(sp);
                case PYLON -> usePylonBeacon(sp);
                case DEEP -> useDeepRecall(sp);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void usePylonBeacon(ServerPlayer sp) {
        ServerLevel originLevel = sp.serverLevel();
        Target target = findPylonOrBuoy(sp, originLevel);
        if (target == null) {
            sp.displayClientMessage(Component.literal(
                    "§c✦ No active Trench Pylon or Bioluminescent Buoy found — activate one first!"), true);
            return;
        }

        BlockPos safe = findSafeSpot(target.level(), target.pos(), 48, 4);
        if (safe == null) {
            safe = findSurfaceFallback(target.level(), target.pos());
        }

        double tx = safe.getX() + 0.5D;
        double ty = safe.getY();
        double tz = safe.getZ() + 0.5D;

        originLevel.sendParticles(ParticleTypes.PORTAL,
                sp.getX(), sp.getY() + 1.0D, sp.getZ(), 28, 0.35D, 0.65D, 0.35D, 0.15D);
        originLevel.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 0.85F, 1.2F);

        sp.teleportTo(target.level(), tx, ty, tz, sp.getYRot(), sp.getXRot());
        sp.setAirSupply(sp.getMaxAirSupply());
        sp.resetFallDistance();
        sp.getCooldowns().addCooldown(this, PYLON_COOLDOWN_TICKS);

        target.level().sendParticles(ParticleTypes.END_ROD, tx, ty + 0.5D, tz,
                28, 0.4D, 0.65D, 0.4D, 0.05D);
        target.level().sendParticles(ParticleTypes.WITCH, tx, ty + 0.6D, tz,
                18, 0.35D, 0.55D, 0.35D, 0.01D);
        target.level().playSound(null, safe, SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS, 0.9F, 1.25F);
        target.level().playSound(null, safe, SoundEvents.CONDUIT_ACTIVATE,
                SoundSource.PLAYERS, 0.75F, 1.1F);

        String label = target.pylon() ? "Trench Pylon" : "Bioluminescent Buoy";
        sp.displayClientMessage(Component.literal("§b✦ Pylon Recall — returned to " + label + "!"), true);
    }

    private void useDeepRecall(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        BlockPos origin = sp.blockPosition();
        BlockPos safe = findDeepRecallSpot(level, origin);
        if (safe == null) {
            safe = findSurfaceFallback(level, origin);
        }

        double tx = safe.getX() + 0.5D;
        double ty = safe.getY();
        double tz = safe.getZ() + 0.5D;

        level.sendParticles(ParticleTypes.BUBBLE,
                sp.getX(), sp.getY() + 1.0D, sp.getZ(), 36, 0.4D, 0.6D, 0.4D, 0.08D);
        level.sendParticles(ParticleTypes.PORTAL,
                sp.getX(), sp.getY() + 1.0D, sp.getZ(), 24, 0.35D, 0.65D, 0.35D, 0.15D);
        level.playSound(null, sp.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,
                SoundSource.PLAYERS, 0.9F, 1.05F);
        level.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 0.75F, 0.9F);

        sp.teleportTo(level, tx, ty, tz, sp.getYRot(), sp.getXRot());
        sp.setAirSupply(sp.getMaxAirSupply());
        sp.resetFallDistance();
        sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, true, true, true));
        sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400, 0, true, true, true));
        sp.getCooldowns().addCooldown(this, DEEP_COOLDOWN_TICKS);

        level.sendParticles(ParticleTypes.BUBBLE, tx, ty + 0.4D, tz,
                32, 0.4D, 0.6D, 0.4D, 0.06D);
        level.sendParticles(ParticleTypes.END_ROD, tx, ty + 0.7D, tz,
                24, 0.35D, 0.6D, 0.35D, 0.04D);
        level.playSound(null, safe, SoundEvents.CONDUIT_ACTIVATE,
                SoundSource.PLAYERS, 0.9F, 1.2F);
        level.playSound(null, safe, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,
                SoundSource.PLAYERS, 0.8F, 1.3F);

        sp.displayClientMessage(Component.literal("§3✦ Deep Recall — surfaced at Y=" + safe.getY() + "!"), true);
    }

    private static Target findPylonOrBuoy(ServerPlayer player, ServerLevel current) {
        BlockPos origin = player.blockPosition();
        Target target = findNearestPylon(current, origin);
        if (target == null) {
            target = findNearestBuoy(current, origin);
        }
        if (target == null) {
            ServerLevel overworld = player.server.overworld();
            if (overworld != current) {
                target = findNearestPylon(overworld, origin);
                if (target == null) {
                    target = findNearestBuoy(overworld, origin);
                }
            }
        }
        return target;
    }

    private static Target findNearestPylon(ServerLevel level, BlockPos origin) {
        TrenchPylonSavedData data = TrenchPylonSavedData.get(level);
        List<BlockPos> stale = null;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : new ArrayList<>(data.getAll())) {
            if (level.isLoaded(pos) && !TrenchPylonBlock.isActive(level.getBlockState(pos))) {
                if (stale == null) stale = new ArrayList<>();
                stale.add(pos);
                continue;
            }
            double dist = pos.distSqr(origin);
            if (dist < bestDist) {
                bestDist = dist;
                best = pos.immutable();
            }
        }
        if (stale != null) {
            for (BlockPos pos : stale) {
                data.remove(pos);
            }
        }
        return best != null ? new Target(level, best, true) : null;
    }

    private static Target findNearestBuoy(ServerLevel level, BlockPos origin) {
        RiftBuoySavedData data = RiftBuoySavedData.get(level);
        List<BlockPos> stale = null;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : new ArrayList<>(data.getAll())) {
            if (level.isLoaded(pos) && !level.getBlockState(pos).is(ModBlocks.RIFT_BUOY.get())) {
                if (stale == null) stale = new ArrayList<>();
                stale.add(pos);
                continue;
            }
            double dist = pos.distSqr(origin);
            if (dist < bestDist) {
                bestDist = dist;
                best = pos.immutable();
            }
        }
        if (stale != null) {
            for (BlockPos pos : stale) {
                data.remove(pos);
            }
        }
        return best != null ? new Target(level, best, false) : null;
    }

    private static BlockPos findDeepRecallSpot(ServerLevel level, BlockPos origin) {
        int startY = Math.max(level.getMinBuildHeight(), origin.getY());
        int maxY = level.getMaxBuildHeight() - 2;
        for (int y = startY; y <= maxY; y++) {
            BlockPos candidate = new BlockPos(origin.getX(), y, origin.getZ());
            if (isSafeOpenSpace(level, candidate)) {
                return candidate;
            }
        }
        return findSurfaceFallback(level, origin);
    }

    private static BlockPos findSafeSpot(ServerLevel level, BlockPos origin, int maxUp, int radius) {
        int maxY = Math.min(level.getMaxBuildHeight() - 2, origin.getY() + maxUp);
        for (int y = origin.getY() + 1; y <= maxY; y++) {
            for (int r = 0; r <= radius; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        BlockPos candidate = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
                        if (isSafeOpenSpace(level, candidate)) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isSafeOpenSpace(ServerLevel level, BlockPos candidate) {
        BlockState feet = level.getBlockState(candidate);
        BlockState head = level.getBlockState(candidate.above());
        if (!feet.isAir() || !head.isAir()) {
            return false;
        }
        BlockPos belowPos = candidate.below();
        if (belowPos.getY() < level.getMinBuildHeight()) {
            return true;
        }
        BlockState below = level.getBlockState(belowPos);
        if (below.getFluidState().is(Fluids.LAVA) || below.getFluidState().is(Fluids.FLOWING_LAVA)) {
            return false;
        }
        return below.blocksMotion() || below.getFluidState().is(Fluids.WATER);
    }

    private static BlockPos findSurfaceFallback(ServerLevel level, BlockPos origin) {
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - 2;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ());
        int y = Math.max(minY, Math.min(maxY, top));
        BlockPos pos = new BlockPos(origin.getX(), y, origin.getZ());
        while (y < maxY && !(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir())) {
            y++;
            pos = new BlockPos(origin.getX(), y, origin.getZ());
        }
        return pos;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        switch (variant) {
            case CAPITAL -> tooltip.add(Component.literal("Returns you to your Capital Charter")
                    .withStyle(ChatFormatting.AQUA));
            case PYLON -> {
                tooltip.add(Component.literal("Recalls to the nearest active Trench Pylon or Buoy")
                        .withStyle(ChatFormatting.AQUA));
                tooltip.add(Component.literal("10s cooldown • finds safe air above the anchor")
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
            case DEEP -> {
                tooltip.add(Component.literal("Surfaces you to the first safe open spot above")
                        .withStyle(ChatFormatting.BLUE));
                tooltip.add(Component.literal("20s cooldown • Slow Falling + Water Breathing buffer")
                        .withStyle(ChatFormatting.DARK_BLUE));
            }
        }
    }

    private record Target(ServerLevel level, BlockPos pos, boolean pylon) {}
}
