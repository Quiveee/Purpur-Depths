package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldgenRandom;

import java.util.List;

public class TrenchCompassItem extends Item {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));
    private static final int SHIP_GRID = 12; // matches SunkenRiftShipFeature 12x12 chunk grid

    public TrenchCompassItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            BlockPos origin = player.blockPosition();
            int curRx = Math.floorDiv(origin.getX() >> 4, SHIP_GRID);
            int curRz = Math.floorDiv(origin.getZ() >> 4, SHIP_GRID);

            BlockPos bestTarget = null;
            double bestDistSq = Double.MAX_VALUE;
            String label = "Sunken Rift Ship";

            // Prioritize hidden Overgrown Rift Vault if present within 800 blocks
            BlockPos vaultPos = com.qitb.qitbcommand.worldgen.RiftVaultSavedData.get(sl).findNearest(origin, 800.0D);
            if (vaultPos != null) {
                int dist = (int) Math.sqrt(origin.distSqr(vaultPos));
                String dir = cardinalDirection(origin, vaultPos);
                player.displayClientMessage(
                        Component.literal("❖ Overgrown Rift Vault: " + dir + " (~" + dist + "m)").withStyle(ChatFormatting.GOLD),
                        true
                );
                sl.playSound(null, origin, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 0.6F);
                player.getCooldowns().addCooldown(this, 100);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // Search nearest deterministic Sunken Rift Ship region inside desolate_rifts
            for (int rx = curRx - 3; rx <= curRx + 3; rx++) {
                for (int rz = curRz - 3; rz <= curRz + 3; rz++) {
                    long seed = sl.getSeed() ^ (rx * 341873128712L + rz * 132897987541L);
                    java.util.Random r = new java.util.Random(seed);
                    int cx = rx * SHIP_GRID + 2 + r.nextInt(SHIP_GRID - 4);
                    int cz = rz * SHIP_GRID + 2 + r.nextInt(SHIP_GRID - 4);
                    BlockPos candidate = new BlockPos(cx * 16 + 8, origin.getY(), cz * 16 + 8);
                    if (sl.getBiome(candidate).is(DESOLATE_RIFTS)) {
                        double d2 = origin.distSqr(candidate);
                        if (d2 < bestDistSq) {
                            bestDistSq = d2;
                            bestTarget = candidate;
                        }
                    }
                }
            }

            if (bestTarget != null) {
                int dist = (int) Math.sqrt(bestDistSq);
                String dir = cardinalDirection(origin, bestTarget);
                player.displayClientMessage(
                        Component.literal("✦ " + label + ": " + dir + " (~" + dist + "m)").withStyle(ChatFormatting.LIGHT_PURPLE),
                        true
                );
            } else {
                // Fallback: point toward nearest desolate_rifts biome
                var found = sl.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 1600, 32, 64);
                if (found != null) {
                    BlockPos bp = found.getFirst();
                    int dist = (int) Math.sqrt(origin.distSqr(bp));
                    String dir = cardinalDirection(origin, bp);
                    player.displayClientMessage(
                            Component.literal("✦ Desolate Rifts: " + dir + " (~" + dist + "m)").withStyle(ChatFormatting.DARK_PURPLE),
                            true
                    );
                } else {
                    player.displayClientMessage(
                            Component.literal("No Rift resonance detected nearby.").withStyle(ChatFormatting.GRAY),
                            true
                    );
                }
            }

            sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 0.72F);
            player.getCooldowns().addCooldown(this, 100); // 5s cooldown
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static String cardinalDirection(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double angle = Math.toDegrees(Math.atan2(dz, dx)); // 0=E, 90=S, -90=N, 180=W
        if (angle >= -22.5 && angle < 22.5) return "E";
        if (angle >= 22.5 && angle < 67.5) return "SE";
        if (angle >= 67.5 && angle < 112.5) return "S";
        if (angle >= 112.5 && angle < 157.5) return "SW";
        if (angle >= -67.5 && angle < -22.5) return "NE";
        if (angle >= -112.5 && angle < -67.5) return "N";
        if (angle >= -157.5 && angle < -112.5) return "NW";
        return "W";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click to triangulate Sunken Rift Ships & Rift basins").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Pairs with Salvage Sonar (which pings nearby crates)").withStyle(ChatFormatting.DARK_GRAY));
    }
}
