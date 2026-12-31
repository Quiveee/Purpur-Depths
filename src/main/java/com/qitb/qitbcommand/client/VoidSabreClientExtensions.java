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
@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public final class VoidSabreClientExtensions {
    private VoidSabreClientExtensions() {
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack item, float partialTick, float equipProcess, float swingProcess) {
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                float time = player.tickCount + partialTick;

                // Trench Dash: the blade levels and drives forward
                float dash = CombatFxClient.thrustProgress(partialTick);
                if (dash >= 0.0F) {
                    float arc = Mth.sin(Mth.clamp(dash, 0.0F, 1.0F) * Mth.PI);
                    float hold = smoothstep(Mth.clamp(arc * 1.8F, 0.0F, 1.0F));
                    float bob = Mth.sin(time * 0.4F) * 0.006F * hold;
                    pose.translate(side * (0.56F - 0.3F * hold), -0.52F + 0.14F * hold + bob,
                            -0.72F - 0.3F * hold);
                    pose.translate(0.0F, -0.2F, 0.0F);
                    pose.mulPose(Axis.XP.rotationDegrees(-68.0F * hold));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * 14.0F * hold));
                    pose.translate(0.0F, 0.2F, 0.0F);
                    return true;
                }

                // Rift combo: the opener is the normal draw cut, then a backhand, then an overhead collapse
                float cast = CombatFxClient.castProgress(partialTick);
                int step = cast >= 0.0F ? CombatFxClient.castStep() : 0;
                if (step == 2) {
                    float hold = Mth.sin(cast * Mth.PI);
                    float slam = smoothstep((cast - 0.25F) / 0.5F);
                    float settle = Mth.sin(cast * Mth.PI * 2.0F) * 0.01F * hold;
                    pose.translate(side * (0.56F - 0.36F * hold),
                            -0.52F + hold * Mth.lerp(slam, 0.5F, -0.2F) + settle,
                            -0.72F - 0.25F * hold * slam);
                    pose.translate(0.0F, -0.2F, 0.0F);
                    pose.mulPose(Axis.XP.rotationDegrees(hold * Mth.lerp(slam, 35.0F, -95.0F)));
                    pose.translate(0.0F, 0.2F, 0.0F);
                    return true;
                }

                if ((step == 0 && swingProcess <= 0.0F) || player.isAutoSpinAttack()) {
                    return false;
                }
                // A fast draw cut: high and outside, sweeping low across the body
                float t = Mth.clamp(step == 1 ? cast : swingProcess, 0.0F, 1.0F);
                float envelope = Mth.sin(t * Mth.PI);
                float k = Mth.clamp(t / 0.65F, 0.0F, 1.0F);
                float cut = smoothstep(k);
                if (step == 1) {
                    cut = 1.0F - cut; // same path, run backwards
                }
                float across = Mth.cos(cut * Mth.PI);
                float bob = Mth.sin(time * 0.22F) * 0.007F * envelope;
                float sway = Mth.cos(time * 0.26F) * 0.005F * envelope;

                pose.translate(side * 0.56F, -0.52F - equipProcess * 0.6F * (1.0F - 0.7F * envelope), -0.72F);
                pose.translate(side * envelope * (0.5F * across - 0.3F) + sway,
                        envelope * (0.38F * across - 0.08F) + bob,
                        -envelope * 0.28F * Mth.sin(cut * Mth.PI));

                pose.translate(0.0F, -0.2F, 0.0F);
                pose.mulPose(Axis.YP.rotationDegrees(side * envelope * Mth.lerp(cut, -25.0F, 50.0F)));
                pose.mulPose(Axis.ZP.rotationDegrees(side * envelope * Mth.lerp(cut, -28.0F, 68.0F)));
                pose.mulPose(Axis.XP.rotationDegrees(envelope * Mth.lerp(cut, 5.0F, -62.0F)));
                pose.translate(0.0F, 0.2F, 0.0F);
                return true;
            }
        }, ModItems.VOID_TRENCH_SABRE.get());
    }

    private static float smoothstep(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }
}
