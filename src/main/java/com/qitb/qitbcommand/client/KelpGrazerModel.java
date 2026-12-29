package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.KelpGrazerEntity;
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

public class KelpGrazerModel extends HierarchicalModel<KelpGrazerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "kelp_grazer"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart tail;
    private final ModelPart tailFin;
    private final ModelPart leftFin;
    private final ModelPart rightFin;

    public KelpGrazerModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.tail = this.body.getChild("tail");
        this.tailFin = this.tail.getChild("tail_fin");
        this.leftFin = this.body.getChild("left_fin");
        this.rightFin = this.body.getChild("right_fin");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Main rounded moss-teal body (UV: 0..34, 0..15)
        PartDefinition body = part.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -2.5F, -5.0F, 7.0F, 5.0F, 10.0F),
                PartPose.offset(0.0F, 21.0F, 0.0F));

        // Emerald dorsal fronds (UV: 34..50, 0..11)
        body.addOrReplaceChild("dorsal_fronds",
                CubeListBuilder.create()
                        .texOffs(34, 0).addBox(-0.5F, -3.5F, -3.5F, 1.0F, 4.0F, 7.0F),
                PartPose.offset(0.0F, -2.2F, 0.0F));

        // Side fins (UV: 26..38, 15..19)
        body.addOrReplaceChild("left_fin",
                CubeListBuilder.create()
                        .texOffs(26, 15).addBox(0.0F, -0.5F, -1.5F, 3.0F, 1.0F, 3.0F),
                PartPose.offset(3.3F, 0.8F, -1.0F));
        body.addOrReplaceChild("right_fin",
                CubeListBuilder.create()
                        .texOffs(26, 15).mirror().addBox(-3.0F, -0.5F, -1.5F, 3.0F, 1.0F, 3.0F),
                PartPose.offset(-3.3F, 0.8F, -1.0F));

        // Gently swaying tail (UV: 0..16, 15..23) + tail fin (UV: 16..26, 15..25)
        PartDefinition tail = body.addOrReplaceChild("tail",
                CubeListBuilder.create()
                        .texOffs(0, 15).addBox(-1.5F, -1.5F, 0.0F, 3.0F, 3.0F, 5.0F),
                PartPose.offset(0.0F, 0.0F, 4.8F));
        tail.addOrReplaceChild("tail_fin",
                CubeListBuilder.create()
                        .texOffs(16, 15).addBox(-0.5F, -3.0F, 0.0F, 1.0F, 6.0F, 4.0F),
                PartPose.offset(0.0F, 0.0F, 4.8F));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(
            KelpGrazerEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        float t = ageInTicks * (entity.isInWater() ? 0.16F : 0.28F);
        this.body.y = 21.0F + Mth.sin(t) * 0.35F;
        this.body.xRot = headPitch * Mth.DEG_TO_RAD * 0.35F;
        this.leftFin.zRot = 0.12F + Mth.sin(t) * 0.18F;
        this.rightFin.zRot = -0.12F - Mth.sin(t) * 0.18F;
        this.tail.yRot = Mth.sin(t) * 0.28F;
        this.tailFin.yRot = Mth.sin(t - 0.85F) * 0.40F;
    }
}
