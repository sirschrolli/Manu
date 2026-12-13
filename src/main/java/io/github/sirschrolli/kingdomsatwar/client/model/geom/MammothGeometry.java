package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Mammuts (3.4.4): Leib mit Buckel, Rückenlinie, zottiger Brust und Fellschurz (body), Kopf mit Schopf und Ohren (head, ear_l, ear_r), Rüssel in drei Gliedern (trunk, trunk_mid, trunk_tip), Stoßzähne (tusk_<seite>, tusk_<seite>_mid, tusk_<seite>_tip), Schwanz (tail), Sattel mit Decke und zwei Sitzen (saddle), Packtaschen (bags), Beine (<seite>_front_leg, <seite>_hind_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MammothGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private MammothGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(125, 0).addBox(-11.5F, -24F, -18F, 23F, 28F, 17F)
                .texOffs(0, 47).addBox(-11F, -20.75F, -2F, 22F, 25F, 11F, new CubeDeformation(0F, -0.21F, 0F))
                .texOffs(67, 47).addBox(-10.5F, -17F, 8F, 21F, 21F, 11F)
                .texOffs(159, 139).addBox(-8.5F, -27.25F, -16F, 17F, 4F, 13F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 175).addBox(-7F, -23.75F, -4F, 14F, 4F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 0).addBox(-12.5F, 2F, -18.6F, 25F, 9F, 37F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(111, 84).addBox(-11F, -18F, -19.5F, 22F, 24F, 2F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(164, 189).addBox(-11F, 4F, -19.5F, 22F, 8F, 2F, new CubeDeformation(0.04F, 0F, -0.26F)),
                PartPose.offset(0F, 2F, 2F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(132, 47).addBox(-8F, -11F, -11F, 16F, 17F, 12F)
                .texOffs(67, 159).addBox(-7F, -14.5F, -10.5F, 14F, 4F, 11F)
                .texOffs(77, 202).addBox(-5F, -16.3F, -8.5F, 10F, 2F, 7F)
                .texOffs(95, 213).addBox(-8F, -11.4F, -11.7F, 16F, 3F, 1F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(62, 114).addBox(-9.3F, -5F, -9.85F, 2F, 12F, 10F, new CubeDeformation(-0.3F, 0F, -0.25F))
                .texOffs(87, 114).addBox(7.3F, -5F, -9.85F, 2F, 12F, 10F, new CubeDeformation(-0.3F, 0F, -0.25F))
                .texOffs(0, 202).addBox(-4.5F, 0F, -13.2F, 9F, 7F, 3F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(232, 202).addBox(-2.5F, 6F, -9.5F, 5F, 2F, 4F)
                .texOffs(69, 213).addBox(5.6F, -4.7F, -11.6F, 3F, 2F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(82, 213).addBox(-8.6F, -4.7F, -11.6F, 3F, 2F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(163, 202).addBox(2.8F, 3F, -12.2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, 0.04F, -0.2F))
                .texOffs(180, 202).addBox(-6.8F, 3F, -12.2F, 4F, 4F, 4F, new CubeDeformation(-0.2F, 0.04F, -0.2F)),
                PartPose.offsetAndRotation(0F, -15F, -17F, 0.2443F, 0F, 0F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(211, 175).addBox(-0.2F, -3F, -6F, 2F, 7F, 6F, new CubeDeformation(-0.2F, 0F, 0F)),
                PartPose.offsetAndRotation(7.7F, -6.5F, -3F, 0F, 0.2793F, 0.1745F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(228, 175).addBox(-1.8F, -3F, -6F, 2F, 7F, 6F, new CubeDeformation(-0.2F, 0F, 0F)),
                PartPose.offsetAndRotation(-7.7F, -6.5F, -3F, 0F, -0.2793F, -0.1745F));
        PartDefinition p_trunk = p_head.addOrReplaceChild("trunk", CubeListBuilder.create()
                .texOffs(220, 139).addBox(-3.5F, -1F, -3.5F, 7F, 10F, 7F),
                PartPose.offsetAndRotation(0F, 5F, -11F, 0.1047F, 0F, 0F));
        PartDefinition p_trunk_mid = p_trunk.addOrReplaceChild("trunk_mid", CubeListBuilder.create()
                .texOffs(188, 159).addBox(-3F, -0.25F, -3F, 6F, 9F, 6F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offsetAndRotation(0F, 8.5F, 0F, 0.0873F, 0F, 0F));
        PartDefinition p_trunk_tip = p_trunk_mid.addOrReplaceChild("trunk_tip", CubeListBuilder.create()
                .texOffs(45, 189).addBox(-2.5F, 0F, -2.5F, 5F, 7F, 5F)
                .texOffs(138, 202).addBox(-3F, 5.8F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, 8F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_tusk_l = p_head.addOrReplaceChild("tusk_l", CubeListBuilder.create()
                .texOffs(66, 189).addBox(-2F, -0.45F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.4F, -0.05F, -0.4F)),
                PartPose.offsetAndRotation(4.8F, 5F, -10.4F, -0.384F, 0F, -0.384F));
        PartDefinition p_tusk_l_a = p_tusk_l.addOrReplaceChild("tusk_l_a", CubeListBuilder.create()
                .texOffs(25, 202).addBox(-1.5F, -0.45F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0F, -0.05F, 0F)),
                PartPose.offsetAndRotation(0F, 7.3F, 0F, -0.5585F, 0F, 0.0698F));
        PartDefinition p_tusk_l_mid = p_tusk_l_a.addOrReplaceChild("tusk_l_mid", CubeListBuilder.create()
                .texOffs(38, 202).addBox(-1.5F, -0.45F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.15F, -0.05F, -0.15F)),
                PartPose.offsetAndRotation(0F, 6.3F, 0F, -0.6283F, 0F, 0.1396F));
        PartDefinition p_tusk_l_b = p_tusk_l_mid.addOrReplaceChild("tusk_l_b", CubeListBuilder.create()
                .texOffs(112, 202).addBox(-1.5F, -0.45F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.3F, -0.05F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6.3F, 0F, -0.6632F, 0F, 0.2094F));
        PartDefinition p_tusk_l_tip = p_tusk_l_b.addOrReplaceChild("tusk_l_tip", CubeListBuilder.create()
                .texOffs(214, 202).addBox(-1F, -0.7F, -1F, 2F, 6F, 2F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(0F, 5.3F, 0F, -0.5934F, 0F, 0.2793F));
        PartDefinition p_tusk_r = p_head.addOrReplaceChild("tusk_r", CubeListBuilder.create()
                .texOffs(83, 189).addBox(-2F, -0.45F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.4F, -0.05F, -0.4F)),
                PartPose.offsetAndRotation(-4.8F, 5F, -10.4F, -0.384F, 0F, 0.384F));
        PartDefinition p_tusk_r_a = p_tusk_r.addOrReplaceChild("tusk_r_a", CubeListBuilder.create()
                .texOffs(51, 202).addBox(-1.5F, -0.45F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0F, -0.05F, 0F)),
                PartPose.offsetAndRotation(0F, 7.3F, 0F, -0.5585F, 0F, -0.0698F));
        PartDefinition p_tusk_r_mid = p_tusk_r_a.addOrReplaceChild("tusk_r_mid", CubeListBuilder.create()
                .texOffs(64, 202).addBox(-1.5F, -0.45F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.15F, -0.05F, -0.15F)),
                PartPose.offsetAndRotation(0F, 6.3F, 0F, -0.6283F, 0F, -0.1396F));
        PartDefinition p_tusk_r_b = p_tusk_r_mid.addOrReplaceChild("tusk_r_b", CubeListBuilder.create()
                .texOffs(125, 202).addBox(-1.5F, -0.45F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.3F, -0.05F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6.3F, 0F, -0.6632F, 0F, -0.2094F));
        PartDefinition p_tusk_r_tip = p_tusk_r_b.addOrReplaceChild("tusk_r_tip", CubeListBuilder.create()
                .texOffs(223, 202).addBox(-1F, -0.7F, -1F, 2F, 6F, 2F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(0F, 5.3F, 0F, -0.5934F, 0F, -0.2793F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(100, 189).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(197, 202).addBox(-2F, 7F, -2F, 4F, 4F, 4F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, -13F, 19F, 0.4189F, 0F, 0F));
        PartDefinition p_saddle = p_body.addOrReplaceChild("saddle", CubeListBuilder.create()
                .texOffs(0, 159).addBox(-9.5F, -27.6F, -16.5F, 19F, 1F, 14F, new CubeDeformation(-0.4F, 0F, -0.1F))
                .texOffs(118, 159).addBox(9.1F, -24.6F, -16.5F, 3F, 1F, 14F, new CubeDeformation(0F, 0F, -0.06F))
                .texOffs(0, 114).addBox(11.4F, -24F, -16.5F, 1F, 10F, 14F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(153, 159).addBox(-12.1F, -24.6F, -16.5F, 3F, 1F, 14F, new CubeDeformation(0F, 0F, -0.06F))
                .texOffs(31, 114).addBox(-12.4F, -24F, -16.5F, 1F, 10F, 14F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(113, 189).addBox(-8F, -24.1F, -3.25F, 16F, 1F, 9F, new CubeDeformation(-0.4F, 0F, -0.25F))
                .texOffs(0, 189).addBox(-6F, -29.4F, -13.75F, 12F, 2F, 10F, new CubeDeformation(0F, -0.2F, -0.25F))
                .texOffs(50, 213).addBox(-3.5F, -31.7F, -14.1F, 7F, 3F, 2F, new CubeDeformation(0F, -0.1F, -0.1F))
                .texOffs(0, 213).addBox(-5F, -31.3F, -4.5F, 10F, 3F, 2F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(213, 189).addBox(-6F, -25.9F, -2.8F, 12F, 2F, 8F, new CubeDeformation(0F, -0.2F, -0.2F))
                .texOffs(25, 213).addBox(-5F, -28.1F, 4.5F, 10F, 3F, 2F, new CubeDeformation(0F, -0.3F, -0.1F))
                .texOffs(45, 139).addBox(12F, -14F, -13.4F, 1F, 17F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(52, 139).addBox(12F, -14F, -6.9F, 1F, 17F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(130, 213).addBox(12F, -14.7F, -13.4F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.2F))
                .texOffs(59, 139).addBox(-13F, -14F, -13.4F, 1F, 17F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(66, 139).addBox(-13F, -14F, -6.9F, 1F, 17F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(137, 213).addBox(-12.8F, -14.7F, -13.4F, 1F, 2F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bags = p_body.addOrReplaceChild("bags", CubeListBuilder.create()
                .texOffs(160, 84).addBox(12.05F, -16F, 0.5F, 6F, 12F, 14F, new CubeDeformation(-0.25F, 0F, 0F))
                .texOffs(73, 139).addBox(12.2F, -16.6F, 0F, 6F, 3F, 15F, new CubeDeformation(-0.06F, 0F, -0.1F))
                .texOffs(201, 213).addBox(14F, -10.1F, -0.45F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.35F))
                .texOffs(208, 213).addBox(14F, -10.1F, 14.25F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.35F))
                .texOffs(201, 84).addBox(-18.05F, -16F, 0.5F, 6F, 12F, 14F, new CubeDeformation(-0.25F, 0F, 0F))
                .texOffs(116, 139).addBox(-18.2F, -16.6F, 0F, 6F, 3F, 15F, new CubeDeformation(-0.06F, 0F, -0.1F))
                .texOffs(215, 213).addBox(-16.1F, -10.1F, -0.45F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.35F))
                .texOffs(222, 213).addBox(-16.1F, -10.1F, 14.25F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.35F))
                .texOffs(144, 213).addBox(-13F, -21.7F, 6.7F, 26F, 1F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(189, 47).addBox(-4.5F, -0.25F, -4.5F, 9F, 20F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(112, 114).addBox(-5.5F, 3F, -5.5F, 11F, 8F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(47, 175).addBox(-5F, 19F, -5F, 10F, 3F, 10F)
                .texOffs(229, 213).addBox(-3.2F, 19.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(236, 213).addBox(-0.7F, 19.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(243, 213).addBox(1.8F, 19.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(6.8F, 2F, -10F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(37, 84).addBox(-4.5F, -0.25F, -4.5F, 9F, 18F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(157, 114).addBox(-5.5F, 3F, -5.5F, 11F, 8F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(88, 175).addBox(-5F, 17F, -5F, 10F, 3F, 10F)
                .texOffs(250, 213).addBox(-3.2F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(0, 219).addBox(-0.7F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(7, 219).addBox(1.8F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(6.8F, 4F, 13F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(0, 84).addBox(-4.5F, -0.25F, -4.5F, 9F, 20F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(202, 114).addBox(-5.5F, 3F, -5.5F, 11F, 8F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(129, 175).addBox(-5F, 19F, -5F, 10F, 3F, 10F)
                .texOffs(14, 219).addBox(-3.2F, 19.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(21, 219).addBox(-0.7F, 19.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(28, 219).addBox(1.8F, 19.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(-6.8F, 2F, -10F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(74, 84).addBox(-4.5F, -0.25F, -4.5F, 9F, 18F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 139).addBox(-5.5F, 3F, -5.5F, 11F, 8F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(170, 175).addBox(-5F, 17F, -5F, 10F, 3F, 10F)
                .texOffs(35, 219).addBox(-3.2F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(42, 219).addBox(-0.7F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(49, 219).addBox(1.8F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(-6.8F, 4F, 13F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
