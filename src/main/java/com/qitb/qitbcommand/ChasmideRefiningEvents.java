package com.qitb.qitbcommand;

import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Delivers closed-loop byproduct outputs for Krath industrial refining recipes:
 * - Washing chasmide_ore + ichrine_bucket -> 2x chasmide_ingot + trace riftide_dust + spent_ichrine_bucket
 * - Filtering spent_ichrine_bucket + dried_fiber -> ichrine_bucket + minor salt/sulfur/trenchite_grit
 */
public final class ChasmideRefiningEvents {

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }
        ItemStack crafted = event.getCrafting();
        Container inv = event.getInventory();

        // Washing chasmide_ore with ichrine_bucket -> yields 2x chasmide_ingot + riftide_dust + spent_ichrine_bucket
        if (crafted.is(ModItems.CHASMIDE_INGOT.get()) && crafted.getCount() == 2) {
            int bucketSlot = findEmptyBucketSlot(inv);
            if (bucketSlot >= 0) {
                inv.setItem(bucketSlot, new ItemStack(ModItems.SPENT_ICHRINE_BUCKET.get(), 1));
                giveOrDrop(player, new ItemStack(ModItems.RIFTIDE_DUST.get(), 1));
            }
            return;
        }

        // Filtering spent_ichrine_bucket with dried_fiber -> recovers ichrine_bucket + minor mineral byproduct
        if (crafted.is(ModItems.ICHRINE_BUCKET.get())) {
            int bucketSlot = findEmptyBucketSlot(inv);
            if (bucketSlot >= 0) {
                inv.setItem(bucketSlot, ItemStack.EMPTY);
                RandomSource random = player.getRandom();
                int roll = random.nextInt(10);
                ItemStack byproduct;
                if (roll < 4) {
                    byproduct = new ItemStack(ModItems.SALT.get(), 1);
                } else if (roll < 7) {
                    byproduct = new ItemStack(ModItems.SULFUR.get(), 1);
                } else {
                    byproduct = new ItemStack(ModItems.TRENCHITE_GRIT.get(), 1);
                }
                giveOrDrop(player, byproduct);
            }
        }
    }

    private static int findEmptyBucketSlot(Container inv) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.BUCKET)) {
                return i;
            }
        }
        return -1;
    }

    private static void giveOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private ChasmideRefiningEvents() {}
}
