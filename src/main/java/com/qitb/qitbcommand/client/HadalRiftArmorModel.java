package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class HadalRiftArmorModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation HELMET_LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_rift_helmet"), "main");
    public static final ModelLayerLocation CHEST_LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_rift_chest"), "main");

    public HadalRiftArmorModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createHelmetLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(1.0F), 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");

        // Curved violet-tipped horns using UV region (32, 0) & (40, 0) on layer_1
        head.addOrReplaceChild("left_horn",
                CubeListBuilder.create()
                        .texOffs(32, 0).addBox(-1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F)
                        .texOffs(40, 0).addBox(-0.5F, -7.0F, -0.5F, 1.5F, 3.5F, 1.5F),
                PartPose.offsetAndRotation(4.2F, -8.2F, -0.5F, -0.28F, 0.0F, 0.36F));

        head.addOrReplaceChild("right_horn",
                CubeListBuilder.create()
                        .texOffs(32, 0).mirror().addBox(-1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F)
                        .texOffs(40, 0).mirror().addBox(-1.0F, -7.0F, -0.5F, 1.5F, 3.5F, 1.5F),
                PartPose.offsetAndRotation(-4.2F, -8.2F, -0.5F, -0.28F, 0.0F, -0.36F));

        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition createChestLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(1.0F), 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.getChild("body");
        PartDefinition leftArm = root.getChild("left_arm");
        PartDefinition rightArm = root.getChild("right_arm");

        // Light-purple fin texture lives at UV (48, 0)-(60, 12) on hadal_rift_layer_1.png

        // Back fins going UPWARD toward the head
        body.addOrReplaceChild("back_upper_fin_left",
                CubeListBuilder.create()
                        .texOffs(48, 0).addBox(-0.5F, -7.0F, 0.0F, 1.0F, 7.0F, 4.0F),
                PartPose.offsetAndRotation(1.8F, 2.0F, 2.9F, 0.32F, 0.22F, 0.14F));

        body.addOrReplaceChild("back_upper_fin_right",
                CubeListBuilder.create()
                        .texOffs(48, 0).mirror().addBox(-0.5F, -7.0F, 0.0F, 1.0F, 7.0F, 4.0F),
                PartPose.offsetAndRotation(-1.8F, 2.0F, 2.9F, 0.32F, -0.22F, -0.14F));

        // Back fin going DOWNWARD toward the legs
        body.addOrReplaceChild("back_lower_fin",
                CubeListBuilder.create()
                        .texOffs(48, 0).addBox(-0.5F, 0.0F, 0.0F, 1.0F, 7.5F, 4.5F),
                PartPose.offsetAndRotation(0.0F, 9.2F, 2.8F, -0.35F, 0.0F, 0.0F));

        // Arm fins going UPWARD toward the head (on left & right shoulders/arms)
        leftArm.addOrReplaceChild("left_arm_fin",
                CubeListBuilder.create()
                        .texOffs(48, 0).addBox(0.0F, -6.5F, -1.5F, 1.0F, 6.5F, 3.0F),
                PartPose.offsetAndRotation(3.5F, -1.2F, 0.0F, -0.22F, 0.0F, 0.42F));

        rightArm.addOrReplaceChild("right_arm_fin",
                CubeListBuilder.create()
                        .texOffs(48, 0).mirror().addBox(-1.0F, -6.5F, -1.5F, 1.0F, 6.5F, 3.0F),
                PartPose.offsetAndRotation(-3.5F, -1.2F, 0.0F, -0.22F, 0.0F, -0.42F));

        return LayerDefinition.create(mesh, 64, 32);
    }
}
