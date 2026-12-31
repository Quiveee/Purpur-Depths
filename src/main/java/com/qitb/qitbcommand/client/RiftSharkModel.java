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

    private void resetDynamicAngles() {
        this.body.xRot = 0.0f;
        this.body.yRot = 0.0f;
        this.body.zRot = 0.0f;
        this.jaw.xRot = 0.0f;
        this.jaw.yRot = 0.0f;
        this.jaw.zRot = 0.0f;
        this.tail.xRot = 0.0f;
        this.tail.yRot = 0.0f;
        this.tail.zRot = 0.0f;
        this.tailFin.xRot = -0.18f;
        this.tailFin.yRot = 0.0f;
        this.tailFin.zRot = 0.0f;
        this.leftFin.xRot = 0.0f;
        this.leftFin.yRot = -0.38f;
        this.leftFin.zRot = 0.25f;
        this.rightFin.xRot = 0.0f;
        this.rightFin.yRot = 0.38f;
        this.rightFin.zRot = -0.25f;
    }

    @Override
    public void setupAnim(RiftSharkEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.resetDynamicAngles();

        boolean hunting = entity.getTarget() != null;
        float hunt = hunting ? 1.0f : 0.0f;
        float t = ageInTicks * (hunting ? 0.36f : 0.19f);

        // Body leads; tail segments lag and whip wider through the wave.
        this.body.yRot = Mth.sin(t) * Mth.lerp(hunt, 0.065f, 0.105f);
        this.body.zRot = Mth.sin(t - 0.45f) * Mth.lerp(hunt, 0.025f, 0.055f);
        this.body.xRot = Mth.lerp(hunt, 0.0f, 0.06f)
                + Mth.sin(t * 2.0f - 0.25f) * Mth.lerp(hunt, 0.012f, 0.028f);

        this.tail.yRot = Mth.sin(t - 0.55f) * Mth.lerp(hunt, 0.40f, 0.66f);
        this.tail.zRot = Mth.sin(t - 0.85f) * Mth.lerp(hunt, 0.04f, 0.09f);
        this.tailFin.yRot = Mth.sin(t - 1.25f) * Mth.lerp(hunt, 0.56f, 0.90f);
        this.tailFin.xRot = -0.18f + Mth.sin(t * 2.0f - 0.60f) * Mth.lerp(hunt, 0.03f, 0.07f);

        // Pectoral fins bank into turns and feather with the stroke.
        float bank = Mth.sin(t - 0.35f) * Mth.lerp(hunt, 0.08f, 0.16f);
        float feather = Mth.cos(t * 1.6f - 0.20f) * Mth.lerp(hunt, 0.05f, 0.11f);
        this.leftFin.yRot = -0.38f + bank;
        this.rightFin.yRot = 0.38f + bank;
        this.leftFin.zRot = 0.25f + feather;
        this.rightFin.zRot = -0.25f - feather;
        this.leftFin.xRot = Mth.sin(t * 2.0f) * Mth.lerp(hunt, 0.03f, 0.08f);
        this.rightFin.xRot = Mth.sin(t * 2.0f + 0.35f) * Mth.lerp(hunt, 0.03f, 0.08f);

        // Subtle breathing gape; wider and more aggressive while hunting/lunging.
        float jawBase = Mth.lerp(hunt, 0.07f, 0.27f);
        float jawBreath = Mth.sin(t * 1.15f) * Mth.lerp(hunt, 0.03f, 0.09f);
        this.jaw.xRot = Math.max(0.02f, jawBase + jawBreath);
    }
}
