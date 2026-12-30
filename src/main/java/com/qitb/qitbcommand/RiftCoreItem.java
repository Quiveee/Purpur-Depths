package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Relic offered to a Rift Altar to awaken and summon the anchored Rift Kraken.
 */
public class RiftCoreItem extends Item {

    public RiftCoreItem() {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Pulses with abyssal rift energy.").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal("Use on a Rift Altar to summon the Rift Kraken.").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
