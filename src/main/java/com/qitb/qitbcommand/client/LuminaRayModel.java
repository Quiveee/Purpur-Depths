package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.LuminaRayEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class LuminaRayModel extends HierarchicalModel<LuminaRayEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "lumina_ray"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart leftWing;
    private final ModelPart leftWingTip;
    private final ModelPart rightWing;
    private final ModelPart rightWingTip;
    private final ModelPart tail;
    private final ModelPart tailTip;

    public LuminaRayModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.leftWing = body.getChild("left_wing");
        this.leftWingTip = leftWing.getChild("left_wing_tip");
        this.rightWing = body.getChild("right_wing");
        this.rightWingTip = rightWing.getChild("right_wing_tip");
        this.tail = body.getChild("tail");
        this.tailTip = tail.getChild("tail_tip");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Central hydrodynamic torso
        PartDefinition body = part.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5f, -2.0f, -6.5f, 9.0f, 3.5f, 13.0f)
                        .texOffs(0, 17).addBox(-3.0f, -1.0f, -9.0f, 6.0f, 2.0f, 3.0f),
                PartPose.offset(0.0f, 21.5f, 0.0f));

        // Cephalic manta head-fins
        body.addOrReplaceChild("left_horn",
                CubeListBuilder.create().texOffs(20, 17).addBox(-0.6f, -0.5f, -4.0f, 1.2f, 1.5f, 4.0f),
                PartPose.offsetAndRotation(3.0f, 0.0f, -7.5f, 0.08f, -0.18f, 0.0f));
        body.addOrReplaceChild("right_horn",
                CubeListBuilder.create().texOffs(20, 17).mirror().addBox(-0.6f, -0.5f, -4.0f, 1.2f, 1.5f, 4.0f),
                PartPose.offsetAndRotation(-3.0f, 0.0f, -7.5f, 0.08f, 0.18f, 0.0f));

        // Articulated left wing (inner + rippling outer tip)
        PartDefinition leftWing = body.addOrReplaceChild("left_wing",
                CubeListBuilder.create().texOffs(0, 24).addBox(0.0f, -0.8f, -5.0f, 9.0f, 1.6f, 10.0f),
                PartPose.offset(4.2f, -0.2f, 0.0f));
        leftWing.addOrReplaceChild("left_wing_tip",
                CubeListBuilder.create().texOffs(0, 36).addBox(0.0f, -0.5f, -3.5f, 8.0f, 1.0f, 7.0f),
                PartPose.offset(8.6f, 0.0f, 1.0f));

        // Articulated right wing (inner + rippling outer tip)
        PartDefinition rightWing = body.addOrReplaceChild("right_wing",
                CubeListBuilder.create().texOffs(0, 24).mirror().addBox(-9.0f, -0.8f, -5.0f, 9.0f, 1.6f, 10.0f),
                PartPose.offset(-4.2f, -0.2f, 0.0f));
        rightWing.addOrReplaceChild("right_wing_tip",
                CubeListBuilder.create().texOffs(0, 36).mirror().addBox(-8.0f, -0.5f, -3.5f, 8.0f, 1.0f, 7.0f),
                PartPose.offset(-8.6f, 0.0f, 1.0f));

        // Flowing whip tail
        PartDefinition tail = body.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(32, 0).addBox(-1.0f, -0.6f, 0.0f, 2.0f, 1.2f, 10.0f),
                PartPose.offset(0.0f, -0.2f, 6.2f));
        tail.addOrReplaceChild("tail_tip",
                CubeListBuilder.create().texOffs(32, 12).addBox(-0.5f, -0.4f, 0.0f, 1.0f, 0.8f, 9.0f),
                PartPose.offset(0.0f, 0.0f, 9.6f));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(LuminaRayEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float speed = entity.isInWater() ? 0.16f : 0.28f;
        float t = ageInTicks * speed;

        // Graceful gliding body bob + pitch
        this.body.y = 21.5f + Mth.sin(t) * 0.6f;
        this.body.xRot = headPitch * Mth.DEG_TO_RAD * 0.45f;

        // Delayed sinusoidal wing wave (fluid manta ray propulsion!)
        float innerFlap = Mth.sin(t) * 0.36f;
        float outerFlap = Mth.sin(t - 0.9f) * 0.42f;
        this.leftWing.zRot = innerFlap;
        this.leftWingTip.zRot = outerFlap;
        this.rightWing.zRot = -innerFlap;
        this.rightWingTip.zRot = -outerFlap;

        // Flowing whip tail
        this.tail.xRot = Mth.sin(t - 1.2f) * 0.14f;
        this.tailTip.xRot = Mth.sin(t - 2.1f) * 0.20f;
    }
}
