package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.SlasherCombat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Abyssal Slasher client hooks: animated item renderer, first-person poses and the cooldown HUD. */
@EventBusSubscriber(modid = QitBCommandMod.MODID, value = Dist.CLIENT)
public final class AbyssalSlasherClientExtensions {
    private AbyssalSlasherClientExtensions() {
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        AbyssalSlasherRenderer.PARTS.forEach(event::register);
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private AbyssalSlasherRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new AbyssalSlasherRenderer();
                }
                return renderer;
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack item, float partialTick, float equipProcess, float swingProcess) {
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                float time = player.tickCount + partialTick;

                // Finisher follow-through: a long diagonal cut as the blink lands
                float sever = CombatFxClient.severPoseProgress(partialTick);
                if (sever >= 0.0F) {
                    float hold = Mth.sin(sever * Mth.PI);
                    float cut = smoothstep(sever / 0.5F);
                    pose.translate(side * (0.56F - 0.35F * hold), -0.52F + hold * Mth.lerp(cut, 0.35F, -0.15F),
                            -0.72F - 0.35F * hold);
                    rotateAtGrip(pose, hold * Mth.lerp(cut, 30.0F, -85.0F), 0.0F,
                            side * hold * Mth.lerp(cut, -25.0F, 55.0F));
                    return true;
                }

                // Trench Surge: ground-slam windup synced to the shockwave ring burst
                float plunge = CombatFxClient.plungePoseProgress(partialTick);
                if (plunge >= 0.0F) {
                    applyPlungePose(pose, side, plunge, equipProcess);
                    return true;
                }

                float charge = charge(player, partialTick);
                if (charge >= 0.0F && arm == usingArm(player)) {
                    float eased = smoothstep(charge);
                    float tremble = charge >= 1.0F ? Mth.sin(time * 2.4F) * 0.01F : 0.0F;
                    pose.translate(side * (0.56F - 0.16F * eased) + tremble,
                            -0.52F - equipProcess * 0.6F + 0.08F * eased + Mth.sin(time * 0.15F) * 0.005F,
                            -0.72F + 0.14F * eased);
                    rotateAtGrip(pose, 30.0F * eased, -18.0F * side * eased, 22.0F * side * eased);
                    return true;
                }

                if (swingProcess <= 0.0F || player.isAutoSpinAttack()) {
                    return false; // idle: keep vanilla placement
                }
                // Heavy swing: a short hang at the top, then the blade drops through
                float t = Mth.clamp(swingProcess, 0.0F, 1.0F);
                float envelope = Mth.sin(t * Mth.PI);
                float cut = smoothstep((t - 0.2F) / 0.55F);
                float across = Mth.cos(cut * Mth.PI);
                pose.translate(side * 0.56F, -0.52F - equipProcess * 0.6F * (1.0F - 0.7F * envelope), -0.72F);
                pose.translate(side * envelope * (0.45F * across - 0.3F), envelope * (0.45F * across - 0.1F),
                        -envelope * 0.3F * Mth.sin(cut * Mth.PI));
                rotateAtGrip(pose, envelope * Mth.lerp(cut, 20.0F, -80.0F),
                        side * envelope * Mth.lerp(cut, -20.0F, 45.0F),
                        side * envelope * Mth.lerp(cut, -35.0F, 75.0F));
                return true;
            }
        }, ModItems.ABYSSAL_SLASHER.get());
    }

    /** Three cooldown segments (Cleave, Surge, Execution) and the wind-up bar, under the crosshair. */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()
                || !(mc.player.getMainHandItem().is(ModItems.ABYSSAL_SLASHER.get())
                || mc.player.getOffhandItem().is(ModItems.ABYSSAL_SLASHER.get()))) {
            return;
        }
        GuiGraphics gui = event.getGuiGraphics();
        int center = gui.guiWidth() / 2;
        int top = gui.guiHeight() / 2 + 40; // below the Sabre and Tidebreaker meters

        segment(gui, center - 20, top, CombatFxClient.slasherCleaveLeft(),
                SlasherCombat.CLEAVE_COOLDOWN_TICKS, 0x9B4DFF);
        segment(gui, center - 6, top, CombatFxClient.slasherSurgeLeft(),
                SlasherCombat.SURGE_COOLDOWN_TICKS, 0x22E8FF);
        segment(gui, center + 8, top, CombatFxClient.slasherSeverLeft(),
                SlasherCombat.SEVER_COOLDOWN_TICKS, 0xD84CFF);

        float charge = charge(mc.player, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (charge < 0.0F || CombatFxClient.slasherSeverLeft() > 0) {
            return;
        }
        int color = charge < 1.0F ? 0xFF8A5CD0 : (mc.player.tickCount / 3) % 2 == 0 ? 0xFFF0C8F8 : 0xFFD84CFF;
        gui.fill(center - 21, top + 5, center + 21, top + 9, 0x90000000);
        gui.fill(center - 20, top + 6, center - 20 + (int) (40 * charge), top + 8, color);
    }

    private static void segment(GuiGraphics gui, int x, int y, int left, int max, int rgb) {
        int width = 12;
        int filled = width - width * Math.min(left, max) / max;
        gui.fill(x - 1, y - 1, x + width + 1, y + 3, 0x90000000);
        gui.fill(x, y, x + filled, y + 2, (left == 0 ? 0xFF000000 : 0x70000000) | rgb);
    }

    /** 0..1 while this player is winding up a Slasher, otherwise -1. */
    private static float charge(Player player, float partialTick) {
        if (!player.isUsingItem() || !player.getUseItem().is(ModItems.ABYSSAL_SLASHER.get())) {
            return -1.0F;
        }
        return SlasherCombat.chargeProgress(player.getTicksUsingItem() + partialTick);
    }

    private static HumanoidArm usingArm(Player player) {
        return player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    /**
     * Weighty ground-plunge in four phases: lift and turn the tip straight down, slam it deep
     * into the floor, hold it planted with a decaying tremor, then pull it heavily back out.
     */
    private static void applyPlungePose(PoseStack pose, int side, float progress, float equipProcess) {
        float t = Mth.clamp(progress, 0.0F, 1.0F);
        float liftY = 0.15F;
        float liftZ = 0.04F;
        float depthY = 0.48F;
        float depthZ = 0.30F;
        float inwardX = 0.29F;
        float pitch = 118.0F;
        float roll = 18.0F;
        float yaw = 7.0F;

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

        pose.translate(side * (0.56F - inwardX * vertical) + 0.009F * tremor,
                -0.52F - equipProcess * 0.6F * (1.0F - 0.72F * vertical)
                        + offsetY + 0.014F * tremor,
                -0.72F + offsetZ + 0.005F * tremor * side);
        pose.translate(0.0F, -0.2F, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch * vertical + 1.8F * tremor));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (roll * vertical + 2.5F * tremor)));
        pose.mulPose(Axis.YP.rotationDegrees(-side * yaw * vertical + 1.1F * tremor));
        pose.translate(0.0F, 0.2F, 0.0F);
    }

    private static void rotateAtGrip(PoseStack pose, float x, float y, float z) {
        pose.translate(0.0F, -0.2F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(y));
        pose.mulPose(Axis.ZP.rotationDegrees(z));
        pose.mulPose(Axis.XP.rotationDegrees(x));
        pose.translate(0.0F, 0.2F, 0.0F);
    }

    private static float smoothstep(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }
}
