package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RiftPiranhaModel extends HierarchicalModel<RiftPiranhaEntity> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_piranha"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart jaw;
    private final ModelPart tail;

    public RiftPiranhaModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.jaw = this.body.getChild("jaw");
        this.tail = this.body.getChild("tail");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        PartDefinition body = part.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.5F, -3.5F, -5.0F, 5.0F, 6.0F, 9.0F)
                        .texOffs(0, 44).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 3.0F, 5.0F)
                        .texOffs(20, 44).addBox(-3.5F, -0.5F, -2.0F, 1.0F, 2.0F, 4.0F)
                        .texOffs(20, 44).addBox(2.5F, -0.5F, -2.0F, 1.0F, 2.0F, 4.0F),
                PartPose.offset(0.0F, 20.0F, 0.0F));

        body.addOrReplaceChild("jaw",
                CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-2.2F, 0.0F, -4.0F, 4.4F, 1.8F, 4.0F),
                PartPose.offset(0.0F, 1.5F, -1.5F));

        body.addOrReplaceChild("tail",
                CubeListBuilder.create()
                        .texOffs(32, 42).addBox(-0.5F, -3.0F, 0.0F, 1.0F, 6.0F, 5.0F),
                PartPose.offset(0.0F, -0.5F, 4.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    private void resetDynamicAngles() {
        this.body.xRot = 0.0F;
        this.body.yRot = 0.0F;
        this.body.zRot = 0.0F;
        this.jaw.xRot = 0.0F;
        this.jaw.yRot = 0.0F;
        this.jaw.zRot = 0.0F;
        this.tail.xRot = 0.0F;
        this.tail.yRot = 0.0F;
        this.tail.zRot = 0.0F;
    }

    @Override
    public void setupAnim(RiftPiranhaEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.resetDynamicAngles();

        boolean hunting = entity.getTarget() != null;
        float speed = hunting ? 1.25F : 0.85F;
        float amplitude = hunting ? 0.86F : 0.58F;
        float phase = ageInTicks * speed;

        // Rapid, snappy tail wiggle with a counter-swaying body and a short phase lag.
        this.tail.yRot = Mth.sin(phase) * amplitude;
        this.tail.zRot = Mth.sin(phase - 0.65F) * (hunting ? 0.20F : 0.10F);
        this.body.yRot = -Mth.sin(phase - 0.35F) * (hunting ? 0.18F : 0.10F);
        this.body.zRot = Mth.sin(phase - 0.50F) * (hunting ? 0.08F : 0.04F);
        this.jaw.xRot = hunting
                ? Math.max(0.02F, 0.12F + Mth.sin(ageInTicks * 0.85F) * 0.55F)
                : 0.05F + Mth.sin(ageInTicks * 0.28F) * 0.025F;
    }
}
