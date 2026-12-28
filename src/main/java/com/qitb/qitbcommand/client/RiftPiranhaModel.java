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

    @Override
    public void setupAnim(RiftPiranhaEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        boolean hunting = entity.getTarget() != null;
        float speed = hunting ? 0.65F : 0.35F;
        this.tail.yRot = Mth.sin(ageInTicks * speed) * (hunting ? 0.65F : 0.35F);
        this.body.yRot = -Mth.sin(ageInTicks * speed) * 0.1F;
        this.jaw.xRot = hunting ? Math.max(0.0F, Mth.sin(ageInTicks * 0.45F) * 0.45F) : 0.05F;
    }
}
