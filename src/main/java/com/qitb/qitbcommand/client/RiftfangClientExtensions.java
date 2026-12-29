package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Only loaded on the physical client, thanks to value = Dist.CLIENT. */
@EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RiftfangClientExtensions {
    private RiftfangClientExtensions() {
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack item, float partialTick, float equipProcess, float swingProcess) {
                if (swingProcess <= 0.0F || player.isAutoSpinAttack()) {
                    return false;
                }
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                float t = Mth.clamp(swingProcess, 0.0F, 1.0F);
                float envelope = Mth.sin(t * Mth.PI);
                // Held low until t = 0.2, then snaps upward by t = 0.45
                float k = Mth.clamp((t - 0.2F) / 0.25F, 0.0F, 1.0F);
                float snap = k * k * (3.0F - 2.0F * k);
                float chomp = Mth.sin(t * Mth.PI * 5.0F) * envelope * snap;

                pose.translate(side * 0.56F, -0.52F - equipProcess * 0.6F * (1.0F - 0.7F * envelope), -0.72F);
                pose.translate(-side * envelope * 0.28F,
                        envelope * Mth.lerp(snap, -0.45F, 0.5F),
                        -envelope * snap * 0.4F);

                pose.translate(0.0F, -0.2F, 0.0F);
                pose.mulPose(Axis.XP.rotationDegrees(envelope * Mth.lerp(snap, -75.0F, 30.0F)));
                pose.mulPose(Axis.ZP.rotationDegrees(side * (envelope * 20.0F + chomp * 9.0F)));
                pose.translate(0.0F, 0.2F, 0.0F);
                return true;
            }
        }, ModItems.RIFTFANG.get());
    }
}
