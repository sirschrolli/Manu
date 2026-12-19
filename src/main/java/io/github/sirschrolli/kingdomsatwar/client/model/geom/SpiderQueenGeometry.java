package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Spinnenkönigin (3.3.4, seit 1.0 Beta 2 auf dem naturgetreuen Spinnen-Skelett, Knochen siehe SpiderRig; im Spiel 1,3-fach) mit Krone am Kopf (crown_0..4).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderQueenGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private SpiderQueenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(39, 22).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(102, 37).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(129, 37).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(71, 46).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(0, 54).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(152, 37).addBox(-2.5F, -1.85F, -2.65F, 5F, 4F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(163, 54).addBox(-2F, -2.3F, -2.15F, 4F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(214, 54).addBox(-1.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(219, 54).addBox(-0.925F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(224, 54).addBox(-0.075F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(229, 54).addBox(0.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(176, 54).addBox(-2F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(183, 54).addBox(0F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(234, 54).addBox(-2.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(239, 54).addBox(1.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(239, 46).addBox(-2.5F, -2.35F, -2.65F, 5F, 1F, 3F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(45, 46).addBox(-1.5F, -0.245F, -1.5675F, 3F, 4F, 3F, new CubeDeformation(-0.42F, -0.245F, -0.42F))
                .texOffs(204, 54).addBox(-0.25F, 3.05F, -1.2375F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.325F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(9, 54).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(18, 54).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(58, 46).addBox(-1.5F, -0.245F, -1.5675F, 3F, 4F, 3F, new CubeDeformation(-0.42F, -0.245F, -0.42F))
                .texOffs(209, 54).addBox(-0.75F, 3.05F, -1.2375F, 1F, 2F, 1F, new CubeDeformation(-0.25F, -0.325F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(27, 54).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(36, 54).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_crown_0 = p_head.addOrReplaceChild("crown_0", CubeListBuilder.create()
                .texOffs(92, 46).addBox(-0.5F, -4.2F, -0.5F, 1F, 5F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -2F, -1.3F, -0.1745F, 0F, 0F));
        PartDefinition p_crown_1 = p_head.addOrReplaceChild("crown_1", CubeListBuilder.create()
                .texOffs(229, 46).addBox(-0.5F, -3.35F, -0.5F, 1F, 4F, 1F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offsetAndRotation(-1.5F, -2F, -1F, -0.2443F, 0F, -0.384F));
        PartDefinition p_crown_2 = p_head.addOrReplaceChild("crown_2", CubeListBuilder.create()
                .texOffs(234, 46).addBox(-0.5F, -3.35F, -0.5F, 1F, 4F, 1F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offsetAndRotation(1.5F, -2F, -1F, -0.2443F, 0F, 0.384F));
        PartDefinition p_crown_3 = p_head.addOrReplaceChild("crown_3", CubeListBuilder.create()
                .texOffs(153, 54).addBox(-0.5F, -2.5F, -0.5F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(-2.2F, -2F, -0.2F, -0.3491F, 0F, -0.6632F));
        PartDefinition p_crown_4 = p_head.addOrReplaceChild("crown_4", CubeListBuilder.create()
                .texOffs(158, 54).addBox(-0.5F, -2.5F, -0.5F, 1F, 3F, 1F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(2.2F, -2F, -0.2F, -0.3491F, 0F, 0.6632F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-5.5F, -3.4625F, 2.49F, 11F, 6F, 8F, new CubeDeformation(-0.01F, -0.3375F, -0.1368F))
                .texOffs(119, 0).addBox(-3.5F, -4.9625F, 2.49F, 7F, 9F, 8F, new CubeDeformation(-0.206F, -0.0625F, -0.1768F))
                .texOffs(78, 0).addBox(-3.5F, -3.4625F, -0.01F, 7F, 6F, 13F, new CubeDeformation(-0.166F, -0.2975F, -0.128F))
                .texOffs(35, 0).addBox(-5F, -4.4625F, 0.99F, 10F, 8F, 11F, new CubeDeformation(-0.3884F, -0.2725F, -0.1475F))
                .texOffs(197, 0).addBox(-5.5F, -4.9625F, 3.49F, 11F, 9F, 6F, new CubeDeformation(-0.4492F, -0.4175F, -0.3238F))
                .texOffs(150, 0).addBox(-5.5F, -2.4625F, 0.49F, 11F, 4F, 12F, new CubeDeformation(-0.4092F, -0.1363F, -0.1378F))
                .texOffs(0, 0).addBox(-2.5F, -4.9625F, 0.49F, 5F, 9F, 12F, new CubeDeformation(-0.1942F, -0.3775F, -0.0978F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(190, 54).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(197, 54).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 1.975F, 12.862F, -0.4363F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(97, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(68, 22).addBox(-1F, -1F, -7.95F, 2F, 2F, 7F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.8727F, 0.5585F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(45, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(87, 22).addBox(-1F, -1F, -7.75F, 2F, 2F, 7F, new CubeDeformation(-0.25F, -0.25F, -0.45F)),
                PartPose.offsetAndRotation(0F, 0F, -7.5F, 1.5143F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(220, 22).addBox(-1F, -1F, -5.688F, 2F, 2F, 6F, new CubeDeformation(-0.425F, -0.425F, -0.312F))
                .texOffs(108, 46).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.086F, -0.086F, -0.438F)),
                PartPose.offsetAndRotation(0F, 0F, -7.3F, 0.5103F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(119, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(106, 22).addBox(-1F, -1F, -7.95F, 2F, 2F, 7F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.8727F, -0.5585F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(54, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(125, 22).addBox(-1F, -1F, -7.75F, 2F, 2F, 7F, new CubeDeformation(-0.25F, -0.25F, -0.45F)),
                PartPose.offsetAndRotation(0F, 0F, -7.5F, 1.5143F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(237, 22).addBox(-1F, -1F, -5.688F, 2F, 2F, 6F, new CubeDeformation(-0.425F, -0.425F, -0.312F))
                .texOffs(130, 46).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.086F, -0.086F, -0.438F)),
                PartPose.offsetAndRotation(0F, 0F, -7.3F, 0.5103F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(141, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(0, 37).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.15F, -0.15F, -0.3F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.9076F, 1.1868F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(63, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(17, 37).addBox(-1F, -1F, -6.9F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 1.7192F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(169, 37).addBox(-1F, -1F, -4.836F, 2F, 2F, 5F, new CubeDeformation(-0.425F, -0.425F, -0.164F))
                .texOffs(72, 54).addBox(-0.5F, -0.5F, -7.436F, 1F, 1F, 3F, new CubeDeformation(-0.086F, -0.086F, -0.136F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 0.3752F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(152, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(34, 37).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.15F, -0.15F, -0.3F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.9076F, -1.1868F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(81, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(51, 37).addBox(-1F, -1F, -6.9F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.3F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 1.7192F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(184, 37).addBox(-1F, -1F, -4.836F, 2F, 2F, 5F, new CubeDeformation(-0.425F, -0.425F, -0.164F))
                .texOffs(90, 54).addBox(-0.5F, -0.5F, -7.436F, 1F, 1F, 3F, new CubeDeformation(-0.086F, -0.086F, -0.136F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 0.3752F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(163, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(199, 37).addBox(-1F, -1F, -6.4F, 2F, 2F, 5F, new CubeDeformation(-0.15F, -0.15F, 0F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -0.9425F, 1.85F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(99, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(214, 37).addBox(-1F, -1F, -6.2F, 2F, 2F, 5F, new CubeDeformation(-0.25F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, -6.4F, 1.8766F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(229, 37).addBox(-1F, -1F, -4.676F, 2F, 2F, 5F, new CubeDeformation(-0.425F, -0.425F, -0.324F))
                .texOffs(108, 54).addBox(-0.5F, -0.5F, -7.026F, 1F, 1F, 3F, new CubeDeformation(-0.086F, -0.086F, -0.226F)),
                PartPose.offsetAndRotation(0F, 0F, -6.2F, 0.2876F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(174, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(0, 46).addBox(-1F, -1F, -6.4F, 2F, 2F, 5F, new CubeDeformation(-0.15F, -0.15F, 0F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -0.9425F, -1.85F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(117, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(15, 46).addBox(-1F, -1F, -6.2F, 2F, 2F, 5F, new CubeDeformation(-0.25F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, 0F, -6.4F, 1.8766F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(30, 46).addBox(-1F, -1F, -4.676F, 2F, 2F, 5F, new CubeDeformation(-0.425F, -0.425F, -0.324F))
                .texOffs(126, 54).addBox(-0.5F, -0.5F, -7.026F, 1F, 1F, 3F, new CubeDeformation(-0.086F, -0.086F, -0.226F)),
                PartPose.offsetAndRotation(0F, 0F, -6.2F, 0.2876F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(185, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(144, 22).addBox(-1F, -1F, -8.15F, 2F, 2F, 7F, new CubeDeformation(-0.15F, -0.15F, -0.25F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.8378F, 2.4784F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(135, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(163, 22).addBox(-1F, -1F, -7.95F, 2F, 2F, 7F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, -7.9F, 1.3688F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(68, 37).addBox(-1F, -1F, -5.944F, 2F, 2F, 6F, new CubeDeformation(-0.425F, -0.425F, -0.056F))
                .texOffs(196, 46).addBox(-0.5F, -0.5F, -9.494F, 1F, 1F, 4F, new CubeDeformation(-0.086F, -0.086F, -0.294F)),
                PartPose.offsetAndRotation(0F, 0F, -7.7F, 0.586F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(207, 46).addBox(-1.5F, -1.5F, -1.8F, 3F, 3F, 2F, new CubeDeformation(-0.446F, -0.446F, -0.2F))
                .texOffs(182, 22).addBox(-1F, -1F, -8.15F, 2F, 2F, 7F, new CubeDeformation(-0.15F, -0.15F, -0.25F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.8378F, -2.4784F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(144, 54).addBox(-1F, -1.03F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(201, 22).addBox(-1F, -1F, -7.95F, 2F, 2F, 7F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, -7.9F, 1.3688F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(85, 37).addBox(-1F, -1F, -5.944F, 2F, 2F, 6F, new CubeDeformation(-0.425F, -0.425F, -0.056F))
                .texOffs(218, 46).addBox(-0.5F, -0.5F, -9.494F, 1F, 1F, 4F, new CubeDeformation(-0.086F, -0.086F, -0.294F)),
                PartPose.offsetAndRotation(0F, 0F, -7.7F, 0.586F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
