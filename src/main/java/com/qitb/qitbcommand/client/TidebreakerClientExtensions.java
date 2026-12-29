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
public final class TidebreakerClientExtensions {
    private TidebreakerClientExtensions() {
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack item, float partialTick, float equipProcess, float swingProcess) {
                if (swingProcess <= 0.0F || player.isAutoSpinAttack()) {
                    return false; // idle: keep vanilla placement
                }
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                float t = Mth.clamp(swingProcess, 0.0F, 1.0F);
                float envelope = Mth.sin(t * Mth.PI);        // 0 at both ends, so no popping
                float sweep = t * t * (3.0F - 2.0F * t);     // eased 0..1 across the arc
                float across = Mth.cos(sweep * Mth.PI);      // +1 (high, outside) to -1 (low, inside)

                // Vanilla resting position, with the cooldown dip softened mid-swing
                pose.translate(side * 0.56F, -0.52F - equipProcess * 0.6F * (1.0F - 0.7F * envelope), -0.72F);
                pose.translate(side * envelope * (0.55F * across - 0.2F),
                        envelope * (0.45F * across - 0.05F),
                        -0.15F * envelope);

                // Rotate around the grip
                pose.translate(0.0F, -0.2F, 0.0F);
                pose.mulPose(Axis.YP.rotationDegrees(side * envelope * Mth.lerp(sweep, -15.0F, 35.0F)));
                pose.mulPose(Axis.ZP.rotationDegrees(side * envelope * Mth.lerp(sweep, -35.0F, 85.0F)));
                pose.mulPose(Axis.XP.rotationDegrees(envelope * Mth.lerp(sweep, 10.0F, -70.0F)));
                pose.translate(0.0F, 0.2F, 0.0F);
                return true;
            }
        }, ModItems.TIDEBREAKER.get());
    }
}
