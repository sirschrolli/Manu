package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Zentauren (3.4.6): Pferdeleib mit Brust, Schultern, Kruppe und Filzdecke (body), Schweif in zwei Gliedern (tail, tail_hair, tail_end), Beine mit Röhre und Huf (<seite>_<vorn/hinten>_leg, <seite>_<vorn/hinten>_shin); der Mensch mit Lamellenwams, Schärpe und Lederschurz (torso), Köcher (quiver), Kopf mit Haarkappe, Stirnband, Bart und Zopf (head, ponytail, ponytail_tip), Zöpfe (braid_l, braid_r) und Arme mit Lederschienen (left_arm, right_arm). Fünf Gestalten: fuchs, rappe, schimmel, falbe, schecke.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class CentaurGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private CentaurGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5F, -8.25F, -20F, 10F, 10F, 24F, new CubeDeformation(-0.2F, -0.25F, 0F))
                .texOffs(169, 35).addBox(-4.5F, -8.5F, -21.6F, 9F, 10F, 2F, new CubeDeformation(-0.1F, -0.3F, 0F))
                .texOffs(162, 0).addBox(-5.5F, -7.5F, -20.8F, 11F, 8F, 7F, new CubeDeformation(-0.3F, -0.1F, -0.2F))
                .texOffs(123, 0).addBox(-5.5F, -8.6F, -4.2F, 11F, 9F, 8F, new CubeDeformation(-0.3F, -0.2F, -0.2F))
                .texOffs(86, 62).addBox(-4F, -9.1F, -3F, 8F, 1F, 6F, new CubeDeformation(0F, -0.1F, -0.4F))
                .texOffs(62, 35).addBox(-4.5F, 1.15F, -16F, 9F, 1F, 12F, new CubeDeformation(-0.3F, -0.05F, 0F))
                .texOffs(13, 35).addBox(-6F, -8.8F, -13.6F, 12F, 1F, 12F, new CubeDeformation(-0.01F, -0.1F, 0F))
                .texOffs(69, 0).addBox(5.15F, -8.2F, -13.6F, 1F, 6F, 12F, new CubeDeformation(-0.2F, -0.2F, 0.04F))
                .texOffs(96, 0).addBox(-6.15F, -8.2F, -13.6F, 1F, 6F, 12F, new CubeDeformation(-0.2F, -0.2F, 0.04F)),
                PartPose.offset(0F, 11F, 9F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(132, 62).addBox(-1.5F, -0.8F, -1.5F, 3F, 4F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(0F, -7.4F, 3.4F, 0.733F, 0F, 0F));
        PartDefinition p_tail_hair = p_tail.addOrReplaceChild("tail_hair", CubeListBuilder.create()
                .texOffs(62, 50).addBox(-2F, -0.25F, -2F, 4F, 7F, 4F, new CubeDeformation(0F, -0.25F, -0.4F)),
                PartPose.offsetAndRotation(0F, 2.8F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_tail_end = p_tail_hair.addOrReplaceChild("tail_end", CubeListBuilder.create()
                .texOffs(166, 50).addBox(-2.5F, 0F, -2F, 5F, 6F, 4F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, 6.2F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(79, 50).addBox(-2F, -0.2F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offset(2.7F, 0.8F, -17.4F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(34, 62).addBox(-1.5F, -0.5F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.25F))
                .texOffs(154, 62).addBox(-2F, 4F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offset(0F, 6.4F, 0F));
        PartDefinition p_left_hind_leg = p_body.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(192, 35).addBox(-2F, -0.2F, -2.5F, 4F, 7F, 5F, new CubeDeformation(-0.1F, -0.2F, -0.4F)),
                PartPose.offset(2.7F, 0.8F, 0.2F));
        PartDefinition p_left_hind_shin = p_left_hind_leg.addOrReplaceChild("left_hind_shin", CubeListBuilder.create()
                .texOffs(47, 62).addBox(-1.5F, -0.5F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.25F))
                .texOffs(171, 62).addBox(-2F, 4F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offset(0F, 6.4F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(96, 50).addBox(-2F, -0.2F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offset(-2.7F, 0.8F, -17.4F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(60, 62).addBox(-1.5F, -0.5F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.25F))
                .texOffs(188, 62).addBox(-2F, 4F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offset(0F, 6.4F, 0F));
        PartDefinition p_right_hind_leg = p_body.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(211, 35).addBox(-2F, -0.2F, -2.5F, 4F, 7F, 5F, new CubeDeformation(-0.1F, -0.2F, -0.4F)),
                PartPose.offset(-2.7F, 0.8F, 0.2F));
        PartDefinition p_right_hind_shin = p_right_hind_leg.addOrReplaceChild("right_hind_shin", CubeListBuilder.create()
                .texOffs(73, 62).addBox(-1.5F, -0.5F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, -0.3F, -0.25F))
                .texOffs(205, 62).addBox(-2F, 4F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offset(0F, 6.4F, 0F));
        PartDefinition p_torso = p_body.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(138, 35).addBox(-4F, -4.3F, -3.5F, 8F, 5F, 7F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(131, 50).addBox(-4.5F, -4.6F, -4F, 9F, 2F, 8F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(68, 71).addBox(1.05F, -5.1F, -4.25F, 2F, 3F, 1F, new CubeDeformation(-0.05F, -0.2F, -0.15F))
                .texOffs(231, 62).addBox(1.05F, -2.6F, -4.275F, 2F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.325F))
                .texOffs(115, 62).addBox(-3.5F, -3F, -4.8F, 7F, 6F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(33, 50).addBox(-4F, -8.8F, -2.9F, 8F, 5F, 6F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(105, 35).addBox(-4.5F, -14.3F, -3.5F, 9F, 6F, 7F, new CubeDeformation(-0.1F, 0F, -0.4F))
                .texOffs(0, 71).addBox(-2F, -15.75F, -1.5F, 4F, 2F, 3F, new CubeDeformation(-0.4F, -0.15F, 0F)),
                PartPose.offset(0F, -5.5F, -17.5F));
        PartDefinition p_quiver = p_torso.addOrReplaceChild("quiver", CubeListBuilder.create()
                .texOffs(0, 35).addBox(-1.5F, -5.5F, -0.55F, 3F, 11F, 3F, new CubeDeformation(-0.2F, -0.3F, -0.35F))
                .texOffs(30, 71).addBox(-1.5F, -7.85F, -0.05F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.25F, -0.05F)),
                PartPose.offsetAndRotation(0.5F, -9.9F, 3.7F, -0.1396F, 0F, 0.4887F));
        PartDefinition p_head = p_torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(225, 0).addBox(-3.5F, -7F, -3.5F, 7F, 7F, 7F)
                .texOffs(0, 50).addBox(-4F, -7.9F, -4F, 8F, 3F, 8F, new CubeDeformation(-0.2F, -0.45F, -0.2F))
                .texOffs(218, 50).addBox(-4F, -5.8F, 3.1F, 8F, 7F, 1F, new CubeDeformation(-0.25F, -0.4F, -0.05F))
                .texOffs(185, 50).addBox(-4F, -5.65F, -4F, 8F, 1F, 8F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(15, 71).addBox(-3F, -1.4F, -3.95F, 6F, 4F, 1F, new CubeDeformation(-0.1F, -0.2F, 0F)),
                PartPose.offset(0F, -15.1F, 0.1F));
        PartDefinition p_ponytail = p_head.addOrReplaceChild("ponytail", CubeListBuilder.create()
                .texOffs(41, 71).addBox(-1F, -0.95F, -0.95F, 2F, 2F, 2F, new CubeDeformation(0F, -0.35F, -0.25F))
                .texOffs(145, 62).addBox(-1F, 0.7F, -0.9F, 2F, 5F, 2F, new CubeDeformation(-0.05F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, -4.6F, 3.8F, 0.4887F, 0F, 0F));
        PartDefinition p_ponytail_tip = p_ponytail.addOrReplaceChild("ponytail_tip", CubeListBuilder.create()
                .texOffs(222, 62).addBox(-1F, -0.1F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(0F, 5.5F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_braid_l = p_head.addOrReplaceChild("braid_l", CubeListBuilder.create()
                .texOffs(113, 50).addBox(-1F, -0.2F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.25F))
                .texOffs(50, 71).addBox(-1F, 7.45F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.35F, -0.1F)),
                PartPose.offsetAndRotation(3F, -3.6F, -2.6F, -0.2443F, 0F, 0.0698F));
        PartDefinition p_braid_r = p_head.addOrReplaceChild("braid_r", CubeListBuilder.create()
                .texOffs(122, 50).addBox(-1F, -0.2F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.25F, -0.2F, -0.25F))
                .texOffs(59, 71).addBox(-1F, 7.45F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.1F, -0.35F, -0.1F)),
                PartPose.offsetAndRotation(-3F, -3.6F, -2.6F, -0.2443F, 0F, -0.0698F));
        PartDefinition p_left_arm = p_torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(199, 0).addBox(-1.5F, -2F, -1.5F, 3F, 12F, 3F)
                .texOffs(237, 50).addBox(-2F, 4.8F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(0, 62).addBox(-2F, -2.95F, -2F, 4F, 4F, 4F, new CubeDeformation(0F, -0.35F, 0F)),
                PartPose.offset(5.75F, -12.9F, 0.1F));
        PartDefinition p_right_arm = p_torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(212, 0).addBox(-1.5F, -2F, -1.5F, 3F, 12F, 3F)
                .texOffs(17, 62).addBox(-2F, 4.8F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.25F, 0F, -0.25F))
                .texOffs(238, 62).addBox(-2F, 1.1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.3F, -0.1F, -0.3F)),
                PartPose.offset(-5.75F, -12.9F, 0.1F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
