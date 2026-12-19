package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Wilden Jagd (3.5.2): das Geisterross (body) mit Sattel und Decke, Hals (neck) mit Kopf, Unterkiefer und Ohren (head, jaw, ear_<l/r>), drei Mähnenfahnen (mane_1..3), Schweif (tail, tail_hair, tail_end) und Beinen (<seite>_<front/hind>_leg, …_shin); darauf der Reiter (rider) mit Beinen (<seite>_thigh, <seite>_shin), Rumpf (torso), Umhang (cloak, cloak_2, cloak_3), Kopf unter der Kapuze (head_rider) – beim Jäger mit Geweih (antler_<l/r> und Sprossen), Silberreif und Bart –, Armen (<seite>_arm, <seite>_forearm), dem Jagdspieß (spear) und dem Horn (horn, horn_bell).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class WildHuntGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private WildHuntGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5F, -5.5F, -10.2F, 9F, 9F, 21F, new CubeDeformation(-0.3F, -0.1F, -0.2F))
                .texOffs(0, 31).addBox(-5F, -5.3F, -10.6F, 10F, 8F, 6F, new CubeDeformation(-0.4F, -0.3F, 0F))
                .texOffs(130, 46).addBox(-4F, -4.6F, -11.9F, 8F, 8F, 2F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(137, 0).addBox(-5F, -6.2F, 4.3F, 10F, 9F, 7F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(67, 69).addBox(-3.5F, -6.5F, 5F, 7F, 1F, 6F, new CubeDeformation(-0.1F, -0.2F, -0.4F))
                .texOffs(69, 78).addBox(-2.5F, -6.2F, -10F, 5F, 1F, 4F, new CubeDeformation(-0.1F, -0.1F, 0.04F))
                .texOffs(17, 46).addBox(-3.5F, 3.05F, -6F, 7F, 1F, 10F, new CubeDeformation(-0.1F, -0.15F, 0F))
                .texOffs(198, 46).addBox(-3.5F, -6.2F, -5.6F, 7F, 1F, 8F, new CubeDeformation(-0.3F, 0F, 0F))
                .texOffs(203, 78).addBox(-1.5F, -7.7F, -6.8F, 3F, 2F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.4F))
                .texOffs(186, 78).addBox(-3F, -7.85F, 1.6F, 6F, 2F, 2F, new CubeDeformation(-0.4F, -0.15F, -0.4F))
                .texOffs(60, 31).addBox(-5F, -6.05F, -6.7F, 10F, 1F, 11F, new CubeDeformation(-0.4F, -0.3F, -0.1F))
                .texOffs(210, 0).addBox(3.975F, -5.4F, -4.6F, 1F, 6F, 9F, new CubeDeformation(-0.275F, 0F, -0.2F))
                .texOffs(231, 0).addBox(-4.975F, -5.4F, -4.6F, 1F, 6F, 9F, new CubeDeformation(-0.275F, 0F, -0.2F)),
                PartPose.offset(0F, 8F, 0F));
        PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(114, 0).addBox(-2.5F, -13.7F, -2.9F, 5F, 15F, 6F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(172, 0).addBox(-1F, -13.8F, 2F, 2F, 14F, 2F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3F, -9.6F, 0.4887F, 0F, 0F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(103, 31).addBox(-3F, -2.9F, -2.9F, 6F, 5F, 7F, new CubeDeformation(-0.4F, -0.1F, -0.3F))
                .texOffs(77, 46).addBox(-2F, -2.5F, -9F, 4F, 4F, 7F, new CubeDeformation(-0.2F, -0.1F, -0.4F))
                .texOffs(88, 78).addBox(-1.5F, -3.55F, -1.6F, 3F, 1F, 4F, new CubeDeformation(-0.1F, -0.15F, -0.2F))
                .texOffs(214, 78).addBox(-1.5F, -3.2F, -3.15F, 3F, 3F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(0F, -12.4F, -0.4F, 0.1396F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(224, 59).addBox(-1.5F, -0.4F, -6F, 3F, 2F, 6F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offset(0F, 1.4F, -2.4F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create()
                .texOffs(241, 78).addBox(-1F, -2.9F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.1F, 0F)),
                PartPose.offsetAndRotation(1.5F, -2.8F, 2.4F, -0.3491F, 0F, 0.1745F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create()
                .texOffs(248, 78).addBox(-1F, -2.9F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.1F, 0F)),
                PartPose.offsetAndRotation(-1.5F, -2.8F, 2.4F, -0.3491F, 0F, -0.1745F));
        PartDefinition p_mane_1 = p_neck.addOrReplaceChild("mane_1", CubeListBuilder.create()
                .texOffs(180, 31).addBox(-1F, -1.3F, -0.2F, 2F, 5F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, -12F, 3F, -0.7679F, 0F, 0F));
        PartDefinition p_mane_2 = p_neck.addOrReplaceChild("mane_2", CubeListBuilder.create()
                .texOffs(199, 31).addBox(-1F, -1.3F, -0.2F, 2F, 5F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, -8F, 3F, -0.7679F, 0F, 0F));
        PartDefinition p_mane_3 = p_neck.addOrReplaceChild("mane_3", CubeListBuilder.create()
                .texOffs(218, 31).addBox(-1F, -1.3F, -0.2F, 2F, 5F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, -4F, 3F, -0.7679F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(119, 69).addBox(-1.5F, -1.4F, -0.7F, 3F, 3F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, -5F, 10.8F, 0.4189F, 0F, 0F));
        PartDefinition p_tail_hair = p_tail.addOrReplaceChild("tail_hair", CubeListBuilder.create()
                .texOffs(130, 31).addBox(-2F, -1.7F, -0.25F, 4F, 4F, 8F, new CubeDeformation(-0.1F, -0.4F, -0.25F)),
                PartPose.offsetAndRotation(0F, 0F, 2.8F, -0.8029F, 0F, 0F));
        PartDefinition p_tail_end = p_tail_hair.addOrReplaceChild("tail_end", CubeListBuilder.create()
                .texOffs(52, 46).addBox(-2.5F, -1.8F, 0F, 5F, 4F, 7F, new CubeDeformation(-0.2F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, 0.2F, 7.2F, -0.384F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(100, 46).addBox(-1.5F, -0.6F, -2F, 3F, 7F, 4F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offset(2.5F, 2.6F, -7.6F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(67, 59).addBox(-1.5F, -0.1F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(159, 69).addBox(-2F, 3.1F, -1.15F, 4F, 3F, 3F, new CubeDeformation(-0.45F, -0.2F, -0.15F))
                .texOffs(103, 78).addBox(-1.5F, 5.35F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.25F, -0.05F)),
                PartPose.offset(0F, 6.2F, 0F));
        PartDefinition p_left_hind_leg = p_body.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(237, 31).addBox(-2F, -1.2F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, 0F)),
                PartPose.offset(2.5F, 2.2F, 7.4F));
        PartDefinition p_left_hind_shin = p_left_hind_leg.addOrReplaceChild("left_hind_shin", CubeListBuilder.create()
                .texOffs(80, 59).addBox(-1.5F, -0.1F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(174, 69).addBox(-2F, 3.1F, -1.15F, 4F, 3F, 3F, new CubeDeformation(-0.45F, -0.2F, -0.15F))
                .texOffs(116, 78).addBox(-1.5F, 5.35F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.25F, -0.05F)),
                PartPose.offset(0F, 6.4F, 0.6F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(115, 46).addBox(-1.5F, -0.6F, -2F, 3F, 7F, 4F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offset(-2.5F, 2.6F, -7.6F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(93, 59).addBox(-1.5F, -0.1F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(189, 69).addBox(-2F, 3.1F, -1.15F, 4F, 3F, 3F, new CubeDeformation(-0.45F, -0.2F, -0.15F))
                .texOffs(129, 78).addBox(-1.5F, 5.35F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.25F, -0.05F)),
                PartPose.offset(0F, 6.2F, 0F));
        PartDefinition p_right_hind_leg = p_body.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(0, 46).addBox(-2F, -1.2F, -2F, 4F, 8F, 4F, new CubeDeformation(-0.3F, -0.2F, 0F)),
                PartPose.offset(-2.5F, 2.2F, 7.4F));
        PartDefinition p_right_hind_shin = p_right_hind_leg.addOrReplaceChild("right_hind_shin", CubeListBuilder.create()
                .texOffs(106, 59).addBox(-1.5F, -0.1F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(204, 69).addBox(-2F, 3.1F, -1.15F, 4F, 3F, 3F, new CubeDeformation(-0.45F, -0.2F, -0.15F))
                .texOffs(142, 78).addBox(-1.5F, 5.35F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.25F, -0.05F)),
                PartPose.offset(0F, 6.4F, 0.6F));
        PartDefinition p_rider = p_body.addOrReplaceChild("rider", CubeListBuilder.create()
                .texOffs(176, 59).addBox(-3.5F, -2.5F, -2.5F, 7F, 3F, 5F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(134, 69).addBox(-3.5F, -2.95F, -2.5F, 7F, 1F, 5F, new CubeDeformation(-0.1F, -0.05F, -0.1F)),
                PartPose.offset(0F, -6.6F, -1.2F));
        PartDefinition p_left_thigh = p_rider.addOrReplaceChild("left_thigh", CubeListBuilder.create()
                .texOffs(172, 46).addBox(-1.5F, -0.7F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.1F, -0.3F, 0F)),
                PartPose.offsetAndRotation(3F, -0.4F, -0.6F, -0.6632F, 0F, -0.2793F));
        PartDefinition p_left_shin = p_left_thigh.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(243, 59).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, 0F, -0.2F))
                .texOffs(219, 69).addBox(-1.5F, 4.35F, -2.6F, 3F, 2F, 4F, new CubeDeformation(-0.1F, -0.25F, 0F))
                .texOffs(39, 85).addBox(-2F, 5.65F, -1.9F, 4F, 1F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0.9076F, 0F, 0F));
        PartDefinition p_right_thigh = p_rider.addOrReplaceChild("right_thigh", CubeListBuilder.create()
                .texOffs(185, 46).addBox(-1.5F, -0.7F, -1.5F, 3F, 7F, 3F, new CubeDeformation(-0.1F, -0.3F, 0F)),
                PartPose.offsetAndRotation(-3F, -0.4F, -0.6F, -0.6632F, 0F, 0.2793F));
        PartDefinition p_right_shin = p_right_thigh.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(0, 69).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, 0F, -0.2F))
                .texOffs(234, 69).addBox(-1.5F, 4.35F, -2.6F, 3F, 2F, 4F, new CubeDeformation(-0.1F, -0.25F, 0F))
                .texOffs(52, 85).addBox(-2F, 5.65F, -1.9F, 4F, 1F, 2F, new CubeDeformation(-0.3F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0.9076F, 0F, 0F));
        PartDefinition p_torso = p_rider.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(33, 31).addBox(-4F, -9F, -2.5F, 8F, 9F, 5F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(0, 59).addBox(-4.5F, -9.9F, -3F, 9F, 3F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, -2.6F, -0.2F, 0.2443F, 0F, 0F));
        PartDefinition p_cloak = p_torso.addOrReplaceChild("cloak", CubeListBuilder.create()
                .texOffs(151, 46).addBox(-4.5F, 0F, -0.5F, 9F, 9F, 1F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, -9F, 2.4F, 0.6632F, 0F, 0F));
        PartDefinition p_cloak_2 = p_cloak.addOrReplaceChild("cloak_2", CubeListBuilder.create()
                .texOffs(31, 59).addBox(-4.5F, 0F, -0.5F, 9F, 8F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 8.8F, 0F, 0.2443F, 0F, 0F));
        PartDefinition p_cloak_3 = p_cloak_2.addOrReplaceChild("cloak_3", CubeListBuilder.create()
                .texOffs(201, 59).addBox(-5F, 0F, -0.5F, 10F, 7F, 1F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 7.8F, 0F, 0.2094F, 0F, 0F));
        PartDefinition p_head_rider = p_torso.addOrReplaceChild("head_rider", CubeListBuilder.create()
                .texOffs(155, 31).addBox(-3F, -6F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(181, 0).addBox(-3.5F, -7.2F, -3.4F, 7F, 8F, 7F, new CubeDeformation(-0.1F, -0.4F, -0.2F))
                .texOffs(94, 69).addBox(-3F, -7.6F, -2.7F, 6F, 1F, 6F, new CubeDeformation(-0.4F, -0.1F, -0.3F))
                .texOffs(20, 85).addBox(-4F, -7.25F, -4F, 8F, 2F, 1F, new CubeDeformation(-0.4F, -0.25F, 0F))
                .texOffs(0, 78).addBox(-2F, -6F, 2.8F, 4F, 3F, 3F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(223, 78).addBox(-1F, -4.6F, 5F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(145, 59).addBox(-4F, -5.5F, -3.4F, 8F, 1F, 7F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(15, 78).addBox(-3F, -0.8F, -3F, 6F, 5F, 1F, new CubeDeformation(-0.4F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -9.4F, -0.4F, -0.2094F, 0F, 0F));
        PartDefinition p_antler_l = p_head_rider.addOrReplaceChild("antler_l", CubeListBuilder.create()
                .texOffs(39, 69).addBox(-1F, -5.6F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offsetAndRotation(2.2F, -6.4F, -0.4F, 0.1745F, 0F, 1.0123F));
        PartDefinition p_antler_l_brow = p_antler_l.addOrReplaceChild("antler_l_brow", CubeListBuilder.create()
                .texOffs(166, 78).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, -1.8F, -0.2F, -1.2217F, 0F, -0.5236F));
        PartDefinition p_antler_l_top = p_antler_l.addOrReplaceChild("antler_l_top", CubeListBuilder.create()
                .texOffs(57, 69).addBox(-0.5F, -6.4F, -0.5F, 1F, 7F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -5.2F, 0F, 0.2443F, 0F, -0.6283F));
        PartDefinition p_antler_l_tine = p_antler_l_top.addOrReplaceChild("antler_l_tine", CubeListBuilder.create()
                .texOffs(171, 78).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(0F, -1.6F, -0.2F, -1.0821F, 0F, -0.1396F));
        PartDefinition p_antler_l_crown = p_antler_l_top.addOrReplaceChild("antler_l_crown", CubeListBuilder.create()
                .texOffs(0, 85).addBox(-0.5F, -3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5.6F, 0F, -0.5236F, 0F, 0.4538F));
        PartDefinition p_antler_l_back = p_antler_l_top.addOrReplaceChild("antler_l_back", CubeListBuilder.create()
                .texOffs(5, 85).addBox(-0.5F, -2.9F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5.2F, 0.2F, 0.5934F, 0F, -0.2793F));
        PartDefinition p_antler_r = p_head_rider.addOrReplaceChild("antler_r", CubeListBuilder.create()
                .texOffs(48, 69).addBox(-1F, -5.6F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offsetAndRotation(-2.2F, -6.4F, -0.4F, 0.1745F, 0F, -1.0123F));
        PartDefinition p_antler_r_brow = p_antler_r.addOrReplaceChild("antler_r_brow", CubeListBuilder.create()
                .texOffs(176, 78).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(0F, -1.8F, -0.2F, -1.2217F, 0F, 0.5236F));
        PartDefinition p_antler_r_top = p_antler_r.addOrReplaceChild("antler_r_top", CubeListBuilder.create()
                .texOffs(62, 69).addBox(-0.5F, -6.4F, -0.5F, 1F, 7F, 1F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, -5.2F, 0F, 0.2443F, 0F, 0.6283F));
        PartDefinition p_antler_r_tine = p_antler_r_top.addOrReplaceChild("antler_r_tine", CubeListBuilder.create()
                .texOffs(181, 78).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(0F, -1.6F, -0.2F, -1.0821F, 0F, 0.1396F));
        PartDefinition p_antler_r_crown = p_antler_r_top.addOrReplaceChild("antler_r_crown", CubeListBuilder.create()
                .texOffs(10, 85).addBox(-0.5F, -3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5.6F, 0F, -0.5236F, 0F, -0.4538F));
        PartDefinition p_antler_r_back = p_antler_r_top.addOrReplaceChild("antler_r_back", CubeListBuilder.create()
                .texOffs(15, 85).addBox(-0.5F, -2.9F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5.2F, 0.2F, 0.5934F, 0F, 0.2793F));
        PartDefinition p_right_arm = p_torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(119, 59).addBox(-1.5F, -1.3F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(-4.6F, -8.2F, -0.2F, -1.0123F, 0F, 0F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(13, 69).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(30, 78).addBox(-1.5F, 3.9F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0F, 5.2F, 0F, -0.384F, 0F, 0F));
        PartDefinition p_spear = p_right_forearm.addOrReplaceChild("spear", CubeListBuilder.create()
                .texOffs(61, 0).addBox(-0.5F, -0.5F, -15F, 1F, 1F, 25F, new CubeDeformation(-0.05F, -0.05F, 0F))
                .texOffs(52, 59).addBox(-0.5F, -1.5F, -20.8F, 1F, 3F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(65, 85).addBox(-2F, -0.5F, -15.75F, 4F, 1F, 1F, new CubeDeformation(-0.3F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(0F, 5.6F, 0F, 1.2566F, 0F, 0F));
        PartDefinition p_left_arm = p_torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(132, 59).addBox(-1.5F, -1.3F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(4.6F, -8.2F, -0.2F, -0.6283F, 0F, 0F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(26, 69).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(43, 78).addBox(-1.5F, 3.9F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0F, 5.2F, 0F, -0.5934F, 0F, 0F));
        PartDefinition p_horn = p_left_forearm.addOrReplaceChild("horn", CubeListBuilder.create()
                .texOffs(232, 78).addBox(-0.5F, -0.5F, -1.2F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(0F, 5.6F, 0F, 1.0472F, 0F, 0F));
        PartDefinition p_horn_bell = p_horn.addOrReplaceChild("horn_bell", CubeListBuilder.create()
                .texOffs(56, 78).addBox(-1F, -1F, -3.7F, 2F, 2F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(155, 78).addBox(-1.5F, -1.5F, -5.1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -1.2F, -0.5236F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
