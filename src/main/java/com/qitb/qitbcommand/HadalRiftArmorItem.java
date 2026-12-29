package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.List;

public class HadalRiftArmorItem extends ArmorItem {
    public static final ResourceLocation GREAVES_SWIM_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_greaves_swim_speed");
    public static final ResourceLocation TREADS_SWIM_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_treads_swim_speed");
    public static final ResourceLocation TREADS_LAND_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_treads_land_speed");

    public HadalRiftArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    public static boolean hasFullSet(Player player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(player.getItemBySlot(slot).getItem() instanceof HadalRiftArmorItem)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        ItemAttributeModifiers base = super.getDefaultAttributeModifiers();
        if (this.getType() == Type.LEGGINGS) {
            return base.withModifierAdded(
                    NeoForgeMod.SWIM_SPEED,
                    new AttributeModifier(GREAVES_SWIM_SPEED_ID, 0.40D, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.LEGS
            );
        }
        if (this.getType() == Type.BOOTS) {
            return base
                    .withModifierAdded(
                            NeoForgeMod.SWIM_SPEED,
                            new AttributeModifier(TREADS_SWIM_SPEED_ID, 0.25D, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.FEET
                    )
                    .withModifierAdded(
                            Attributes.MOVEMENT_SPEED,
                            new AttributeModifier(TREADS_LAND_SPEED_ID, 0.015D, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.FEET
                    );
        }
        return base;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        switch (this.getType()) {
            case HELMET -> tooltip.add(Component.literal("Submerged Night Vision & Glowing on hostiles (16m)").withStyle(ChatFormatting.LIGHT_PURPLE));
            case CHESTPLATE -> tooltip.add(Component.literal("-30% aquatic/corrosive dmg & dimmed aggro range").withStyle(ChatFormatting.LIGHT_PURPLE));
            case LEGGINGS -> tooltip.add(Component.literal("+Swim Speed & bubble column drag resistance").withStyle(ChatFormatting.LIGHT_PURPLE));
            case BOOTS -> tooltip.add(Component.literal("+Swim Speed & slight land speed boost").withStyle(ChatFormatting.LIGHT_PURPLE));
            default -> {}
        }
        tooltip.add(Component.literal("Full Set (Hadal Veil): Air restore near light 7+ & 6m Blink [G]").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
