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

        // Reset dynamic channels so state transitions never retain stale offsets
        this.body.xRot = 0.0F;
        this.body.yRot = 0.0F;
        this.body.zRot = 0.0F;
        this.mantle.xScale = 1.0F;
        this.mantle.yScale = 1.0F;
        this.mantle.zScale = 1.0F;
        for (int i = 0; i < 8; i++) {
            this.tentacleMid[i].zRot = 0.0F;
            this.tentacleTip[i].zRot = 0.0F;
        }

        // Layered organic breathing bob, gentle figure-8 sway & volume-preserving mantle pulse
        float breathRate = exposed ? 0.24F : (enraged ? 0.15F : (shrouded ? 0.075F : 0.095F));
        float breath = Mth.sin(ageInTicks * breathRate) * 0.72F
                + Mth.sin(ageInTicks * breathRate * 0.52F + 1.1F) * 0.28F;
        float bobAmp = exposed ? 0.9F : (enraged ? 1.8F : 1.35F);
        this.body.y = 6.0F + breath * bobAmp;
        this.body.zRot = Mth.sin(ageInTicks * 0.055F) * (enraged ? 0.065F : 0.038F);

        float pulseAmp = exposed ? 0.044F : (enraged ? 0.038F : (shrouded ? 0.018F : 0.026F));
        this.mantle.xScale = 1.0F + breath * pulseAmp;
        this.mantle.zScale = 1.0F + breath * pulseAmp;
        this.mantle.yScale = 1.0F - breath * (pulseAmp * 0.52F);

        float headYawRad = Mth.clamp(netHeadYaw, -40.0F, 40.0F) * ((float) Math.PI / 180.0F) * 0.45F;
        this.mantle.yRot = headYawRad + Mth.sin(ageInTicks * 0.07F) * (enraged ? 0.06F : 0.03F);
        this.mantle.xRot = Mth.sin(ageInTicks * 0.08F) * 0.055F + breath * 0.03F;
        this.mantle.zRot = Mth.cos(ageInTicks * 0.06F) * 0.045F;

        // Lateral wing-fin swimming undulation with lagged feathering roll
        float finBeat = exposed ? 0.14F : (enraged ? 0.48F : 0.30F);
        float finPhase = ageInTicks * speed * 1.28F;
        this.leftFin.yRot = -0.30F + Mth.sin(finPhase) * finBeat;
        this.rightFin.yRot = 0.30F - Mth.sin(finPhase + 0.25F) * finBeat;
        this.leftFin.zRot = -0.25F + Mth.cos(finPhase - 0.55F) * (finBeat * 0.36F);
        this.rightFin.zRot = 0.25F - Mth.cos(finPhase - 0.30F) * (finBeat * 0.36F);

        // Beak mandible flare with staggered organic chitter
        float jawOpen = 0.32F + Mth.sin(ageInTicks * 0.14F) * 0.08F;
        float jawJitter = 0.04F;
        if (atkType == RiftKrakenEntity.ATTACK_PULL || atkType == RiftKrakenEntity.ATTACK_MAELSTROM) {
            jawOpen = 0.98F + Mth.sin(ageInTicks * 0.55F) * 0.20F;
            jawJitter = 0.09F;
        } else if (atkType == RiftKrakenEntity.ATTACK_BARRAGE || atkType == RiftKrakenEntity.ATTACK_SUMMON) {
            jawOpen = 0.76F + Mth.sin(ageInTicks * 0.65F) * 0.22F;
            jawJitter = 0.08F;
        } else if (exposed) {
            jawOpen = 0.82F;
            jawJitter = 0.06F;
        }
        for (int i = 0; i < 4; i++) {
            this.mandibles[i].xRot = jawOpen + Mth.sin(ageInTicks * 0.28F + i * 0.85F) * jawJitter;
        }

        // Exposed / Staggered posture
        if (exposed) {
            this.mantle.xRot = 0.32F + Mth.sin(ageInTicks * 0.55F) * 0.08F;
            this.body.xRot = 0.10F + Mth.cos(ageInTicks * 0.42F) * 0.04F;
            this.body.zRot = Mth.sin(ageInTicks * 0.38F) * 0.11F;
            for (int i = 0; i < 8; i++) {
                float p = ageInTicks * 0.62F + i * 1.18F;
                float quiver = Mth.sin(p) * 0.11F + Mth.sin(p * 1.73F + i) * 0.05F;
                this.tentacleUpper[i].xRot = 1.05F + quiver;
                this.tentacleMid[i].xRot = 0.34F + Mth.sin(p - 0.7F) * 0.12F;
                this.tentacleTip[i].xRot = 0.22F + Mth.sin(p - 1.3F) * 0.15F;
                this.tentacleUpper[i].zRot = Mth.cos(p * 0.7F) * 0.09F;
                this.tentacleMid[i].zRot = Mth.sin(p * 0.9F) * 0.10F;
                this.tentacleTip[i].zRot = Mth.cos(p * 1.1F) * 0.12F;
            }
            return;
        }

        // Ink Shroud cocoon curl
        if (shrouded && atkType == RiftKrakenEntity.ATTACK_NONE) {
            for (int i = 0; i < 8; i++) {
                float phase = ageInTicks * 0.15F + i * 0.88F + (i % 2) * 0.35F;
                float harmonic = Mth.sin(phase * 1.85F - i * 0.5F);
                this.tentacleUpper[i].xRot = 0.08F + Mth.sin(phase) * 0.09F + harmonic * 0.03F;
                this.tentacleMid[i].xRot = -0.58F + Mth.cos(phase - 0.5F) * 0.12F;
                this.tentacleTip[i].xRot = -0.72F + Mth.sin(phase - 1.1F) * 0.11F;
                this.tentacleUpper[i].zRot = Mth.sin(phase * 0.62F) * 0.09F;
                this.tentacleMid[i].zRot = Mth.cos(phase * 0.71F) * 0.08F;
            }
            return;
        }

        // Attack-specific choreography with stronger recoil/sway & staggered multi-wave motion
        switch (atkType) {
            case RiftKrakenEntity.ATTACK_LASH -> {
                float swing = Mth.sin((atkAnim / 28.0F) * (float) Math.PI);
                this.mantle.xRot = -0.34F * swing + Mth.sin(ageInTicks * 0.32F) * 0.05F;
                this.body.xRot = 0.14F * swing;
                this.body.zRot = Mth.sin(ageInTicks * 0.28F) * 0.11F;
                this.mantle.yScale += 0.04F * swing;
                for (int i = 0; i < 8; i++) {
                    float delay = (i % 2 == 0) ? 0.0F : 0.45F;
                    float localSwing = Mth.clamp(Mth.sin((atkAnim / 28.0F) * (float) Math.PI + delay), 0.0F, 1.0F);
                    float wave = ageInTicks * 0.44F + i * 0.96F;
                    float alt = (i % 2 == 0) ? 1.05F : 0.80F;
                    this.tentacleUpper[i].xRot = 0.32F + localSwing * 1.32F * alt;
                    this.tentacleMid[i].xRot = 0.16F - localSwing * 0.48F + Mth.sin(wave - 0.7F) * 0.16F;
                    this.tentacleTip[i].xRot = 0.24F - localSwing * 0.58F + Mth.sin(wave - 1.4F) * 0.22F;
                    this.tentacleUpper[i].zRot = Mth.sin(wave * 0.85F) * 0.26F;
                    this.tentacleMid[i].zRot = Mth.cos(wave * 0.92F - 0.6F) * 0.22F;
                    this.tentacleTip[i].zRot = Mth.sin(wave - 1.2F) * 0.24F;
                }
            }
            case RiftKrakenEntity.ATTACK_PULL -> {
                float suctionPulse = Mth.sin(ageInTicks * 0.38F);
                this.body.xRot = 0.24F + suctionPulse * 0.06F;
                this.body.zRot = Mth.sin(ageInTicks * 0.19F) * 0.09F;
                this.mantle.xRot = -0.14F - suctionPulse * 0.07F;
                this.mantle.xScale += 0.04F * suctionPulse;
                this.mantle.zScale += 0.04F * suctionPulse;
                for (int i = 0; i < 8; i++) {
                    float phase = ageInTicks * 0.38F + i * 0.82F + (i % 2) * 0.36F;
                    float harm = Mth.sin(phase * 1.75F - i * 0.4F);
                    this.tentacleUpper[i].xRot = 1.24F + Mth.sin(phase) * 0.16F + harm * 0.06F;
                    this.tentacleMid[i].xRot = -0.24F + Mth.cos(phase - 0.65F) * 0.18F;
                    this.tentacleTip[i].xRot = -0.38F + Mth.sin(phase - 1.35F) * 0.18F;
                    this.tentacleUpper[i].zRot = Mth.sin(phase * 0.68F) * 0.12F;
                    this.tentacleMid[i].zRot = Mth.cos(phase * 0.78F) * 0.14F;
                }
            }
            case RiftKrakenEntity.ATTACK_MAELSTROM -> {
                this.body.yRot = Mth.sin(ageInTicks * 0.24F) * 0.38F;
                this.body.zRot = Mth.cos(ageInTicks * 0.24F) * 0.12F;
                this.mantle.xRot = -0.16F + Mth.sin(ageInTicks * 0.34F) * 0.10F;
                for (int i = 0; i < 8; i++) {
                    float swirl = ageInTicks * 0.34F + i * 0.785F;
                    float secondary = Mth.sin(swirl * 1.65F + i * 0.6F);
                    this.tentacleUpper[i].xRot = 0.90F + Mth.sin(swirl) * 0.26F + secondary * 0.08F;
                    this.tentacleMid[i].xRot = 0.28F + Mth.cos(swirl - 0.6F) * 0.24F;
                    this.tentacleTip[i].xRot = 0.42F + Mth.sin(swirl - 1.3F) * 0.28F;
                    this.tentacleUpper[i].zRot = 0.42F + Mth.sin(swirl) * 0.26F;
                    this.tentacleMid[i].zRot = 0.18F + Mth.cos(swirl - 0.55F) * 0.24F;
                    this.tentacleTip[i].zRot = Mth.sin(swirl - 1.15F) * 0.28F;
                }
            }
            case RiftKrakenEntity.ATTACK_SLAM -> {
                float slamRatio = atkAnim / 40.0F;
                boolean windup = atkAnim > 18;
                if (windup) {
                    this.mantle.xRot = -0.46F + Mth.sin(ageInTicks * 0.45F) * 0.06F;
                    this.body.xRot = -0.14F;
                    this.body.zRot = Mth.sin(ageInTicks * 0.52F) * 0.07F;
                    this.mantle.yScale = 1.07F;
                    this.mantle.xScale = 0.96F;
                    this.mantle.zScale = 0.96F;
                } else {
                    float impact = 1.0F - Mth.clamp(atkAnim / 18.0F, 0.0F, 1.0F);
                    this.mantle.xRot = 0.42F - impact * 0.12F;
                    this.body.xRot = 0.18F * (1.0F - impact * 0.5F);
                    this.body.zRot = Mth.sin(ageInTicks * 0.95F) * 0.08F * (1.0F - impact);
                    this.mantle.yScale = 0.93F + impact * 0.07F;
                    this.mantle.xScale = 1.06F - impact * 0.06F;
                    this.mantle.zScale = 1.06F - impact * 0.06F;
                }
                for (int i = 0; i < 8; i++) {
                    float offset = i * 0.95F;
                    if (windup) {
                        this.tentacleUpper[i].xRot = 0.10F + Mth.sin(ageInTicks * 0.42F + offset) * 0.15F;
                        this.tentacleMid[i].xRot = 0.28F + Mth.cos(ageInTicks * 0.38F + offset) * 0.12F;
                        this.tentacleTip[i].xRot = 0.32F + Mth.sin(ageInTicks * 0.42F + offset - 0.8F) * 0.14F;
                        this.tentacleUpper[i].zRot = Mth.sin(ageInTicks * 0.35F + offset) * 0.12F;
                    } else {
                        float stagger = (i % 2 == 0) ? 1.0F : 0.90F;
                        this.tentacleUpper[i].xRot = 1.52F * stagger * (0.65F + 0.35F * slamRatio);
                        this.tentacleMid[i].xRot = 0.06F + Mth.sin(ageInTicks * 0.7F + offset) * 0.06F;
                        this.tentacleTip[i].xRot = 0.05F + Mth.cos(ageInTicks * 0.7F + offset) * 0.08F;
                        this.tentacleUpper[i].zRot = Mth.sin(offset) * 0.05F;
                    }
                }
            }
            case RiftKrakenEntity.ATTACK_BARRAGE, RiftKrakenEntity.ATTACK_SUMMON -> {
                float surge = Mth.sin(ageInTicks * 0.46F);
                this.mantle.xRot = -0.26F + surge * 0.12F;
                this.body.xRot = -0.06F - surge * 0.05F;
                this.body.zRot = Mth.cos(ageInTicks * 0.26F) * 0.11F;
                this.mantle.xScale += 0.035F * surge;
                this.mantle.zScale += 0.035F * surge;
                for (int i = 0; i < 8; i++) {
                    float wave = ageInTicks * 0.42F + i * 1.15F + (i % 2) * 0.42F;
                    float ripple = Mth.sin(wave * 1.72F - i * 0.55F);
                    this.tentacleUpper[i].xRot = 0.66F + Mth.sin(wave) * 0.46F + ripple * 0.10F;
                    this.tentacleMid[i].xRot = 0.22F + Mth.cos(wave - 0.55F) * 0.36F;
                    this.tentacleTip[i].xRot = 0.30F + Mth.sin(wave - 1.15F) * 0.42F;
                    this.tentacleUpper[i].zRot = Mth.cos(wave * 0.68F) * 0.22F;
                    this.tentacleMid[i].zRot = Mth.sin(wave * 0.78F - 0.5F) * 0.18F;
                    this.tentacleTip[i].zRot = Mth.cos(wave * 0.88F - 1.0F) * 0.20F;
                }
            }
            default -> {
                // Hypnotic multi-wave idle tentacle undulation with unique per-arm phase offsets
                for (int i = 0; i < 8; i++) {
                    boolean primary = (i % 2 == 0);
                    float armOffset = i * 0.94F + (primary ? 0.0F : 0.46F);
                    float armSpeed = speed * (primary ? 1.0F : 1.13F);
                    float p1 = ageInTicks * armSpeed + armOffset;
                    float p2 = ageInTicks * (armSpeed * 1.68F) - armOffset * 0.7F;
                    float amp = primary ? 0.25F : 0.19F;

                    float wUpper = 0.68F * Mth.sin(p1) + 0.32F * Mth.sin(p2);
                    float wMid = 0.64F * Mth.sin(p1 - 0.82F) + 0.36F * Mth.sin(p2 - 0.95F);
                    float wTip = 0.60F * Mth.sin(p1 - 1.68F) + 0.40F * Mth.sin(p2 - 1.85F);

                    this.tentacleUpper[i].xRot = 0.48F + wUpper * amp;
                    this.tentacleMid[i].xRot = 0.32F + wMid * (amp * 1.28F);
                    this.tentacleTip[i].xRot = 0.42F + wTip * (amp * 1.52F);

                    // Out-of-plane ribbon sway for graceful underwater flow
                    this.tentacleUpper[i].zRot = Mth.cos(p1 * 0.67F + i * 0.5F) * 0.13F;
                    this.tentacleMid[i].zRot = Mth.sin(p1 * 0.73F - 0.65F) * 0.14F;
                    this.tentacleTip[i].zRot = Mth.cos(p1 * 0.81F - 1.35F) * 0.16F;
                }
            }
        }
    }
}
