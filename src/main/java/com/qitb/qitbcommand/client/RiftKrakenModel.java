package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Custom eldritch deep-sea Kraken boss model (128x128 UV atlas):
 *  - Sculpted armored multi-tiered mantle with crest horns & dorsal rift spines
 *  - Undulating scalloped lateral wing-fins
 *  - Heavy predatory brow, 4 glowing eyes, and an embedded Rift Core chest crystal
 *  - 4 articulated snapping beak mandibles
 *  - 8 articulated 3-segment radial tentacles (4 long whip arms + 4 curled grapple arms)
 */
public class RiftKrakenModel extends HierarchicalModel<RiftKrakenEntity> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_kraken"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart mantle;
    private final ModelPart leftFin;
    private final ModelPart rightFin;
    private final ModelPart[] mandibles = new ModelPart[4];
    private final ModelPart[] tentacleUpper = new ModelPart[8];
    private final ModelPart[] tentacleMid = new ModelPart[8];
    private final ModelPart[] tentacleTip = new ModelPart[8];

    public RiftKrakenModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.mantle = this.body.getChild("mantle");
        this.leftFin = this.mantle.getChild("left_fin");
        this.rightFin = this.mantle.getChild("right_fin");

        ModelPart beakHub = this.body.getChild("beak_hub");
        for (int i = 0; i < 4; i++) {
            this.mandibles[i] = beakHub.getChild("mandible_" + i);
        }

        for (int i = 0; i < 8; i++) {
            this.tentacleUpper[i] = this.body.getChild("tentacle_upper_" + i);
            this.tentacleMid[i] = this.tentacleUpper[i].getChild("tentacle_mid_" + i);
            this.tentacleTip[i] = this.tentacleMid[i].getChild("tentacle_tip_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootPart = mesh.getRoot();

        // Master body pivot centered slightly above vanilla ground reference
        PartDefinition body = rootPart.addOrReplaceChild("body",
                CubeListBuilder.create()
                        // Muscular armored tentacle collar
                        .texOffs(0, 59).addBox(-9.5F, -2.0F, -9.5F, 19.0F, 6.0F, 19.0F),
                PartPose.offset(0.0F, 6.0F, 0.0F));

        // Sculpted multi-tiered armored mantle
        PartDefinition mantle = body.addOrReplaceChild("mantle",
                CubeListBuilder.create()
                        // Lower brow & eye band (faces -Z)
                        .texOffs(0, 0).addBox(-9.0F, -12.0F, -9.0F, 18.0F, 11.0F, 18.0F)
                        // Heavy overhanging predatory brow ridge
                        .texOffs(72, 0).addBox(-9.5F, -10.5F, -10.6F, 19.0F, 3.0F, 3.0F)
                        // Embedded glowing chest/face Rift Core plate
                        .texOffs(104, 48).addBox(-2.5F, -6.5F, -9.6F, 5.0F, 5.0F, 1.5F)
                        // Wide armored mid-hood
                        .texOffs(0, 29).addBox(-10.5F, -22.0F, -8.5F, 21.0F, 11.0F, 19.0F, new CubeDeformation(0.2F))
                        // Tapered upper dome
                        .texOffs(0, 84).addBox(-7.5F, -30.0F, -6.0F, 15.0F, 9.0F, 15.0F)
                        // Swept pointed abyssal crown apex
                        .texOffs(80, 29).addBox(-4.5F, -37.0F, -2.5F, 9.0F, 8.0F, 11.0F)
                        .texOffs(80, 48).addBox(-2.5F, -42.0F, 1.5F, 5.0F, 6.0F, 7.0F),
                PartPose.offset(0.0F, -1.5F, 0.0F));

        // 4 Swept crown horns flanking the head crest
        mantle.addOrReplaceChild("horn_front_left",
                CubeListBuilder.create().texOffs(104, 55).addBox(-1.5F, -11.0F, -1.5F, 3.0F, 11.0F, 3.5F),
                PartPose.offsetAndRotation(7.5F, -21.0F, -5.0F, -0.55F, 0.15F, 0.42F));
        mantle.addOrReplaceChild("horn_front_right",
                CubeListBuilder.create().texOffs(104, 55).mirror().addBox(-1.5F, -11.0F, -1.5F, 3.0F, 11.0F, 3.5F),
                PartPose.offsetAndRotation(-7.5F, -21.0F, -5.0F, -0.55F, -0.15F, -0.42F));
        mantle.addOrReplaceChild("horn_back_left",
                CubeListBuilder.create().texOffs(76, 61).addBox(-1.5F, -14.0F, -2.0F, 3.0F, 14.0F, 4.0F),
                PartPose.offsetAndRotation(6.5F, -26.0F, 6.0F, -0.78F, -0.25F, 0.35F));
        mantle.addOrReplaceChild("horn_back_right",
                CubeListBuilder.create().texOffs(76, 61).mirror().addBox(-1.5F, -14.0F, -2.0F, 3.0F, 14.0F, 4.0F),
                PartPose.offsetAndRotation(-6.5F, -26.0F, 6.0F, -0.78F, 0.25F, -0.35F));

        // Dorsal ridged chitin spine plates running up the back
        mantle.addOrReplaceChild("dorsal_spine_low",
                CubeListBuilder.create().texOffs(90, 61).addBox(-1.5F, -6.0F, 0.0F, 3.0F, 11.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, -11.0F, 9.2F, -0.18F, 0.0F, 0.0F));
        mantle.addOrReplaceChild("dorsal_spine_mid",
                CubeListBuilder.create().texOffs(56, 108).addBox(-1.2F, -6.0F, 0.0F, 2.4F, 10.0F, 5.5F),
                PartPose.offsetAndRotation(0.0F, -23.0F, 8.8F, -0.38F, 0.0F, 0.0F));
        mantle.addOrReplaceChild("dorsal_spine_top",
                CubeListBuilder.create().texOffs(108, 70).addBox(-1.0F, -5.0F, 0.0F, 2.0F, 8.0F, 4.5F),
                PartPose.offsetAndRotation(0.0F, -33.0F, 7.6F, -0.58F, 0.0F, 0.0F));

        // Undulating scalloped lateral wing-fins
        mantle.addOrReplaceChild("left_fin",
                CubeListBuilder.create()
                        .texOffs(72, 6).addBox(0.0F, -7.0F, -3.5F, 11.0F, 14.0F, 2.0F)
                        .texOffs(98, 6).addBox(9.0F, -5.0F, -3.0F, 6.0F, 10.0F, 1.5F),
                PartPose.offsetAndRotation(9.2F, -19.5F, 2.5F, 0.12F, -0.32F, -0.25F));
        mantle.addOrReplaceChild("right_fin",
                CubeListBuilder.create()
                        .texOffs(72, 6).mirror().addBox(-11.0F, -7.0F, -3.5F, 11.0F, 14.0F, 2.0F)
                        .texOffs(98, 6).mirror().addBox(-15.0F, -5.0F, -3.0F, 6.0F, 10.0F, 1.5F),
                PartPose.offsetAndRotation(-9.2F, -19.5F, 2.5F, 0.12F, 0.32F, 0.25F));

        // 4 snapping chitinous beak mandibles tucked under the collar
        PartDefinition beakHub = body.addOrReplaceChild("beak_hub",
                CubeListBuilder.create()
                        .texOffs(60, 84).addBox(-4.5F, 0.0F, -4.5F, 9.0F, 3.0F, 9.0F),
                PartPose.offset(0.0F, 3.0F, 0.0F));
        for (int i = 0; i < 4; i++) {
            float ang = (float) (Math.PI * 0.25D + i * Math.PI * 0.5D);
            beakHub.addOrReplaceChild("mandible_" + i,
                    CubeListBuilder.create()
                            .texOffs(96, 84).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F)
                            .texOffs(108, 84).addBox(-1.0F, 5.5F, -2.5F, 2.0F, 3.0F, 2.5F),
                    PartPose.offsetAndRotation(Mth.cos(ang) * 3.8F, 2.0F, Mth.sin(ang) * 3.8F, 0.45F, -ang + (float) Math.PI * 0.5F, 0.0F));
        }

        // 8 Articulated 3-segment tentacles (alternating long whip arms & curled grapple arms)
        for (int i = 0; i < 8; i++) {
            boolean primary = (i % 2 == 0);
            float angle = (float) (Math.PI * 2.0D * i / 8.0D) + (float) (Math.PI / 8.0D);
            float rx = Mth.cos(angle) * 8.4F;
            float rz = Mth.sin(angle) * 8.4F;

            float upperLen = primary ? 13.0F : 10.5F;
            float midLen = primary ? 12.0F : 9.5F;
            float tipLen = primary ? 10.0F : 8.0F;

            PartDefinition upper = body.addOrReplaceChild("tentacle_upper_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 108).addBox(-2.2F, 0.0F, -2.2F, 4.4F, upperLen, 4.4F),
                    PartPose.offsetAndRotation(rx, 2.0F, rz, 0.5F, -angle + (float) Math.PI * 0.5F, 0.0F));

            PartDefinition mid = upper.addOrReplaceChild("tentacle_mid_" + i,
                    CubeListBuilder.create()
                            .texOffs(20, 108).addBox(-1.6F, 0.0F, -1.6F, 3.2F, midLen, 3.2F),
                    PartPose.offsetAndRotation(0.0F, upperLen - 1.0F, 0.0F, 0.42F, 0.0F, 0.0F));

            mid.addOrReplaceChild("tentacle_tip_" + i,
                    CubeListBuilder.create()
                            .texOffs(36, 108).addBox(-1.0F, 0.0F, -1.0F, 2.0F, tipLen, 2.0F)
                            // Flared barb near tip
                            .texOffs(44, 108).addBox(-1.6F, tipLen * 0.55F, -0.6F, 3.2F, 2.5F, 1.2F),
                    PartPose.offsetAndRotation(0.0F, midLen - 0.8F, 0.0F, 0.55F, 0.0F, 0.0F));
        }

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(RiftKrakenEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        int atkType = entity.getAttackType();
        int atkAnim = entity.getAttackAnim();
        boolean shrouded = entity.isShrouded();
        boolean exposed = entity.isExposed();
        boolean enraged = entity.isEnraged();

        float speed = enraged ? 0.22F : 0.12F;

        // Breathing mantle & gentle body sway
        this.body.y = 6.0F + Mth.sin(ageInTicks * 0.09F) * 1.4F;
        this.body.xRot = 0.0F;
        this.body.zRot = 0.0F;

        float headYawRad = Mth.clamp(netHeadYaw, -40.0F, 40.0F) * ((float) Math.PI / 180.0F) * 0.45F;
        this.mantle.yRot = headYawRad;
        this.mantle.xRot = Mth.sin(ageInTicks * 0.08F) * 0.05F;
        this.mantle.zRot = Mth.cos(ageInTicks * 0.06F) * 0.04F;

        // Lateral wing-fin swimming undulation
        float finBeat = exposed ? 0.12F : (enraged ? 0.45F : 0.28F);
        this.leftFin.yRot = -0.30F + Mth.sin(ageInTicks * speed * 1.3F) * finBeat;
        this.rightFin.yRot = 0.30F - Mth.sin(ageInTicks * speed * 1.3F) * finBeat;

        // Beak mandible flare
        float jawOpen = 0.32F + Mth.sin(ageInTicks * 0.14F) * 0.08F;
        if (atkType == RiftKrakenEntity.ATTACK_PULL || atkType == RiftKrakenEntity.ATTACK_MAELSTROM) {
            jawOpen = 0.95F + Mth.sin(ageInTicks * 0.55F) * 0.18F;
        } else if (atkType == RiftKrakenEntity.ATTACK_BARRAGE) {
            jawOpen = 0.72F + Mth.sin(ageInTicks * 0.65F) * 0.22F;
        } else if (exposed) {
            jawOpen = 0.80F;
        }
        for (int i = 0; i < 4; i++) {
            this.mandibles[i].xRot = jawOpen;
        }

        // Exposed / Staggered posture
        if (exposed) {
            this.mantle.xRot = 0.28F + Mth.sin(ageInTicks * 0.55F) * 0.06F;
            this.body.zRot = Mth.sin(ageInTicks * 0.35F) * 0.08F;
            for (int i = 0; i < 8; i++) {
                float quiver = Mth.sin(ageInTicks * 0.65F + i * 1.3F) * 0.12F;
                this.tentacleUpper[i].xRot = 1.05F + quiver;
                this.tentacleMid[i].xRot = 0.35F + quiver * 0.8F;
                this.tentacleTip[i].xRot = 0.22F;
                this.tentacleUpper[i].zRot = 0.0F;
            }
            return;
        }

        // Ink Shroud cocoon curl
        if (shrouded && atkType == RiftKrakenEntity.ATTACK_NONE) {
            for (int i = 0; i < 8; i++) {
                float phase = ageInTicks * 0.16F + i * 0.78F;
                this.tentacleUpper[i].xRot = 0.08F + Mth.sin(phase) * 0.10F;
                this.tentacleMid[i].xRot = -0.58F + Mth.cos(phase) * 0.12F;
                this.tentacleTip[i].xRot = -0.72F;
                this.tentacleUpper[i].zRot = Mth.sin(phase * 0.6F) * 0.08F;
            }
            return;
        }

        // Attack-specific choreography
        switch (atkType) {
            case RiftKrakenEntity.ATTACK_LASH -> {
                float swing = Mth.sin((atkAnim / 28.0F) * (float) Math.PI);
                this.mantle.xRot = -0.22F * swing;
                for (int i = 0; i < 8; i++) {
                    float alt = (i % 2 == 0) ? 1.0F : 0.78F;
                    this.tentacleUpper[i].xRot = 0.35F + swing * 1.25F * alt;
                    this.tentacleMid[i].xRot = 0.15F - swing * 0.45F;
                    this.tentacleTip[i].xRot = 0.25F - swing * 0.55F;
                    this.tentacleUpper[i].zRot = Mth.sin(ageInTicks * 0.45F + i) * 0.22F;
                }
            }
            case RiftKrakenEntity.ATTACK_PULL -> {
                this.body.xRot = 0.16F;
                for (int i = 0; i < 8; i++) {
                    float phase = ageInTicks * 0.4F + i * 0.6F;
                    this.tentacleUpper[i].xRot = 1.22F + Mth.sin(phase) * 0.15F;
                    this.tentacleMid[i].xRot = -0.22F + Mth.cos(phase) * 0.15F;
                    this.tentacleTip[i].xRot = -0.35F;
                    this.tentacleUpper[i].zRot = 0.0F;
                }
            }
            case RiftKrakenEntity.ATTACK_MAELSTROM -> {
                this.body.yRot = Mth.sin(ageInTicks * 0.22F) * 0.25F;
                for (int i = 0; i < 8; i++) {
                    float swirl = ageInTicks * 0.32F + i * 0.785F;
                    this.tentacleUpper[i].xRot = 0.92F + Mth.sin(swirl) * 0.25F;
                    this.tentacleMid[i].xRot = 0.28F + Mth.cos(swirl) * 0.22F;
                    this.tentacleTip[i].xRot = 0.45F;
                    this.tentacleUpper[i].zRot = 0.38F + Mth.sin(swirl) * 0.22F;
                }
            }
            case RiftKrakenEntity.ATTACK_SLAM -> {
                float slamRatio = atkAnim / 40.0F;
                boolean windup = atkAnim > 18;
                this.mantle.xRot = windup ? -0.35F : 0.30F;
                for (int i = 0; i < 8; i++) {
                    if (windup) {
                        this.tentacleUpper[i].xRot = 0.15F + Mth.sin(ageInTicks * 0.4F + i) * 0.12F;
                        this.tentacleMid[i].xRot = 0.25F;
                        this.tentacleTip[i].xRot = 0.30F;
                    } else {
                        this.tentacleUpper[i].xRot = 1.48F * (0.6F + 0.4F * slamRatio);
                        this.tentacleMid[i].xRot = 0.06F;
                        this.tentacleTip[i].xRot = 0.04F;
                    }
                    this.tentacleUpper[i].zRot = 0.0F;
                }
            }
            case RiftKrakenEntity.ATTACK_BARRAGE, RiftKrakenEntity.ATTACK_SUMMON -> {
                this.mantle.xRot = -0.18F + Mth.sin(ageInTicks * 0.45F) * 0.08F;
                for (int i = 0; i < 8; i++) {
                    float wave = ageInTicks * 0.42F + i * 1.15F;
                    this.tentacleUpper[i].xRot = 0.68F + Mth.sin(wave) * 0.48F;
                    this.tentacleMid[i].xRot = 0.22F + Mth.cos(wave) * 0.35F;
                    this.tentacleTip[i].xRot = 0.32F + Mth.sin(wave - 0.8F) * 0.38F;
                    this.tentacleUpper[i].zRot = Mth.cos(wave * 0.7F) * 0.18F;
                }
            }
            default -> {
                // Hypnotic idle cascading tentacle wave
                this.body.yRot = 0.0F;
                for (int i = 0; i < 8; i++) {
                    float phase = ageInTicks * speed + i * 0.85F;
                    float amp = (i % 2 == 0) ? 0.24F : 0.18F;
                    this.tentacleUpper[i].xRot = 0.48F + Mth.sin(phase) * amp;
                    this.tentacleUpper[i].zRot = Mth.cos(phase * 0.7F) * 0.12F;
                    this.tentacleMid[i].xRot = 0.32F + Mth.sin(phase - 0.85F) * (amp * 1.25F);
                    this.tentacleTip[i].xRot = 0.42F + Mth.sin(phase - 1.65F) * (amp * 1.45F);
                }
            }
        }
    }
}
