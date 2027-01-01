package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.TidebreakerCombat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Only loaded on the physical client, thanks to value = Dist.CLIENT. */
@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public final class TidebreakerClientExtensions {
    private TidebreakerClientExtensions() {
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack item, float partialTick, float equipProcess, float swingProcess) {
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                // Pressure Geyser: ground-slam windup synced to the shockwave ring burst
                float plunge = CombatFxClient.plungePoseProgress(partialTick);
                if (plunge >= 0.0F) {
                    applyPlungePose(pose, side, plunge, equipProcess);
                    return true;
                }

                float charge = charge(player, partialTick);
                if (charge >= 0.0F && arm == usingArm(player)) {
                    chargePose(pose, player, arm, partialTick, equipProcess, charge);
                    return true;
                }
                if (swingProcess <= 0.0F || player.isAutoSpinAttack()) {
                    return false; // idle: keep vanilla placement
                }
                float t = Mth.clamp(swingProcess, 0.0F, 1.0F);
                float envelope = Mth.sin(t * Mth.PI);        // 0 at both ends, so no popping
                float sweep = smoothstep(t);                 // eased 0..1 across the arc
                float across = Mth.cos(sweep * Mth.PI);      // +1 (high, outside) to -1 (low, inside)
                float time = player.tickCount + partialTick;
                float bob = Mth.sin(time * 0.2F) * 0.007F * envelope;
                float sway = Mth.cos(time * 0.25F) * 0.005F * envelope;

                // Vanilla resting position, with the cooldown dip softened mid-swing
                pose.translate(side * 0.56F, -0.52F - equipProcess * 0.6F * (1.0F - 0.7F * envelope), -0.72F);
                pose.translate(side * envelope * (0.55F * across - 0.2F) + sway,
                        envelope * (0.45F * across - 0.05F) + bob,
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

    /** Charge bar below the crosshair; it pulses white once full. */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        float charge = charge(mc.player, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (charge < 0.0F) {
            return;
        }
        GuiGraphics gui = event.getGuiGraphics();
        int width = 40;
        int left = gui.guiWidth() / 2 - width / 2;
        int top = gui.guiHeight() / 2 + 32; // below the Void-Trench Sabre meter
        boolean full = charge >= 1.0F;
        int color = !full ? 0xFF3FA9FF : (mc.player.tickCount / 3) % 2 == 0 ? 0xFFFFFFFF : 0xFF7FF4FF;

        gui.fill(left - 1, top - 1, left + width + 1, top + 4, full ? 0xC0124E78 : 0x90000000);
        gui.fill(left, top, left + (int) (width * charge), top + 3, color);
    }

    /** Narrows the view as pressure builds, respecting the FOV Effects accessibility slider. */
    @SubscribeEvent
    public static void onFovModifier(ComputeFovModifierEvent event) {
        float charge = charge(event.getPlayer(), 0.0F);
        if (charge < 0.0F) {
            return;
        }
        float strength = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(event.getNewFovModifier() * (1.0F - 0.12F * charge * strength));
    }

    /** 0..1 while this player is charging a Tidebreaker, otherwise -1. */
    private static float charge(Player player, float partialTick) {
        if (!player.isUsingItem() || !player.getUseItem().is(ModItems.TIDEBREAKER.get())) {
            return -1.0F;
        }
        return TidebreakerCombat.chargeProgress(player.getTicksUsingItem() + partialTick);
    }

    private static HumanoidArm usingArm(Player player) {
        return player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    /** Blade drawn back and up, trembling once fully pressurized. */
    private static void chargePose(PoseStack pose, LocalPlayer player, HumanoidArm arm, float partialTick,
            float equipProcess, float charge) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float eased = smoothstep(charge);
        float time = player.tickCount + partialTick;
        float breathe = Mth.sin(time * 0.14F) * 0.006F;
        float sway = Mth.cos(time * 0.18F) * 0.005F;
        float pressure = charge * charge;
        float tremble = charge >= 1.0F
                ? Mth.sin(time * 2.2F) * 0.012F + Mth.sin(time * 3.7F) * 0.004F
                : Mth.sin(time * 0.9F) * 0.003F * pressure;

        pose.translate(side * (0.56F - 0.08F * eased) + tremble + sway,
                -0.52F - equipProcess * 0.6F + 0.12F * eased + breathe,
                -0.72F + 0.2F * eased - 0.03F * eased * eased);
        pose.translate(0.0F, -0.2F, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(38.0F * eased + Mth.sin(time * 0.2F) * 0.6F * eased));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (-18.0F * eased + Mth.cos(time * 0.17F) * 0.5F * eased)));
        pose.mulPose(Axis.YP.rotationDegrees(side * 12.0F * eased));
        pose.translate(0.0F, 0.2F, 0.0F);
    }

    /**
     * Weighty ground-plunge in four phases: lift and turn the tip straight down, slam it deep
     * into the floor, hold it planted with a decaying tremor, then pull it heavily back out.
     */
    private static void applyPlungePose(PoseStack pose, int side, float progress, float equipProcess) {
        float t = Mth.clamp(progress, 0.0F, 1.0F);
        float liftY = 0.15F;
        float liftZ = 0.04F;
        float depthY = 0.50F;
        float depthZ = 0.32F;
        float inwardX = 0.30F;
        float pitch = 126.0F;
        float roll = 15.0F;
        float yaw = 5.0F;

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
                        + offsetY + 0.015F * tremor,
                -0.72F + offsetZ + 0.006F * tremor * side);
        pose.translate(0.0F, -0.2F, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch * vertical + 1.9F * tremor));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (roll * vertical + 2.7F * tremor)));
        pose.mulPose(Axis.YP.rotationDegrees(-side * yaw * vertical + 1.2F * tremor));
        pose.translate(0.0F, 0.2F, 0.0F);
    }

    private static float smoothstep(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }
}
