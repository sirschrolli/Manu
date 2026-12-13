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
                .texOffs(139, 0).addBox(-12F, -21F, -20F, 24F, 27F, 20F)
                .texOffs(0, 54).addBox(-11F, -15F, -1F, 22F, 21F, 21F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(87, 125).addBox(-10F, -26F, -18F, 20F, 6F, 15F)
                .texOffs(0, 169).addBox(-6F, -19.75F, -4F, 12F, 5F, 11F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(158, 125).addBox(-11.5F, -16F, -21.6F, 23F, 19F, 2F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(0, 0).addBox(-13F, 2F, -21F, 26F, 10F, 43F),
                PartPose.offset(0F, 2F, 2F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(87, 54).addBox(-8F, -10F, -12F, 16F, 18F, 13F)
                .texOffs(47, 169).addBox(-6.5F, -15F, -10F, 13F, 6F, 10F)
                .texOffs(9, 200).addBox(-7.5F, -12F, -13.2F, 15F, 7F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(205, 200).addBox(5.1F, -3.5F, -12.55F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F))
                .texOffs(212, 200).addBox(-7.1F, -3.5F, -12.55F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(0F, -13F, -19F, 0.2443F, 0F, 0F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(157, 186).addBox(-0.4F, -3F, -2.5F, 3F, 6F, 5F, new CubeDeformation(-0.4F, 0F, 0F)),
                PartPose.offsetAndRotation(7.6F, -4F, -4F, 0F, 0F, 0.1396F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(174, 186).addBox(-2.6F, -3F, -2.5F, 3F, 6F, 5F, new CubeDeformation(-0.4F, 0F, 0F)),
                PartPose.offsetAndRotation(-7.6F, -4F, -4F, 0F, 0F, -0.1396F));
        PartDefinition p_trunk = p_head.addOrReplaceChild("trunk", CubeListBuilder.create()
                .texOffs(135, 150).addBox(-3.5F, -1F, -3.5F, 7F, 11F, 7F),
                PartPose.offsetAndRotation(0F, 7F, -9.5F, 0.1396F, 0F, 0F));
        PartDefinition p_trunk_mid = p_trunk.addOrReplaceChild("trunk_mid", CubeListBuilder.create()
                .texOffs(104, 169).addBox(-3F, 0F, -3F, 6F, 9F, 6F),
                PartPose.offsetAndRotation(0F, 9.5F, 0F, 0.1047F, 0F, 0F));
        PartDefinition p_trunk_tip = p_trunk_mid.addOrReplaceChild("trunk_tip", CubeListBuilder.create()
                .texOffs(41, 186).addBox(-2.5F, 0F, -2.5F, 5F, 7F, 5F)
                .texOffs(44, 200).addBox(-3F, 5.8F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, 8.5F, 0F, -0.4887F, 0F, 0F));
        PartDefinition p_tusk_l = p_head.addOrReplaceChild("tusk_l", CubeListBuilder.create()
                .texOffs(62, 186).addBox(-1.5F, 0F, -1.5F, 3F, 9F, 3F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(4.6F, 6F, -9F, -0.3142F, -0.2443F, -0.2094F));
        PartDefinition p_tusk_l_mid = p_tusk_l.addOrReplaceChild("tusk_l_mid", CubeListBuilder.create()
                .texOffs(75, 186).addBox(-1.5F, 0F, -1.5F, 3F, 9F, 3F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -1.1519F, 0F, 0.1745F));
        PartDefinition p_tusk_l_tip = p_tusk_l_mid.addOrReplaceChild("tusk_l_tip", CubeListBuilder.create()
                .texOffs(243, 186).addBox(-1F, 0F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -1.0821F, 0F, 0.3142F));
        PartDefinition p_tusk_r = p_head.addOrReplaceChild("tusk_r", CubeListBuilder.create()
                .texOffs(88, 186).addBox(-1.5F, 0F, -1.5F, 3F, 9F, 3F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-4.6F, 6F, -9F, -0.3142F, 0.2443F, 0.2094F));
        PartDefinition p_tusk_r_mid = p_tusk_r.addOrReplaceChild("tusk_r_mid", CubeListBuilder.create()
                .texOffs(101, 186).addBox(-1.5F, 0F, -1.5F, 3F, 9F, 3F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -1.1519F, 0F, -0.1745F));
        PartDefinition p_tusk_r_tip = p_tusk_r_mid.addOrReplaceChild("tusk_r_tip", CubeListBuilder.create()
                .texOffs(0, 200).addBox(-1F, 0F, -1F, 2F, 8F, 2F),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -1.0821F, 0F, -0.3142F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(230, 186).addBox(-1.5F, 0F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(69, 200).addBox(-2F, 6F, -2F, 4F, 4F, 4F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, -11F, 20F, 0.4887F, 0F, 0F));
        PartDefinition p_saddle = p_body.addOrReplaceChild("saddle", CubeListBuilder.create()
                .texOffs(0, 125).addBox(-10.5F, -20F, -8F, 21F, 2F, 22F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(146, 54).addBox(-11.35F, -18.6F, -8F, 1F, 9F, 22F, new CubeDeformation(-0.15F, 0F, 0F))
                .texOffs(193, 54).addBox(10.35F, -18.6F, -8F, 1F, 9F, 22F, new CubeDeformation(-0.15F, 0F, 0F))
                .texOffs(114, 186).addBox(-6F, -21.6F, -6.5F, 12F, 2F, 9F)
                .texOffs(113, 200).addBox(-5F, -23.2F, -7F, 10F, 2F, 2F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(86, 200).addBox(-5.5F, -22.9F, 1.8F, 11F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.2F))
                .texOffs(191, 186).addBox(-5.5F, -21.4F, 4.5F, 11F, 2F, 8F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(138, 200).addBox(-12.6F, -10.2F, -2.4F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.36F))
                .texOffs(145, 200).addBox(11.6F, -10.2F, -2.4F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.36F))
                .texOffs(94, 169).addBox(-12.3F, -9.85F, -1.7F, 1F, 15F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.1F))
                .texOffs(99, 169).addBox(11.3F, -9.85F, -1.7F, 1F, 15F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bags = p_body.addOrReplaceChild("bags", CubeListBuilder.create()
                .texOffs(74, 97).addBox(11F, -14F, 1F, 5F, 12F, 13F)
                .texOffs(164, 150).addBox(10.65F, -14.6F, 0.5F, 6F, 3F, 14F, new CubeDeformation(-0.31F, 0F, -0.1F))
                .texOffs(219, 200).addBox(12.5F, -8.1F, 0.05F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.35F))
                .texOffs(226, 200).addBox(12.5F, -8.1F, 13.35F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.31F))
                .texOffs(111, 97).addBox(-16F, -14F, 1F, 5F, 12F, 13F)
                .texOffs(205, 150).addBox(-16.65F, -14.6F, 0.5F, 6F, 3F, 14F, new CubeDeformation(-0.31F, 0F, -0.1F))
                .texOffs(233, 200).addBox(-14.5F, -8.1F, 0.05F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.35F))
                .texOffs(240, 200).addBox(-14.5F, -8.1F, 13.35F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.31F))
                .texOffs(152, 200).addBox(-12F, -16.3F, 5.7F, 24F, 1F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_left_front_leg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(0, 97).addBox(-4.5F, -0.25F, -4.5F, 9F, 18F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(209, 125).addBox(-5.5F, 4F, -5.5F, 11F, 7F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(129, 169).addBox(-5F, 17F, -5F, 10F, 3F, 10F)
                .texOffs(247, 200).addBox(-3.2F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(0, 211).addBox(-0.7F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(7, 211).addBox(1.8F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(7F, 4F, -11F));
        PartDefinition p_left_hind_leg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(148, 97).addBox(-4.5F, -0.25F, -4.5F, 9F, 16F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(0, 150).addBox(-5.5F, 4F, -5.5F, 11F, 7F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(170, 169).addBox(-5F, 15F, -5F, 10F, 3F, 10F)
                .texOffs(14, 211).addBox(-3.2F, 15.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(21, 211).addBox(-0.7F, 15.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(28, 211).addBox(1.8F, 15.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(7F, 6F, 13F));
        PartDefinition p_right_front_leg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(37, 97).addBox(-4.5F, -0.25F, -4.5F, 9F, 18F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(45, 150).addBox(-5.5F, 4F, -5.5F, 11F, 7F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(211, 169).addBox(-5F, 17F, -5F, 10F, 3F, 10F)
                .texOffs(35, 211).addBox(-3.2F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(42, 211).addBox(-0.7F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(49, 211).addBox(1.8F, 17.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(-7F, 4F, -11F));
        PartDefinition p_right_hind_leg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(185, 97).addBox(-4.5F, -0.25F, -4.5F, 9F, 16F, 9F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(90, 150).addBox(-5.5F, 4F, -5.5F, 11F, 7F, 11F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(0, 186).addBox(-5F, 15F, -5F, 10F, 3F, 10F)
                .texOffs(56, 211).addBox(-3.2F, 15.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(63, 211).addBox(-0.7F, 15.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(70, 211).addBox(1.8F, 15.6F, -5.7F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(-7F, 6F, 13F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
