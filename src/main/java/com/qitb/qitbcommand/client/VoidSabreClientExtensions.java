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

                // Sabre finisher: ground-plunge driven by the shared 16-tick pose timer
                float plunge = CombatFxClient.plungePoseProgress(partialTick);
                if (plunge >= 0.0F) {
                    applyPlungePose(pose, side, plunge, equipProcess);
                    return true;
                }

                // Rift combo: the opener is the normal draw cut, then a backhand
                float cast = CombatFxClient.castProgress(partialTick);
                int step = cast >= 0.0F ? CombatFxClient.castStep() : 0;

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

    /**
     * Weighty ground-plunge in four phases: lift and turn the tip straight down, slam it deep
     * into the floor, hold it planted with a decaying tremor, then pull it heavily back out.
     */
    private static void applyPlungePose(PoseStack pose, int side, float progress, float equipProcess) {
        float t = Mth.clamp(progress, 0.0F, 1.0F);
        float liftY = 0.14F;
        float liftZ = 0.04F;
        float depthY = 0.46F;
        float depthZ = 0.30F;
        float inwardX = 0.30F;
        float pitch = 124.0F;
        float roll = 16.0F;
        float yaw = 6.0F;

        float vertical;
        float offsetY;
        float offsetZ;
        if (t < 0.22F) { // raise slightly and point the tip down
            float k = Mth.clamp(t / 0.22F, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
            vertical = ease;
            offsetY = liftY * ease;
            offsetZ = liftZ * ease;
        } else if (t < 0.36F) { // aggressive slam deep into the ground
            float k = smoothstep((t - 0.22F) / 0.14F);
            vertical = 1.0F;
            offsetY = Mth.lerp(k, liftY, -depthY);
            offsetZ = Mth.lerp(k, liftZ, -depthZ);
        } else if (t < 0.65F) { // planted hold while the burst fires
            vertical = 1.0F;
            offsetY = -depthY;
            offsetZ = -depthZ;
        } else { // heavy pull-out and return to idle
            float k = smoothstep((t - 0.65F) / 0.35F);
            vertical = 1.0F - k;
            offsetY = Mth.lerp(k, -depthY, 0.0F);
            offsetZ = Mth.lerp(k, -depthZ, 0.0F);
        }

        float tremor = 0.0F;
        if (t >= 0.36F && t < 0.65F) {
            float k = (t - 0.36F) / 0.29F;
            float decay = (1.0F - k) * (1.0F - k);
            tremor = (Mth.sin(t * 118.0F) * 0.65F + Mth.sin(t * 179.0F) * 0.35F) * decay;
        }

        pose.translate(side * (0.56F - inwardX * vertical) + 0.010F * tremor,
                -0.52F - equipProcess * 0.6F * (1.0F - 0.72F * vertical)
                        + offsetY + 0.014F * tremor,
                -0.72F + offsetZ + 0.006F * tremor * side);
        pose.translate(0.0F, -0.2F, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch * vertical + 1.8F * tremor));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (roll * vertical + 2.6F * tremor)));
        pose.mulPose(Axis.YP.rotationDegrees(-side * yaw * vertical + 1.2F * tremor));
        pose.translate(0.0F, 0.2F, 0.0F);
    }

    private static float smoothstep(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }
}
