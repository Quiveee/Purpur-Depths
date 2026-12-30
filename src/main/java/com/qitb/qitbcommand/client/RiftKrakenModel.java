package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RiftKrakenModel extends EntityModel<RiftKrakenEntity> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_kraken"), "main");

    private final ModelPart root;
    private final ModelPart mantle;
    private final ModelPart[] tentacles = new ModelPart[8];

    public RiftKrakenModel(ModelPart root) {
        this.root = root;
        this.mantle = root.getChild("mantle");
        for (int i = 0; i < 8; i++) {
            this.tentacles[i] = root.getChild("tentacle_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Bulbous mantle head
        part.addOrReplaceChild("mantle",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-10.0F, -24.0F, -10.0F, 20.0F, 22.0F, 20.0F)
                        .texOffs(0, 0).addBox(-7.0F, -32.0F, -7.0F, 14.0F, 8.0F, 14.0F),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        // 8 radial articulated tentacles
        for (int i = 0; i < 8; i++) {
            float angle = (float) (Math.PI * 2.0D * i / 8.0D);
            float tx = Mth.cos(angle) * 9.0F;
            float tz = Mth.sin(angle) * 9.0F;
            part.addOrReplaceChild("tentacle_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 24.0F, 5.0F),
                    PartPose.offsetAndRotation(tx, 10.0F, tz, 0.35F, -angle, 0.0F));
        }

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RiftKrakenEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.mantle.yRot = netHeadYaw * ((float) Math.PI / 180.0F) * 0.25F;
        float whip = entity.getAttackAnim() > 0 ? 0.65F : 0.18F;
        for (int i = 0; i < 8; i++) {
            float phase = ageInTicks * 0.12F + i * 0.78F;
            this.tentacles[i].xRot = 0.55F + Mth.sin(phase) * whip;
            this.tentacles[i].zRot = Mth.cos(phase * 0.7F) * 0.18F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
