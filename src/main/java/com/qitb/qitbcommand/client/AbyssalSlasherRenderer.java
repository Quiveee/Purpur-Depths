package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.SlasherCombat;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws the Abyssal Slasher from its parts (tools/gen_abyssal_slasher.py) so the rift core can live:
 * it spins, bobs and pulses cyan to magenta, dims while Abyssal Execution recharges and flares while it winds up.
 */
@OnlyIn(Dist.CLIENT)
public final class AbyssalSlasherRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ModelResourceLocation BLADE = part("blade");
    private static final ModelResourceLocation GLOW = part("glow");
    private static final ModelResourceLocation CORE = part("core");
    private static final ModelResourceLocation SHARD = part("shard");
    static final List<ModelResourceLocation> PARTS = List.of(BLADE, GLOW, CORE, SHARD);

    private static final float CORE_Y = 11.0F / 16.0F; // keep in step with the generator
    private static final int FULL_BRIGHT = 0xF000F0;

    public AbyssalSlasherRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "item/abyssal_slasher_" + name));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        float time = (Util.getMillis() % 1_200_000L) / 50.0F; // in ticks

        boolean armed = !stack.has(DataComponents.CUSTOM_MODEL_DATA);
        float charge = 0.0F;
        if (armed && context.firstPerson() && mc.player != null && mc.player.isUsingItem()
                && mc.player.getUseItem().is(stack.getItem())) {
            charge = SlasherCombat.chargeProgress(
                    mc.player.getTicksUsingItem() + mc.getTimer().getGameTimeDeltaPartialTick(false));
        }
        // Both waves run at fixed rates and are cross-faded, so the pulse never jumps as charge rises
        float pulse = 0.5F + 0.5F * Mth.lerp(charge, Mth.sin(time * 0.12F), Mth.sin(time * 0.6F));
        int color = mix(CombatFxClient.VOID_CYAN, CombatFxClient.RIFT_MAGENTA, pulse);
        float strength = armed ? 1.0F : 0.45F;

        VertexConsumer solid = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true,
                stack.hasFoil());
        draw(mc, BLADE, pose, solid, 0xFFFFFF, light, overlay);
        draw(mc, GLOW, pose, solid, scale(color, strength), armed ? FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);

        float bob = Mth.sin(time * 0.09F) * 0.3F / 16.0F;
        float spin = time * 3.0F + charge * charge * 360.0F;
        float size = 1.0F + 0.06F * Mth.sin(time * 0.2F) + 0.18F * charge;
        int coreColor = scale(color, armed ? 1.0F : 0.55F);

        pose.pushPose();
        pose.translate(0.5F, CORE_Y + bob, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.scale(size, size, size);
        pose.translate(-0.5F, -CORE_Y, -0.5F);
        draw(mc, CORE, pose, solid, coreColor, FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();

        float orbit = (2.0F - 0.4F * charge) / 16.0F;
        for (int i = 0; i < 3; i++) {
            float angle = time * 0.11F + charge * charge * Mth.TWO_PI + i * Mth.TWO_PI / 3.0F;
            pose.pushPose();
            pose.translate(Mth.cos(angle) * orbit, bob + Mth.sin(time * 0.13F + i * 2.0F) * 0.6F / 16.0F,
                    Mth.sin(angle) * orbit);
            draw(mc, SHARD, pose, solid, coreColor, FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        // The halo does not write depth, so the solid parts have to reach the screen first
        if (buffers instanceof MultiBufferSource.BufferSource source) {
            source.endBatch(Sheets.cutoutBlockSheet());
        }
        VertexConsumer additive = buffers.getBuffer(CombatFxClient.additiveColorRenderType());
        // Two discs, one each side of the core; capped at 0.29 so together they stay under 0.58
        float alpha = Math.min(0.29F, armed ? 0.14F + 0.07F * pulse + 0.09F * charge : 0.05F);
        float radius = (2.6F + 0.3F * pulse + 1.6F * charge) / 16.0F;
        for (float z : new float[] {0.5F + 1.75F / 16.0F, 0.5F - 1.75F / 16.0F}) {
            CombatFxClient.drawBillboardGlow(additive, pose.last().pose(), 0.5F, CORE_Y + bob, z, radius,
                    color, CombatFxClient.DEEP_PURPLE, alpha, 16);
        }
    }

    private static void draw(Minecraft mc, ModelResourceLocation id, PoseStack pose, VertexConsumer out,
                             int color, int light, int overlay) {
        BakedModel model = mc.getModelManager().getModel(id);
        RandomSource random = RandomSource.create();
        for (Direction side : Direction.values()) {
            random.setSeed(42L);
            emit(model.getQuads(null, side, random, ModelData.EMPTY, null), pose, out, color, light, overlay);
        }
        random.setSeed(42L);
        emit(model.getQuads(null, null, random, ModelData.EMPTY, null), pose, out, color, light, overlay);
    }

    private static void emit(List<BakedQuad> quads, PoseStack pose, VertexConsumer out,
                             int color, int light, int overlay) {
        float r = ((color >> 16) & 255) / 255.0F;
        float g = ((color >> 8) & 255) / 255.0F;
        float b = (color & 255) / 255.0F;
        for (BakedQuad quad : quads) {
            out.putBulkData(pose.last(), quad, r, g, b, 1.0F, light, overlay);
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    private static int scale(int color, float factor) {
        return mix(0, color, factor);
    }
}
