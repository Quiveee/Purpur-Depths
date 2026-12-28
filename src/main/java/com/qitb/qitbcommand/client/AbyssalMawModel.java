package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.AbyssalMawEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AbyssalMawModel extends HierarchicalModel<AbyssalMawEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "abyssal_maw"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart lowerJaw;
    private final ModelPart lureStalk;
    private final ModelPart leftFin;
    private final ModelPart rightFin;
    private final ModelPart tail;
    private final ModelPart tailFin;

    public AbyssalMawModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.lowerJaw = body.getChild("lower_jaw");
        this.lureStalk = body.getChild("lure_stalk");
        this.leftFin = body.getChild("left_fin");
        this.rightFin = body.getChild("right_fin");
        this.tail = body.getChild("tail");
        this.tailFin = tail.getChild("tail_fin");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Heavy armored angler body + upper brow
        PartDefinition body = part.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.0f, -5.0f, -6.5f, 10.0f, 9.0f, 13.0f)
                        .texOffs(0, 22).addBox(-4.5f, -5.6f, -8.5f, 9.0f, 3.0f, 3.0f) // upper snout
                        .texOffs(0, 52).addBox(-4.0f, -2.6f, -8.4f, 8.0f, 1.5f, 0.8f), // upper fangs
                PartPose.offset(0.0f, 17.5f, 0.0f));

        // Hinged snapping lower jaw + lower fangs
        body.addOrReplaceChild("lower_jaw",
                CubeListBuilder.create()
                        .texOffs(0, 28).addBox(-4.6f, -0.5f, -7.8f, 9.2f, 3.0f, 8.0f)
                        .texOffs(0, 54).addBox(-4.1f, -2.0f, -7.7f, 8.2f, 1.6f, 0.8f),
                PartPose.offset(0.0f, 2.2f, -1.0f));

        // Curved bioluminescent lure stalk + dangling amber bulb
        PartDefinition lureStalk = body.addOrReplaceChild("lure_stalk",
                CubeListBuilder.create()
                        .texOffs(34, 0).addBox(-0.6f, -6.0f, -1.0f, 1.2f, 6.0f, 1.2f)
                        .texOffs(34, 0).addBox(-0.6f, -6.4f, -7.0f, 1.2f, 1.2f, 7.0f)
                        .texOffs(46, 2).addBox(-1.6f, -5.2f, -8.0f, 3.2f, 3.2f, 3.2f), // glowing bulb UV
                PartPose.offset(0.0f, -4.5f, -5.0f));

        // Sweeping pectoral fins
        body.addOrReplaceChild("left_fin",
                CubeListBuilder.create().texOffs(24, 22).addBox(0.0f, -1.0f, -2.5f, 6.5f, 1.2f, 5.5f),
                PartPose.offset(4.8f, 0.8f, -1.0f));
        body.addOrReplaceChild("right_fin",
                CubeListBuilder.create().texOffs(24, 22).mirror().addBox(-6.5f, -1.0f, -2.5f, 6.5f, 1.2f, 5.5f),
                PartPose.offset(-4.8f, 0.8f, -1.0f));

        // 2-segment thrashing tail
        PartDefinition tail = body.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(0, 39).addBox(-2.2f, -2.5f, 0.0f, 4.4f, 5.0f, 8.0f),
                PartPose.offset(0.0f, -0.5f, 6.2f));
        tail.addOrReplaceChild("tail_fin",
                CubeListBuilder.create().texOffs(25, 34).addBox(-0.6f, -5.0f, 0.0f, 1.2f, 10.0f, 7.0f),
                PartPose.offset(0.0f, 0.0f, 7.6f));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(AbyssalMawEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        boolean aggressive = entity.getTarget() != null;
        float t = ageInTicks * (aggressive ? 0.34f : 0.16f);

        // Menacing jaw snap
        this.lowerJaw.xRot = (aggressive ? 0.42f : 0.18f) + Mth.sin(t * 1.4f) * (aggressive ? 0.28f : 0.08f);

        // Dangling lure bob
        this.lureStalk.xRot = Mth.sin(ageInTicks * 0.18f) * 0.12f;

        // Pectoral fins & thrashing tail
        this.leftFin.yRot = -0.3f + Mth.sin(t) * 0.35f;
        this.rightFin.yRot = 0.3f - Mth.sin(t) * 0.35f;
        this.tail.yRot = Mth.sin(t) * 0.32f;
        this.tailFin.yRot = Mth.sin(t - 0.9f) * 0.45f;
    }
}
