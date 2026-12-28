package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RiftSharkModel extends HierarchicalModel<RiftSharkEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_shark"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart tailFin;
    private final ModelPart leftFin;
    private final ModelPart rightFin;

    public RiftSharkModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.jaw = body.getChild("jaw");
        this.tail = body.getChild("tail");
        this.tailFin = tail.getChild("tail_fin");
        this.leftFin = body.getChild("left_fin");
        this.rightFin = body.getChild("right_fin");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Main muscular torso + pointed snout + teeth strip
        PartDefinition body = part.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5f, -4.5f, -10.0f, 9.0f, 8.5f, 18.0f)
                        .texOffs(0, 26).addBox(-3.8f, -3.6f, -17.0f, 7.6f, 4.2f, 7.2f)   // upper snout
                        .texOffs(0, 56).addBox(-3.2f, 0.2f, -16.2f, 6.4f, 1.4f, 4.5f),   // teeth
                PartPose.offset(0.0f, 18.5f, 0.0f));

        // Hinged lower jaw
        body.addOrReplaceChild("jaw",
                CubeListBuilder.create()
                        .texOffs(0, 44).addBox(-3.4f, 0.0f, -6.2f, 6.8f, 2.2f, 6.5f),
                PartPose.offset(0.0f, 1.4f, -10.0f));

        // Tall swept dorsal fin
        body.addOrReplaceChild("dorsal_fin",
                CubeListBuilder.create().texOffs(36, 0).addBox(-0.6f, -8.5f, -2.5f, 1.2f, 9.0f, 6.5f),
                PartPose.offsetAndRotation(0.0f, -3.8f, -1.5f, -0.35f, 0.0f, 0.0f));

        // Small rear dorsal fin
        body.addOrReplaceChild("dorsal_rear",
                CubeListBuilder.create().texOffs(36, 16).addBox(-0.5f, -3.2f, -1.2f, 1.0f, 3.5f, 3.0f),
                PartPose.offsetAndRotation(0.0f, -3.2f, 6.5f, -0.38f, 0.0f, 0.0f));

        // Swept pectoral fins
        body.addOrReplaceChild("left_fin",
                CubeListBuilder.create().texOffs(24, 28).addBox(0.0f, -0.6f, -2.5f, 8.5f, 1.2f, 5.2f),
                PartPose.offsetAndRotation(4.2f, 2.0f, -5.0f, 0.0f, -0.38f, 0.25f));
        body.addOrReplaceChild("right_fin",
                CubeListBuilder.create().texOffs(24, 28).mirror().addBox(-8.5f, -0.6f, -2.5f, 8.5f, 1.2f, 5.2f),
                PartPose.offsetAndRotation(-4.2f, 2.0f, -5.0f, 0.0f, 0.38f, -0.25f));

        // 2-segment muscular tail + asymmetric shark caudal fin
        PartDefinition tail = body.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(28, 36).addBox(-2.5f, -3.0f, 0.0f, 5.0f, 5.8f, 11.0f),
                PartPose.offset(0.0f, -0.3f, 7.6f));
        PartDefinition tailFin = tail.addOrReplaceChild("tail_fin",
                CubeListBuilder.create()
                        .texOffs(44, 0).addBox(-0.7f, -9.0f, 0.0f, 1.4f, 11.0f, 5.5f)   // upper lobe
                        .texOffs(44, 18).addBox(-0.6f, 0.5f, 0.0f, 1.2f, 6.0f, 4.0f),   // lower lobe
                PartPose.offsetAndRotation(0.0f, 0.0f, 10.6f, -0.18f, 0.0f, 0.0f));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(RiftSharkEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        boolean hunting = entity.getTarget() != null;
        float t = ageInTicks * (hunting ? 0.30f : 0.17f);

        this.body.yRot = Mth.sin(t) * 0.06f;
        this.jaw.xRot = (hunting ? 0.36f : 0.08f) + Mth.sin(t * 1.4f) * (hunting ? 0.16f : 0.04f);

        this.leftFin.zRot = 0.25f + Mth.sin(t) * 0.12f;
        this.rightFin.zRot = -0.25f - Mth.sin(t) * 0.12f;

        // Powerful side-to-side shark tail propulsion
        this.tail.yRot = Mth.sin(t) * 0.36f;
        this.tailFin.yRot = Mth.sin(t - 0.85f) * 0.48f;
    }
}
