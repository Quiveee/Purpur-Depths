package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.network.HadalRiftNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class HadalRiftClientEvents {
    public static final KeyMapping BLINK_KEY = new KeyMapping(
            "key.qitbcommand.hadal_blink",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "key.categories.qitbcommand"
    );

    private static HadalRiftArmorModel cachedHelmetModel;
    private static HadalRiftArmorModel cachedChestModel;

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(HadalRiftArmorModel.HELMET_LAYER, HadalRiftArmorModel::createHelmetLayer);
        event.registerLayerDefinition(HadalRiftArmorModel.CHEST_LAYER, HadalRiftArmorModel::createChestLayer);
    }

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(BLINK_KEY);
    }

    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity entity,
                    ItemStack itemStack,
                    EquipmentSlot slot,
                    HumanoidModel<?> original
            ) {
                if (slot != EquipmentSlot.HEAD) {
                    return original;
                }
                if (cachedHelmetModel == null) {
                    cachedHelmetModel = new HadalRiftArmorModel(
                            Minecraft.getInstance().getEntityModels().bakeLayer(HadalRiftArmorModel.HELMET_LAYER)
                    );
                }
                return cachedHelmetModel;
            }
        }, ModItems.HADAL_RIFT_MASK.get(), ModItems.CHASMIDE_HADAL_MASK.get());

        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity entity,
                    ItemStack itemStack,
                    EquipmentSlot slot,
                    HumanoidModel<?> original
            ) {
                if (slot != EquipmentSlot.CHEST) {
                    return original;
                }
                if (cachedChestModel == null) {
                    cachedChestModel = new HadalRiftArmorModel(
                            Minecraft.getInstance().getEntityModels().bakeLayer(HadalRiftArmorModel.CHEST_LAYER)
                    );
                }
                return cachedChestModel;
            }
        }, ModItems.HADAL_RIFT_SHELL.get(), ModItems.CHASMIDE_HADAL_SHELL.get());
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (BLINK_KEY.consumeClick()) {
            PacketDistributor.sendToServer(new HadalRiftNetwork.BlinkPayload());
        }
    }

    private HadalRiftClientEvents() {}
}
