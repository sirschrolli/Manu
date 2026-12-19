package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Eisspinne (3.2.11, seit 1.0 Beta 2 auf dem naturgetreuen Spinnen-Skelett, Knochen siehe SpiderRig) mit Eiskristallen am Hinterleib (crystal_0..4).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class IceSpiderGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private IceSpiderGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(128, 31).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(155, 31).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(234, 31).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(132, 40).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(178, 31).addBox(-2.5F, -1.85F, -2.65F, 5F, 4F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(108, 47).addBox(-2F, -2.3F, -2.15F, 4F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(184, 47).addBox(-1.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(189, 47).addBox(-0.925F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(194, 47).addBox(-0.075F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(199, 47).addBox(0.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(121, 47).addBox(-2F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(128, 47).addBox(0F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(204, 47).addBox(-2.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(209, 47).addBox(1.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(114, 40).addBox(-1F, -0.07F, -1.055F, 2F, 3F, 2F, new CubeDeformation(-0.12F, -0.07F, -0.12F))
                .texOffs(149, 47).addBox(-0.25F, 2.3F, -1.05F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(141, 40).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(150, 40).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(123, 40).addBox(-1F, -0.07F, -1.055F, 2F, 3F, 2F, new CubeDeformation(-0.12F, -0.07F, -0.12F))
                .texOffs(154, 47).addBox(-0.75F, 2.3F, -1.05F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(159, 40).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(168, 40).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(185, 0).addBox(-5.5F, -2.9575F, 2.05F, 11F, 5F, 8F, new CubeDeformation(-0.325F, -0.0505F, -0.436F))
                .texOffs(111, 0).addBox(-3.5F, -4.9575F, 2.05F, 7F, 9F, 8F, new CubeDeformation(-0.395F, -0.4175F, -0.396F))
                .texOffs(33, 0).addBox(-3.5F, -2.9575F, 0.05F, 7F, 5F, 12F, new CubeDeformation(-0.355F, -0.0105F, -0.06F))
                .texOffs(72, 0).addBox(-4.5F, -3.9575F, 1.05F, 9F, 7F, 10F, new CubeDeformation(-0.153F, -0.0707F, -0.0104F))
                .texOffs(224, 0).addBox(-5F, -4.4575F, 3.55F, 10F, 8F, 5F, new CubeDeformation(-0.239F, -0.2441F, -0.0052F))
                .texOffs(142, 0).addBox(-5F, -2.4575F, 0.55F, 10F, 4F, 11F, new CubeDeformation(-0.199F, -0.2854F, 0.0048F))
                .texOffs(0, 0).addBox(-2.5F, -4.4575F, 0.55F, 5F, 8F, 11F, new CubeDeformation(-0.3265F, -0.2041F, -0.0352F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(135, 47).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(142, 47).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 1.785F, 11.99F, -0.4363F, 0F, 0F));
        PartDefinition p_crystal_0 = p_abdomen.addOrReplaceChild("crystal_0", CubeListBuilder.create()
                .texOffs(181, 20).addBox(-1F, -6.2F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(159, 47).addBox(-0.5F, -7.6F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -4.1923F, 5.6F, -0.2443F, 0F, 0F));
        PartDefinition p_crystal_1 = p_abdomen.addOrReplaceChild("crystal_1", CubeListBuilder.create()
                .texOffs(225, 31).addBox(-1F, -4.4F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(164, 47).addBox(-0.5F, -6F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(-2.6F, -3.0358F, 7.6F, -0.4189F, 0F, -0.4189F));
        PartDefinition p_crystal_2 = p_abdomen.addOrReplaceChild("crystal_2", CubeListBuilder.create()
                .texOffs(119, 31).addBox(-1F, -5.1F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(169, 47).addBox(-0.5F, -6.4F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(2.6F, -3.192F, 7F, -0.3491F, 0F, 0.384F));
        PartDefinition p_crystal_3 = p_abdomen.addOrReplaceChild("crystal_3", CubeListBuilder.create()
                .texOffs(52, 40).addBox(-1F, -3.4F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(174, 47).addBox(-0.5F, -5F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(-1.1F, -2.4226F, 10F, -0.733F, 0F, -0.1745F));
        PartDefinition p_crystal_4 = p_abdomen.addOrReplaceChild("crystal_4", CubeListBuilder.create()
                .texOffs(61, 40).addBox(-1F, -3.2F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(179, 47).addBox(-0.5F, -4.6F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(1.5F, -2.936F, 3F, -0.0698F, 0F, 0.2793F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(177, 40).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(29, 20).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.8727F, 0.5585F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(186, 40).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(48, 20).addBox(-1F, -1F, -7.8F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 1.4982F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(195, 31).addBox(-0.5F, -0.5F, -5.752F, 1F, 1F, 6F, new CubeDeformation(-0.025F, -0.025F, -0.248F))
                .texOffs(70, 40).addBox(-0.5F, -0.5F, -9.002F, 1F, 1F, 4F, new CubeDeformation(-0.158F, -0.158F, -0.402F)),
                PartPose.offsetAndRotation(0F, 0F, -7.4F, 0.5264F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(195, 40).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(67, 20).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.8727F, -0.5585F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(204, 40).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(86, 20).addBox(-1F, -1F, -7.8F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 1.4982F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(210, 31).addBox(-0.5F, -0.5F, -5.752F, 1F, 1F, 6F, new CubeDeformation(-0.025F, -0.025F, -0.248F))
                .texOffs(81, 40).addBox(-0.5F, -0.5F, -9.002F, 1F, 1F, 4F, new CubeDeformation(-0.158F, -0.158F, -0.402F)),
                PartPose.offsetAndRotation(0F, 0F, -7.4F, 0.5264F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(213, 40).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(190, 20).addBox(-1F, -1F, -7.2F, 2F, 2F, 6F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.9076F, 1.1868F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(222, 40).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(207, 20).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 1.717F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-0.5F, -0.5F, -4.868F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.132F))
                .texOffs(231, 40).addBox(-0.5F, -0.5F, -7.518F, 1F, 1F, 3F, new CubeDeformation(-0.158F, -0.158F, -0.118F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 0.3774F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(240, 40).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(224, 20).addBox(-1F, -1F, -7.2F, 2F, 2F, 6F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.9076F, -1.1868F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(0, 47).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(0, 31).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 1.717F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(13, 40).addBox(-0.5F, -0.5F, -4.868F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.132F))
                .texOffs(9, 47).addBox(-0.5F, -0.5F, -7.518F, 1F, 1F, 3F, new CubeDeformation(-0.158F, -0.158F, -0.118F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 0.3774F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(18, 47).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(17, 31).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -0.9425F, 1.85F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(27, 47).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(34, 31).addBox(-1F, -1F, -6.8F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 1.8465F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(26, 40).addBox(-0.5F, -0.5F, -4.74F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.26F))
                .texOffs(36, 47).addBox(-0.5F, -0.5F, -7.19F, 1F, 1F, 3F, new CubeDeformation(-0.158F, -0.158F, -0.19F)),
                PartPose.offsetAndRotation(0F, 0F, -6.4F, 0.3177F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(45, 47).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(51, 31).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -0.9425F, -1.85F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(54, 47).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(68, 31).addBox(-1F, -1F, -6.8F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 1.8465F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(39, 40).addBox(-0.5F, -0.5F, -4.74F, 1F, 1F, 5F, new CubeDeformation(-0.025F, -0.025F, -0.26F))
                .texOffs(63, 47).addBox(-0.5F, -0.5F, -7.19F, 1F, 1F, 3F, new CubeDeformation(-0.158F, -0.158F, -0.19F)),
                PartPose.offsetAndRotation(0F, 0F, -6.4F, 0.3177F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(72, 47).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(105, 20).addBox(-1F, -1F, -8.2F, 2F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.8378F, 2.4784F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(81, 47).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(124, 20).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -8F, 1.356F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(85, 31).addBox(-0.5F, -0.5F, -6.508F, 1F, 1F, 7F, new CubeDeformation(-0.025F, -0.025F, -0.492F))
                .texOffs(92, 40).addBox(-0.5F, -0.5F, -9.658F, 1F, 1F, 4F, new CubeDeformation(-0.158F, -0.158F, -0.258F)),
                PartPose.offsetAndRotation(0F, 0F, -7.8F, 0.5987F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(90, 47).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.132F, -0.132F, -0.2F))
                .texOffs(143, 20).addBox(-1F, -1F, -8.2F, 2F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.8378F, -2.4784F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(99, 47).addBox(-1F, -1.024F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.28F, -0.25F))
                .texOffs(162, 20).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -8F, 1.356F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(102, 31).addBox(-0.5F, -0.5F, -6.508F, 1F, 1F, 7F, new CubeDeformation(-0.025F, -0.025F, -0.492F))
                .texOffs(103, 40).addBox(-0.5F, -0.5F, -9.658F, 1F, 1F, 4F, new CubeDeformation(-0.158F, -0.158F, -0.258F)),
                PartPose.offsetAndRotation(0F, 0F, -7.8F, 0.5987F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
