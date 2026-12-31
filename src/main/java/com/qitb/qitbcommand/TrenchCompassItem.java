package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.RiftShipSavedData;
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
import net.minecraft.world.level.block.Block;

import java.util.List;

public class TrenchCompassItem extends Item {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));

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
            Block relayCrate = ModBlocks.RIFT_RELAY_CRATE.get();

            // 1. Direct scan for nearest Rift Relay Crate within 48 blocks
            BlockPos nearestCrate = null;
            double bestDistSq = Double.MAX_VALUE;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int ox = origin.getX();
            int oy = origin.getY();
            int oz = origin.getZ();

            for (int dx = -48; dx <= 48; dx += 2) {
                for (int dz = -48; dz <= 48; dz += 2) {
                    int wx = ox + dx;
                    int wz = oz + dz;
                    if (!sl.hasChunkAt(cursor.set(wx, oy, wz))) continue;
                    for (int dy = -28; dy <= 28; dy++) {
                        cursor.set(wx, oy + dy, wz);
                        if (sl.getBlockState(cursor).is(relayCrate)) {
                            double d2 = origin.distSqr(cursor);
                            if (d2 < bestDistSq) {
                                bestDistSq = d2;
                                nearestCrate = cursor.immutable();
                            }
                        }
                    }
                }
            }

            if (nearestCrate != null) {
                int dist = (int) Math.sqrt(bestDistSq);
                String dir = cardinalDirection(origin, nearestCrate);
                player.displayClientMessage(
                        Component.literal("✦ Rift Relay Crate: " + dir + " (~" + dist + "m, Y=" + nearestCrate.getY() + ")")
                                .withStyle(ChatFormatting.AQUA),
                        true
                );
                sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.05F);
                player.getCooldowns().addCooldown(this, 80); // 4s cooldown
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // 2. Fallback: nearest real Sunken Rift Ship (which holds Rift Relay Crates)
            BlockPos shipPos = RiftShipSavedData.get(sl).findNearest(origin, 3200.0D);
            if (shipPos != null) {
                int dist = (int) Math.sqrt(origin.distSqr(shipPos));
                String dir = cardinalDirection(origin, shipPos);
                player.displayClientMessage(
                        Component.literal("✦ Rift Relay Crate (Ship): " + dir + " (~" + dist + "m, Y=" + shipPos.getY() + ")")
                                .withStyle(ChatFormatting.LIGHT_PURPLE),
                        true
                );
                sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 0.78F);
                player.getCooldowns().addCooldown(this, 100);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // 3. Final fallback if player isn't in a Desolate Rifts biome yet
            var found = sl.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 3200, 32, 64);
            if (found != null && !sl.getBiome(origin).is(DESOLATE_RIFTS)) {
                BlockPos bp = found.getFirst();
                int dist = (int) Math.sqrt(origin.distSqr(bp));
                String dir = cardinalDirection(origin, bp);
                player.displayClientMessage(
                        Component.literal("✦ Desolate Rifts: " + dir + " (~" + dist + "m)").withStyle(ChatFormatting.DARK_PURPLE),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.literal("No Rift Relay Crates detected nearby.").withStyle(ChatFormatting.GRAY),
                        true
                );
            }
            sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 0.55F);
            player.getCooldowns().addCooldown(this, 100);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static String cardinalDirection(BlockPos from, BlockPos to) {
        double angle = Math.toDegrees(Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()));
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
        tooltip.add(Component.literal("Tracks Rift Relay Crates & Sunken Rift Ships").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Use Abyssal Vault Compass for Vaults").withStyle(ChatFormatting.DARK_GRAY));
    }
}
