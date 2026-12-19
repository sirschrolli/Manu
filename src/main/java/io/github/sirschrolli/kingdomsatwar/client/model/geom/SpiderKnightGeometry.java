package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Spinnenritters (3.3.4, seit 1.0 Beta 2 auf dem naturgetreuen Spinnen-Skelett ohne Kopfteil, Knochen siehe SpiderRig) mit dem Oberkörper eines Ritters (torso) mit Helm (helm, <seite>_horn), Lanze (lance) rechts und Schild (shield) links.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderKnightGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private SpiderKnightGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(136, 26).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(85, 51).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(112, 51).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(0, 60).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(237, 60).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(21, 60).addBox(-3F, -0.7F, -2.45F, 6F, 3F, 3F, new CubeDeformation(-0.4F, -0.3F, -0.45F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(209, 60).addBox(-1F, -0.07F, -1.055F, 2F, 3F, 2F, new CubeDeformation(-0.12F, -0.07F, -0.12F))
                .texOffs(167, 67).addBox(-0.25F, 2.3F, -1.05F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(246, 60).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(0, 67).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(218, 60).addBox(-1F, -0.07F, -1.055F, 2F, 3F, 2F, new CubeDeformation(-0.12F, -0.07F, -0.12F))
                .texOffs(172, 67).addBox(-0.75F, 2.3F, -1.05F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.45F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(9, 67).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(18, 67).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-6F, -3.4625F, 2.325F, 12F, 6F, 8F, new CubeDeformation(-0.375F, -0.3375F, -0.234F))
                .texOffs(124, 0).addBox(-3.5F, -4.9625F, 2.325F, 7F, 9F, 8F, new CubeDeformation(-0.125F, -0.0625F, -0.274F))
                .texOffs(83, 0).addBox(-3.5F, -3.4625F, -0.175F, 7F, 6F, 13F, new CubeDeformation(-0.085F, -0.2975F, -0.29F))
                .texOffs(40, 0).addBox(-5F, -4.4625F, 0.825F, 10F, 8F, 11F, new CubeDeformation(-0.275F, -0.2725F, -0.2836F))
                .texOffs(221, 0).addBox(-5.5F, -4.9625F, 3.325F, 11F, 9F, 6F, new CubeDeformation(-0.285F, -0.4175F, -0.3918F))
                .texOffs(174, 0).addBox(-5.5F, -2.4625F, 0.325F, 11F, 4F, 12F, new CubeDeformation(-0.325F, -0.1363F, -0.2868F))
                .texOffs(5, 0).addBox(-2.5F, -4.9625F, 0.325F, 5F, 9F, 12F, new CubeDeformation(-0.1375F, -0.3775F, -0.2468F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(153, 67).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(160, 67).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 1.975F, 12.535F, -0.4363F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(77, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(186, 26).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.125F, -0.125F, -0.4F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.8727F, 0.5585F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(27, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(205, 26).addBox(-1F, -1F, -7.8F, 2F, 2F, 7F, new CubeDeformation(-0.225F, -0.225F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 1.4837F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(156, 41).addBox(-1F, -1F, -5.752F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.248F))
                .texOffs(88, 60).addBox(-0.5F, -0.5F, -9.002F, 1F, 1F, 4F, new CubeDeformation(-0.068F, -0.068F, -0.402F)),
                PartPose.offsetAndRotation(0F, 0F, -7.4F, 0.5409F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(99, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(224, 26).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.125F, -0.125F, -0.4F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.8727F, -0.5585F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(36, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(0, 41).addBox(-1F, -1F, -7.8F, 2F, 2F, 7F, new CubeDeformation(-0.225F, -0.225F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -7.6F, 1.4837F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(173, 41).addBox(-1F, -1F, -5.752F, 2F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.248F))
                .texOffs(110, 60).addBox(-0.5F, -0.5F, -9.002F, 1F, 1F, 4F, new CubeDeformation(-0.068F, -0.068F, -0.402F)),
                PartPose.offsetAndRotation(0F, 0F, -7.4F, 0.5409F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(121, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(190, 41).addBox(-1F, -1F, -7.2F, 2F, 2F, 6F, new CubeDeformation(-0.125F, -0.125F, -0.2F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.9076F, 1.1868F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(45, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(207, 41).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.225F, -0.225F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 1.6985F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(169, 51).addBox(-1F, -1F, -4.868F, 2F, 2F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.132F))
                .texOffs(54, 67).addBox(-0.5F, -0.5F, -7.518F, 1F, 1F, 3F, new CubeDeformation(-0.068F, -0.068F, -0.118F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 0.3959F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(132, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(224, 41).addBox(-1F, -1F, -7.2F, 2F, 2F, 6F, new CubeDeformation(-0.125F, -0.125F, -0.2F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.9076F, -1.1868F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(63, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(0, 51).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.225F, -0.225F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 1.6985F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(184, 51).addBox(-1F, -1F, -4.868F, 2F, 2F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.132F))
                .texOffs(72, 67).addBox(-0.5F, -0.5F, -7.518F, 1F, 1F, 3F, new CubeDeformation(-0.068F, -0.068F, -0.118F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 0.3959F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(143, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(17, 51).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.125F, -0.125F, -0.4F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -0.9425F, 1.85F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(81, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(34, 51).addBox(-1F, -1F, -6.8F, 2F, 2F, 6F, new CubeDeformation(-0.225F, -0.225F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 1.8247F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(199, 51).addBox(-1F, -1F, -4.74F, 2F, 2F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.26F))
                .texOffs(90, 67).addBox(-0.5F, -0.5F, -7.19F, 1F, 1F, 3F, new CubeDeformation(-0.068F, -0.068F, -0.19F)),
                PartPose.offsetAndRotation(0F, 0F, -6.4F, 0.3395F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(154, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(51, 51).addBox(-1F, -1F, -7F, 2F, 2F, 6F, new CubeDeformation(-0.125F, -0.125F, -0.4F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -0.9425F, -1.85F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(99, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(68, 51).addBox(-1F, -1F, -6.8F, 2F, 2F, 6F, new CubeDeformation(-0.225F, -0.225F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 1.8247F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(214, 51).addBox(-1F, -1F, -4.74F, 2F, 2F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.26F))
                .texOffs(108, 67).addBox(-0.5F, -0.5F, -7.19F, 1F, 1F, 3F, new CubeDeformation(-0.068F, -0.068F, -0.19F)),
                PartPose.offsetAndRotation(0F, 0F, -6.4F, 0.3395F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(165, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(19, 41).addBox(-1F, -1F, -8.2F, 2F, 2F, 7F, new CubeDeformation(-0.125F, -0.125F, -0.2F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.8378F, 2.4784F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(117, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(38, 41).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.225F, -0.225F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -8F, 1.3432F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(57, 41).addBox(-1F, -1F, -6.508F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.492F))
                .texOffs(176, 60).addBox(-0.5F, -0.5F, -9.658F, 1F, 1F, 4F, new CubeDeformation(-0.068F, -0.068F, -0.258F)),
                PartPose.offsetAndRotation(0F, 0F, -7.8F, 0.6116F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(187, 60).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.415F, -0.415F, -0.2F))
                .texOffs(76, 41).addBox(-1F, -1F, -8.2F, 2F, 2F, 7F, new CubeDeformation(-0.125F, -0.125F, -0.2F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.8378F, -2.4784F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(126, 67).addBox(-1F, -1.031F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.25F))
                .texOffs(95, 41).addBox(-1F, -1F, -8F, 2F, 2F, 7F, new CubeDeformation(-0.225F, -0.225F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -8F, 1.3432F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(114, 41).addBox(-1F, -1F, -6.508F, 2F, 2F, 7F, new CubeDeformation(-0.4F, -0.4F, -0.492F))
                .texOffs(198, 60).addBox(-0.5F, -0.5F, -9.658F, 1F, 1F, 4F, new CubeDeformation(-0.068F, -0.068F, -0.258F)),
                PartPose.offsetAndRotation(0F, 0F, -7.8F, 0.6116F, 0F, 0F));
        PartDefinition p_torso = p_body.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(133, 41).addBox(-3F, -2F, -2.5F, 6F, 3F, 5F, new CubeDeformation(-0.2F, -0.4F, -0.3F))
                .texOffs(41, 26).addBox(-3.5F, -8.2F, -2F, 7F, 7F, 4F, new CubeDeformation(-0.1F, -0.2F, 0F))
                .texOffs(40, 60).addBox(-3F, -7.9F, -2.7F, 6F, 5F, 1F, new CubeDeformation(0F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, -1.3F, -2F, -0.1047F, 0F, 0F));
        PartDefinition p_helm = p_torso.addOrReplaceChild("helm", CubeListBuilder.create()
                .texOffs(165, 26).addBox(-2.5F, -5F, -2.5F, 5F, 5F, 5F, new CubeDeformation(-0.1F, 0F, 0F))
                .texOffs(229, 51).addBox(-0.5F, -6.5F, -2.6F, 1F, 2F, 5F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offset(0F, -8F, 0F));
        PartDefinition p_right_horn = p_helm.addOrReplaceChild("right_horn", CubeListBuilder.create()
                .texOffs(227, 60).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.3F, -0.05F))
                .texOffs(177, 67).addBox(-0.5F, -4.9F, 0.1F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-1.9F, -4.4F, 0.2F, 0.4189F, 0F, -0.5934F));
        PartDefinition p_left_horn = p_helm.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(232, 60).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.3F, -0.05F))
                .texOffs(182, 67).addBox(-0.5F, -4.9F, 0.1F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(1.9F, -4.4F, 0.2F, 0.4189F, 0F, 0.5934F));
        PartDefinition p_right_arm = p_torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(110, 26).addBox(-1.5F, -0.9F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(135, 51).addBox(-2F, -1.7F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.4F))
                .texOffs(135, 67).addBox(-1F, 6.4F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(-4.4F, -7F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_lance = p_right_arm.addOrReplaceChild("lance", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -16F, -0.5F, 1F, 24F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(55, 60).addBox(-1F, -19.8F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(187, 67).addBox(-2F, -17.5F, -0.5F, 4F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(64, 60).addBox(-1.5F, -3.4F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 7.2F, -0.2F, 1.2217F, 0F, 0F));
        PartDefinition p_left_arm = p_torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(123, 26).addBox(-1.5F, -0.9F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(152, 51).addBox(-2F, -1.7F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.4F))
                .texOffs(144, 67).addBox(-1F, 6.4F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(4.4F, -7F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_shield = p_left_arm.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(155, 0).addBox(0F, -4.5F, -4F, 1F, 9F, 8F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(64, 26).addBox(-0.3F, -5F, -5F, 1F, 1F, 10F, new CubeDeformation(0F, -0.2F, -0.4F))
                .texOffs(87, 26).addBox(-0.3F, 4F, -5F, 1F, 1F, 10F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(1.4F, 3.6F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
