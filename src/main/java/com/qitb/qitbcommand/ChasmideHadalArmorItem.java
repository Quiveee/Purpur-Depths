package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Chasmide-lined upgrade tier of Hadal Rift armor. Extends {@link HadalRiftArmorItem} so all
 * base Hadal Veil and per-piece abilities continue to work seamlessly, while wearing all four
 * Chasmide-lined pieces reduces Krathic Crush pressure buildup in Krath to 0.25x.
 */
public class ChasmideHadalArmorItem extends HadalRiftArmorItem {
    public ChasmideHadalArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    public static boolean hasFullChasmideSet(Player player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(player.getItemBySlot(slot).getItem() instanceof ChasmideHadalArmorItem)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.literal("Chasmide Lining (Full Set): 0.25x Krathic Crush buildup in Krath")
                .withStyle(ChatFormatting.GOLD));
    }
}
