package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.RiftShipSavedData;
import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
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

            // 1. Real generated Overgrown Rift Vault within 800m
            BlockPos vaultPos = RiftVaultSavedData.get(sl).findNearest(origin, 800.0D);
            if (vaultPos != null) {
                int dist = (int) Math.sqrt(origin.distSqr(vaultPos));
                String dir = cardinalDirection(origin, vaultPos);
                player.displayClientMessage(
                        Component.literal("❖ Overgrown Rift Vault: " + dir + " (~" + dist + "m, Y=" + vaultPos.getY() + ")")
                                .withStyle(ChatFormatting.GOLD),
                        true
                );
                sl.playSound(null, origin, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 0.65F);
                player.getCooldowns().addCooldown(this, 100);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // 2. Real generated Sunken Rift Ship within 1200m (never guesses unspawned chunks!)
            BlockPos shipPos = RiftShipSavedData.get(sl).findNearest(origin, 1200.0D);
            if (shipPos != null) {
                int dist = (int) Math.sqrt(origin.distSqr(shipPos));
                String dir = cardinalDirection(origin, shipPos);
                player.displayClientMessage(
                        Component.literal("✦ Sunken Rift Ship: " + dir + " (~" + dist + "m, Y=" + shipPos.getY() + ")")
                                .withStyle(ChatFormatting.LIGHT_PURPLE),
                        true
                );
                sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 0.78F);
                player.getCooldowns().addCooldown(this, 100);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // 3. Fallback: tell player honestly to explore further in the basin
            var found = sl.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 1600, 32, 64);
            if (found != null && !sl.getBiome(origin).is(DESOLATE_RIFTS)) {
                BlockPos bp = found.getFirst();
                int dist = (int) Math.sqrt(origin.distSqr(bp));
                String dir = cardinalDirection(origin, bp);
                player.displayClientMessage(
                        Component.literal("✦ Nearest Desolate Rifts: " + dir + " (~" + dist + "m)").withStyle(ChatFormatting.DARK_PURPLE),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.literal("No generated Rift Ship discovered yet nearby — explore deeper!").withStyle(ChatFormatting.GRAY),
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
        tooltip.add(Component.literal("Points ONLY to real discovered Sunken Rift Ships & Vaults").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Pairs with Salvage Sonar (pings nearby crates)").withStyle(ChatFormatting.DARK_GRAY));
    }
}
