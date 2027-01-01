package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Fechters unter den kleineren Herrschern (2.0): Wams mit Puffärmeln, Halskrause, Barett, Rapier (rapier) und Linkhand (dagger).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class FencerGeometry {
    public static final int TEXTURE_WIDTH = 512;
    public static final int TEXTURE_HEIGHT = 256;

    private FencerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(419, 29).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.38F, 0.02F, -0.28F))
                .texOffs(341, 74).addBox(-1.825F, 1F, -2.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(348, 74).addBox(-3.175F, 1F, -2.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(355, 74).addBox(-4.525F, 1F, -2.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(362, 74).addBox(-1.825F, 1F, 1.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(369, 74).addBox(-3.175F, 1F, 1.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(376, 74).addBox(-4.525F, 1F, 1.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(383, 74).addBox(-0.175F, 1F, -2.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(390, 74).addBox(1.175F, 1F, -2.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(397, 74).addBox(2.525F, 1F, -2.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(404, 74).addBox(-0.175F, 1F, 1.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(411, 74).addBox(1.175F, 1F, 1.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(418, 74).addBox(2.525F, 1F, 1.7F, 2F, 2F, 1F, new CubeDeformation(-0.375F, 0F, -0.2F))
                .texOffs(390, 29).addBox(-4F, -1.6F, -3F, 8F, 2F, 6F, new CubeDeformation(-0.05F, -0.2F, -0.4F))
                .texOffs(297, 69).addBox(-1F, -2.15F, -3.3F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.45F, -0.2F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(151, 17).addBox(-3.5F, -5.2F, -2F, 7F, 6F, 4F, new CubeDeformation(-0.3F, -0.4F, -0.1F))
                .texOffs(173, 48).addBox(-2F, -5F, -2.575F, 4F, 6F, 1F, new CubeDeformation(0F, -0.4F, -0.225F))
                .texOffs(133, 87).addBox(-0.5F, -4F, -2.9F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.3F))
                .texOffs(138, 87).addBox(-0.5F, -2.8F, -2.9F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.3F))
                .texOffs(143, 87).addBox(-0.5F, -1.6F, -2.9F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.3F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(33, 17).addBox(-4F, -7F, -2F, 8F, 7F, 4F, new CubeDeformation(-0.18F, 0.02F, 0.02F))
                .texOffs(68, 48).addBox(-3F, -6.4F, -2.7F, 6F, 6F, 1F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(197, 56).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.4F, -0.05F, -0.3F))
                .texOffs(148, 87).addBox(-0.5F, -6.19F, -3.1F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.19F, -0.3F))
                .texOffs(153, 87).addBox(-0.5F, -4.99F, -3.1F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.19F, -0.3F))
                .texOffs(158, 87).addBox(-0.5F, -3.79F, -3.1F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.19F, -0.3F))
                .texOffs(163, 87).addBox(-0.5F, -2.59F, -3.1F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.19F, -0.3F))
                .texOffs(168, 87).addBox(-0.5F, -1.39F, -3.1F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.19F, -0.3F))
                .texOffs(83, 48).addBox(-4.9F, -7.55F, -2.5F, 2F, 2F, 5F, new CubeDeformation(-0.4F, -0.35F, -0.4F))
                .texOffs(98, 48).addBox(2.9F, -7.55F, -2.5F, 2F, 2F, 5F, new CubeDeformation(-0.4F, -0.35F, -0.4F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(98, 56).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_face_m1 = p_head.addOrReplaceChild("face_m1", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(357, 79).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(304, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(311, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m1_r = p_face_m1.addOrReplaceChild("face_m1_r", CubeListBuilder.create()
                .texOffs(219, 83).addBox(-1.5F, -0.5225F, -0.55F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.2525F, -0.25F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_m1_l = p_face_m1.addOrReplaceChild("face_m1_l", CubeListBuilder.create()
                .texOffs(228, 83).addBox(-1.5F, -0.5225F, -0.55F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.2525F, -0.25F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m4 = p_head.addOrReplaceChild("face_m4", CubeListBuilder.create()
                .texOffs(33, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(318, 69).addBox(-0.5F, -4.9F, -4.825F, 1F, 2F, 2F, new CubeDeformation(-0.08F, -0.3F, -0.475F))
                .texOffs(173, 87).addBox(-0.5F, -3.5F, -4.225F, 1F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.035F))
                .texOffs(325, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(332, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m4_r = p_face_m4.addOrReplaceChild("face_m4_r", CubeListBuilder.create()
                .texOffs(237, 83).addBox(-1.5F, -0.52F, -0.54F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.28F, -0.26F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1745F));
        PartDefinition p_face_m4_l = p_face_m4.addOrReplaceChild("face_m4_l", CubeListBuilder.create()
                .texOffs(246, 83).addBox(-1.5F, -0.52F, -0.54F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.28F, -0.26F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1745F));
        PartDefinition p_face_m6 = p_head.addOrReplaceChild("face_m6", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(362, 79).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(339, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(346, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m6_r = p_face_m6.addOrReplaceChild("face_m6_r", CubeListBuilder.create()
                .texOffs(255, 83).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0524F));
        PartDefinition p_face_m6_l = p_face_m6.addOrReplaceChild("face_m6_l", CubeListBuilder.create()
                .texOffs(264, 83).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0524F));
        PartDefinition p_face_m8 = p_head.addOrReplaceChild("face_m8", CubeListBuilder.create()
                .texOffs(99, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(367, 79).addBox(-0.5F, -4.35F, -4.125F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.45F, -0.175F))
                .texOffs(353, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(360, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m8_r = p_face_m8.addOrReplaceChild("face_m8_r", CubeListBuilder.create()
                .texOffs(273, 83).addBox(-1.5F, -0.521F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.269F, -0.275F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m8_l = p_face_m8.addOrReplaceChild("face_m8_l", CubeListBuilder.create()
                .texOffs(282, 83).addBox(-1.5F, -0.521F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.269F, -0.275F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_m3 = p_head.addOrReplaceChild("face_m3", CubeListBuilder.create()
                .texOffs(132, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(425, 74).addBox(-1F, -4.4F, -4.225F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.075F))
                .texOffs(367, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(374, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m3_r = p_face_m3.addOrReplaceChild("face_m3_r", CubeListBuilder.create()
                .texOffs(291, 83).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_m3_l = p_face_m3.addOrReplaceChild("face_m3_l", CubeListBuilder.create()
                .texOffs(300, 83).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_f1 = p_head.addOrReplaceChild("face_f1", CubeListBuilder.create()
                .texOffs(165, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(372, 79).addBox(-0.5F, -4.35F, -4.125F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.45F, -0.175F))
                .texOffs(381, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(388, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f2 = p_head.addOrReplaceChild("face_f2", CubeListBuilder.create()
                .texOffs(198, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(377, 79).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(395, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(402, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f2_r = p_face_f2.addOrReplaceChild("face_f2_r", CubeListBuilder.create()
                .texOffs(309, 83).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_f2_l = p_face_f2.addOrReplaceChild("face_f2_l", CubeListBuilder.create()
                .texOffs(318, 83).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_f5 = p_head.addOrReplaceChild("face_f5", CubeListBuilder.create()
                .texOffs(231, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(382, 79).addBox(-0.5F, -4.35F, -4.125F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.45F, -0.175F))
                .texOffs(409, 69).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(416, 69).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_short = p_head.addOrReplaceChild("hair_short", CubeListBuilder.create()
                .texOffs(86, 39).addBox(-3.5F, -7.7F, 2.225F, 7F, 6F, 2F, new CubeDeformation(0F, -0.3F, -0.475F))
                .texOffs(140, 29).addBox(-3.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(231, 63).addBox(-3.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F))
                .texOffs(155, 29).addBox(2.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(240, 63).addBox(2.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_short_top = p_hair_short.addOrReplaceChild("hair_short_top", CubeListBuilder.create()
                .texOffs(235, 29).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(334, 48).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(432, 74).addBox(-3.55F, -7.7F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.15F))
                .texOffs(439, 74).addBox(-1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F))
                .texOffs(446, 74).addBox(-0.55F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.11F))
                .texOffs(453, 74).addBox(1.05F, -7.95F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.11F))
                .texOffs(460, 74).addBox(2.15F, -8.1F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.36F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_long = p_head.addOrReplaceChild("hair_long", CubeListBuilder.create()
                .texOffs(376, 17).addBox(-4F, -7.6F, 2.2F, 8F, 7F, 2F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(298, 0).addBox(-3.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(267, 48).addBox(-3.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F))
                .texOffs(311, 0).addBox(2.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(274, 48).addBox(2.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_long_top = p_hair_long.addOrReplaceChild("hair_long_top", CubeListBuilder.create()
                .texOffs(266, 29).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(357, 48).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(467, 74).addBox(-3.65F, -7.95F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.21F, -0.15F))
                .texOffs(417, 83).addBox(-2.15F, -7.75F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.07F))
                .texOffs(424, 83).addBox(0.35F, -7.75F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.01F, -0.11F))
                .texOffs(474, 74).addBox(1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_long_lock_r = p_hair_long.addOrReplaceChild("long_lock_r", CubeListBuilder.create()
                .texOffs(320, 63).addBox(-0.5F, -0.54F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.34F, -0.05F))
                .texOffs(500, 69).addBox(-0.5F, 2.53F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.33F, -0.176F)),
                PartPose.offsetAndRotation(-3.4F, -2.8F, -2.4F, 0F, 0F, 0.0698F));
        PartDefinition p_long_lock_l = p_hair_long.addOrReplaceChild("long_lock_l", CubeListBuilder.create()
                .texOffs(325, 63).addBox(-0.5F, -0.66F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.46F, -0.05F))
                .texOffs(505, 69).addBox(-0.5F, 2.22F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.42F, -0.176F)),
                PartPose.offsetAndRotation(3.4F, -2.8F, -2.4F, 0F, 0F, -0.0698F));
        PartDefinition p_long1 = p_hair_long.addOrReplaceChild("long1", CubeListBuilder.create()
                .texOffs(195, 48).addBox(-3.7F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, -0.25F))
                .texOffs(204, 48).addBox(-1.85F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.16F, -0.25F))
                .texOffs(213, 48).addBox(-0.05F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.12F, -0.25F))
                .texOffs(222, 48).addBox(1.75F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -0.9F, 3.1F, 0.1047F, 0F, 0F));
        PartDefinition p_long2 = p_long1.addOrReplaceChild("long2", CubeListBuilder.create()
                .texOffs(159, 56).addBox(-3.6F, -0.5F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(231, 48).addBox(-1.85F, -0.4F, -0.74F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.4F))
                .texOffs(168, 56).addBox(-0.1F, -0.2F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(249, 63).addBox(1.45F, -0.2F, -0.74F, 2F, 3F, 2F, new CubeDeformation(-0.25F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 4F, 0.1F, 0.0349F, 0F, 0F));
        PartDefinition p_hair_tail = p_head.addOrReplaceChild("hair_tail", CubeListBuilder.create()
                .texOffs(105, 39).addBox(-3.5F, -7.6F, 2.2F, 7F, 6F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(58, 17).addBox(-3.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F))
                .texOffs(73, 17).addBox(2.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_tail_top = p_hair_tail.addOrReplaceChild("hair_tail_top", CubeListBuilder.create()
                .texOffs(297, 29).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(380, 48).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(431, 83).addBox(-3.65F, -7.8F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(438, 83).addBox(-1.95F, -7.9F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.16F, -0.11F))
                .texOffs(445, 83).addBox(-0.25F, -7.9F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(452, 83).addBox(1.55F, -7.8F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tail1 = p_hair_tail.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(460, 63).addBox(-1F, -1.05F, -0.85F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.35F, -0.15F))
                .texOffs(184, 48).addBox(-1.5F, 0.15F, -0.75F, 3F, 5F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, -3.4F, 3.7F, 0.384F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(258, 63).addBox(-1F, -0.25F, -0.875F, 2F, 3F, 2F, new CubeDeformation(0F, -0.15F, -0.325F))
                .texOffs(423, 69).addBox(-1F, 1.9F, -0.425F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.5F, -0.025F)),
                PartPose.offsetAndRotation(0F, 4.6F, 0.2F, -0.1047F, 0F, 0F));
        PartDefinition p_hair_curls = p_head.addOrReplaceChild("hair_curls", CubeListBuilder.create()
                .texOffs(397, 17).addBox(-4F, -8F, 2.25F, 8F, 7F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(421, 0).addBox(-3.975F, -7.95F, -2.6F, 1F, 6F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.2F))
                .texOffs(436, 0).addBox(2.975F, -7.95F, -2.6F, 1F, 6F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_curls_top = p_hair_curls.addOrReplaceChild("hair_curls_top", CubeListBuilder.create()
                .texOffs(328, 29).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(403, 48).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(481, 74).addBox(-3.75F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(488, 74).addBox(-2.15F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.07F))
                .texOffs(495, 74).addBox(-0.65F, -7.9F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(502, 74).addBox(0.95F, -8.1F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.07F))
                .texOffs(0, 79).addBox(1.95F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_curl0 = p_hair_curls.addOrReplaceChild("curl0", CubeListBuilder.create()
                .texOffs(469, 63).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.24F)),
                PartPose.offsetAndRotation(-3.7F, -2.8F, -2F, 0F, 0F, 0.6632F));
        PartDefinition p_curl1 = p_hair_curls.addOrReplaceChild("curl1", CubeListBuilder.create()
                .texOffs(439, 56).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.16F)),
                PartPose.offsetAndRotation(-3.7F, -1.4F, -1F, 0.3491F, 0F, 0.9076F));
        PartDefinition p_curl2 = p_hair_curls.addOrReplaceChild("curl2", CubeListBuilder.create()
                .texOffs(450, 56).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(-3.7F, -2.2F, 0.8F, 0.6981F, 0F, 1.1519F));
        PartDefinition p_curl3 = p_hair_curls.addOrReplaceChild("curl3", CubeListBuilder.create()
                .texOffs(461, 56).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(-3.7F, -0.4F, 0.4F, 1.0472F, 0F, 1.3963F));
        PartDefinition p_curl4 = p_hair_curls.addOrReplaceChild("curl4", CubeListBuilder.create()
                .texOffs(472, 56).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.08F)),
                PartPose.offsetAndRotation(-3.7F, -1.2F, 2.4F, 1.3963F, 0F, 1.6406F));
        PartDefinition p_curl5 = p_hair_curls.addOrReplaceChild("curl5", CubeListBuilder.create()
                .texOffs(478, 63).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, 1.8F, 1.7453F, 0F, 1.885F));
        PartDefinition p_curl6 = p_hair_curls.addOrReplaceChild("curl6", CubeListBuilder.create()
                .texOffs(487, 63).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.24F)),
                PartPose.offsetAndRotation(3.7F, -2.8F, -2F, 0F, 0F, 0.6632F));
        PartDefinition p_curl7 = p_hair_curls.addOrReplaceChild("curl7", CubeListBuilder.create()
                .texOffs(483, 56).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.16F)),
                PartPose.offsetAndRotation(3.7F, -1.4F, -1F, 0.3491F, 0F, 0.9076F));
        PartDefinition p_curl8 = p_hair_curls.addOrReplaceChild("curl8", CubeListBuilder.create()
                .texOffs(494, 56).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(3.7F, -2.2F, 0.8F, 0.6981F, 0F, 1.1519F));
        PartDefinition p_curl9 = p_hair_curls.addOrReplaceChild("curl9", CubeListBuilder.create()
                .texOffs(0, 63).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(3.7F, -0.4F, 0.4F, 1.0472F, 0F, 1.3963F));
        PartDefinition p_curl10 = p_hair_curls.addOrReplaceChild("curl10", CubeListBuilder.create()
                .texOffs(11, 63).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.08F)),
                PartPose.offsetAndRotation(3.7F, -1.2F, 2.4F, 1.3963F, 0F, 1.6406F));
        PartDefinition p_curl11 = p_hair_curls.addOrReplaceChild("curl11", CubeListBuilder.create()
                .texOffs(496, 63).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, 1.8F, 1.7453F, 0F, 1.885F));
        PartDefinition p_curls1 = p_hair_curls.addOrReplaceChild("curls1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, -1.4F, 3.3F, 0.1047F, 0F, 0F));
        PartDefinition p_curl12 = p_curls1.addOrReplaceChild("curl12", CubeListBuilder.create()
                .texOffs(22, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(-2.8F, 0.4F, 0.1F, 0F, 0F, 0.5236F));
        PartDefinition p_curl13 = p_curls1.addOrReplaceChild("curl13", CubeListBuilder.create()
                .texOffs(33, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.15F)),
                PartPose.offsetAndRotation(-1F, 0.9F, 0.1F, 0F, 0F, 0.8203F));
        PartDefinition p_curl14 = p_curls1.addOrReplaceChild("curl14", CubeListBuilder.create()
                .texOffs(44, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0.9F, 0.7F, 0.1F, 0F, 0F, 1.117F));
        PartDefinition p_curl15 = p_curls1.addOrReplaceChild("curl15", CubeListBuilder.create()
                .texOffs(55, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(2.7F, 0.4F, 0.1F, 0F, 0F, 1.4137F));
        PartDefinition p_curl16 = p_curls1.addOrReplaceChild("curl16", CubeListBuilder.create()
                .texOffs(66, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(-2F, 2.4F, 0.1F, 0F, 0F, 1.7104F));
        PartDefinition p_curl17 = p_curls1.addOrReplaceChild("curl17", CubeListBuilder.create()
                .texOffs(77, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, 2.9F, 0.1F, 0F, 0F, 2.0071F));
        PartDefinition p_curl18 = p_curls1.addOrReplaceChild("curl18", CubeListBuilder.create()
                .texOffs(88, 63).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(1.9F, 2.4F, 0.1F, 0F, 0F, 2.3038F));
        PartDefinition p_hair_bun = p_head.addOrReplaceChild("hair_bun", CubeListBuilder.create()
                .texOffs(23, 39).addBox(-4F, -8F, 2.15F, 8F, 6F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.35F))
                .texOffs(88, 17).addBox(-3.925F, -7.95F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.075F, -0.45F, 0F))
                .texOffs(103, 17).addBox(2.925F, -7.95F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.075F, -0.45F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_bun_top = p_hair_bun.addOrReplaceChild("hair_bun_top", CubeListBuilder.create()
                .texOffs(359, 29).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(426, 48).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(7, 79).addBox(-3.65F, -8.05F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.15F))
                .texOffs(459, 83).addBox(-2.35F, -7.85F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.15F, -0.07F))
                .texOffs(466, 83).addBox(0.55F, -7.85F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.11F, -0.11F))
                .texOffs(14, 79).addBox(1.75F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bun = p_hair_bun.addOrReplaceChild("bun", CubeListBuilder.create()
                .texOffs(113, 48).addBox(-2F, -2F, -0.85F, 4F, 4F, 3F, new CubeDeformation(-0.3F, -0.4F, -0.25F))
                .texOffs(137, 56).addBox(-1.5F, -2F, -0.4F, 3F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.1F))
                .texOffs(348, 56).addBox(-2F, -1.5F, -0.4F, 4F, 3F, 2F, new CubeDeformation(0F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, -4.6F, 4.2F, -0.2443F, 0F, 0F));
        PartDefinition p_bun_pin = p_bun.addOrReplaceChild("bun_pin", CubeListBuilder.create()
                .texOffs(180, 83).addBox(-3.5F, -0.5F, 0.18F, 7F, 1F, 1F, new CubeDeformation(-0.3F, -0.32F, -0.32F))
                .texOffs(178, 87).addBox(2.85F, -0.5F, 0.18F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.12F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.6632F));
        PartDefinition p_bun_lock_r = p_hair_bun.addOrReplaceChild("bun_lock_r", CubeListBuilder.create()
                .texOffs(330, 63).addBox(-0.5F, -0.42F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.22F, -0.15F))
                .texOffs(0, 74).addBox(-0.5F, 2.84F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.276F, -0.24F, -0.248F)),
                PartPose.offsetAndRotation(-3.45F, -3.6F, -2.6F, -0.0698F, 0F, 0.0524F));
        PartDefinition p_bun_lock_l = p_hair_bun.addOrReplaceChild("bun_lock_l", CubeListBuilder.create()
                .texOffs(335, 63).addBox(-0.5F, -0.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(5, 74).addBox(-0.5F, 2.375F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.276F, -0.375F, -0.248F)),
                PartPose.offsetAndRotation(3.45F, -3.6F, -2.6F, -0.0698F, 0F, -0.0524F));
        PartDefinition p_hair_bald = p_head.addOrReplaceChild("hair_bald", CubeListBuilder.create()
                .texOffs(491, 48).addBox(-3.5F, -4.7F, 2.25F, 7F, 4F, 2F, new CubeDeformation(0F, -0.1F, -0.45F))
                .texOffs(240, 48).addBox(-3.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(267, 63).addBox(-3.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F))
                .texOffs(249, 48).addBox(2.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(276, 63).addBox(2.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bald_l = p_hair_bald.addOrReplaceChild("bald_l", CubeListBuilder.create()
                .texOffs(332, 74).addBox(-1.5F, -0.2F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.2F, 0F, -0.05F))
                .texOffs(21, 79).addBox(-1F, 1.325F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.325F, -0.176F)),
                PartPose.offsetAndRotation(1.6F, -1.2F, 3.3F, 0.1745F, 0F, -0.1047F));
        PartDefinition p_bald_r = p_hair_bald.addOrReplaceChild("bald_r", CubeListBuilder.create()
                .texOffs(0, 69).addBox(-1.5F, -0.58F, -0.5F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.38F, -0.05F))
                .texOffs(28, 79).addBox(-1F, 1.635F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.235F, -0.176F)),
                PartPose.offsetAndRotation(-1.6F, -1.2F, 3.3F, 0.1745F, 0F, 0.1047F));
        PartDefinition p_beard_goat = p_head.addOrReplaceChild("beard_goat", CubeListBuilder.create()
                .texOffs(35, 79).addBox(-1F, -1.45F, -4F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.15F, -0.1F))
                .texOffs(42, 79).addBox(-1F, -0.2F, -4.075F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.125F))
                .texOffs(183, 87).addBox(-0.5F, 1.15F, -4.175F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.05F, -0.185F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_goat_mr = p_beard_goat.addOrReplaceChild("beard_goat_mr", CubeListBuilder.create()
                .texOffs(473, 83).addBox(-1.631F, -0.5F, -0.625F, 2F, 1F, 1F, new CubeDeformation(-0.119F, -0.302F, -0.075F))
                .texOffs(188, 87).addBox(-2.201F, -0.428F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.101F, -0.302F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.1396F));
        PartDefinition p_beard_goat_ml = p_beard_goat.addOrReplaceChild("beard_goat_ml", CubeListBuilder.create()
                .texOffs(480, 83).addBox(-0.369F, -0.5F, -0.625F, 2F, 1F, 1F, new CubeDeformation(-0.119F, -0.302F, -0.075F))
                .texOffs(193, 87).addBox(1.201F, -0.428F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.101F, -0.302F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.1396F));
        PartDefinition p_beard_stache = p_head.addOrReplaceChild("beard_stache", CubeListBuilder.create()
                .texOffs(198, 87).addBox(-0.5F, -1.25F, -4.025F, 1F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.175F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_stache_mr = p_beard_stache.addOrReplaceChild("beard_stache_mr", CubeListBuilder.create()
                .texOffs(327, 83).addBox(-2.475F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(-0.2F, -2.4F, -3.55F, 0F, 0F, -0.2094F));
        PartDefinition p_beard_stache_mr2 = p_beard_stache_mr.addOrReplaceChild("beard_stache_mr2", CubeListBuilder.create()
                .texOffs(487, 83).addBox(-1.675F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(-2.1F, 0.05F, -0.15F, 0F, 0F, 0.6632F));
        PartDefinition p_beard_stache_mr3 = p_beard_stache_mr2.addOrReplaceChild("beard_stache_mr3", CubeListBuilder.create()
                .texOffs(203, 87).addBox(-0.9F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(-1.4F, 0F, 0F, 0F, 0F, 0.9076F));
        PartDefinition p_beard_stache_ml = p_beard_stache.addOrReplaceChild("beard_stache_ml", CubeListBuilder.create()
                .texOffs(336, 83).addBox(-0.525F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(0.2F, -2.4F, -3.55F, 0F, 0F, 0.2094F));
        PartDefinition p_beard_stache_ml2 = p_beard_stache_ml.addOrReplaceChild("beard_stache_ml2", CubeListBuilder.create()
                .texOffs(494, 83).addBox(-0.325F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(2.1F, 0.05F, -0.15F, 0F, 0F, -0.6632F));
        PartDefinition p_beard_stache_ml3 = p_beard_stache_ml2.addOrReplaceChild("beard_stache_ml3", CubeListBuilder.create()
                .texOffs(208, 87).addBox(-0.1F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(1.4F, 0F, 0F, 0F, 0F, -0.9076F));
        PartDefinition p_beard_full = p_head.addOrReplaceChild("beard_full", CubeListBuilder.create()
                .texOffs(302, 39).addBox(-4.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(430, 69).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(313, 39).addBox(2.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(437, 69).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(400, 63).addBox(-3F, -1.425F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.075F, -0.225F))
                .texOffs(345, 83).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(447, 63).addBox(-2F, -0.25F, -4F, 4F, 2F, 2F, new CubeDeformation(-0.1F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_full_mr = p_beard_full.addOrReplaceChild("beard_full_mr", CubeListBuilder.create()
                .texOffs(354, 83).addBox(-2.311F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(213, 87).addBox(-2.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.3491F));
        PartDefinition p_beard_full_ml = p_beard_full.addOrReplaceChild("beard_full_ml", CubeListBuilder.create()
                .texOffs(363, 83).addBox(-0.689F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(218, 87).addBox(1.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.3491F));
        PartDefinition p_crown_barony = p_head.addOrReplaceChild("crown_barony", CubeListBuilder.create()
                .texOffs(35, 83).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(56, 83).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(200, 39).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(217, 39).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(49, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(223, 87).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(228, 87).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(233, 87).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(238, 87).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(243, 87).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(248, 87).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(253, 87).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(258, 87).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(263, 87).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(268, 87).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(273, 87).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(278, 87).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(283, 87).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(288, 87).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(293, 87).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(298, 87).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(303, 87).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(308, 87).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(313, 87).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(318, 87).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(323, 87).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(328, 87).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F))
                .texOffs(333, 87).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(338, 87).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(343, 87).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_crown_county = p_head.addOrReplaceChild("crown_county", CubeListBuilder.create()
                .texOffs(77, 83).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(98, 83).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(234, 39).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(251, 39).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(56, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(348, 87).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cc0 = p_crown_county.addOrReplaceChild("cc0", CubeListBuilder.create()
                .texOffs(353, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(358, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(363, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(368, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(373, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-3.99F, -0.3F, -3.99F));
        PartDefinition p_cc1 = p_crown_county.addOrReplaceChild("cc1", CubeListBuilder.create()
                .texOffs(378, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(383, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(388, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(393, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(398, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-1.995F, -0.3F, -3.99F));
        PartDefinition p_cc2 = p_crown_county.addOrReplaceChild("cc2", CubeListBuilder.create()
                .texOffs(403, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(408, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(413, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(418, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(423, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(0F, -0.3F, -3.99F));
        PartDefinition p_cc3 = p_crown_county.addOrReplaceChild("cc3", CubeListBuilder.create()
                .texOffs(428, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(433, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(438, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(443, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(448, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(1.995F, -0.3F, -3.99F));
        PartDefinition p_cc4 = p_crown_county.addOrReplaceChild("cc4", CubeListBuilder.create()
                .texOffs(453, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(458, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(463, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(468, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(473, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(3.99F, -0.3F, -3.99F));
        PartDefinition p_cc5 = p_crown_county.addOrReplaceChild("cc5", CubeListBuilder.create()
                .texOffs(478, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(483, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(488, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(493, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(498, 87).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc6 = p_crown_county.addOrReplaceChild("cc6", CubeListBuilder.create()
                .texOffs(503, 87).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(508, 87).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(0, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(5, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(10, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(0F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc7 = p_crown_county.addOrReplaceChild("cc7", CubeListBuilder.create()
                .texOffs(15, 90).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(20, 90).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(25, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(30, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(35, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc8 = p_crown_county.addOrReplaceChild("cc8", CubeListBuilder.create()
                .texOffs(40, 90).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(45, 90).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(50, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(55, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(60, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc9 = p_crown_county.addOrReplaceChild("cc9", CubeListBuilder.create()
                .texOffs(65, 90).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(70, 90).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(75, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(80, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(85, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, -1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_cc10 = p_crown_county.addOrReplaceChild("cc10", CubeListBuilder.create()
                .texOffs(90, 90).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(95, 90).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(100, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(105, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(110, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc11 = p_crown_county.addOrReplaceChild("cc11", CubeListBuilder.create()
                .texOffs(115, 90).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(120, 90).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(125, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(130, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(135, 90).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_march = p_head.addOrReplaceChild("crown_march", CubeListBuilder.create()
                .texOffs(119, 83).addBox(-4.5F, -0.5F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(140, 83).addBox(-4.5F, -0.5F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(268, 39).addBox(-4.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(285, 39).addBox(3.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(63, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(140, 90).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(145, 90).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(150, 90).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(155, 90).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(160, 90).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(165, 90).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(170, 90).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(175, 90).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(180, 90).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(185, 90).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(190, 90).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(195, 90).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(200, 90).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(205, 90).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(210, 90).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(215, 90).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F))
                .texOffs(220, 90).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(225, 90).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(230, 90).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cm0 = p_crown_march.addOrReplaceChild("cm0", CubeListBuilder.create()
                .texOffs(235, 90).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(501, 83).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(240, 90).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(245, 90).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(-3.99F, -0.4F, -3.99F));
        PartDefinition p_cm2 = p_crown_march.addOrReplaceChild("cm2", CubeListBuilder.create()
                .texOffs(250, 90).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(0, 87).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(255, 90).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(260, 90).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(0F, -0.4F, -3.99F));
        PartDefinition p_cm4 = p_crown_march.addOrReplaceChild("cm4", CubeListBuilder.create()
                .texOffs(265, 90).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(7, 87).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(270, 90).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(275, 90).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(3.99F, -0.4F, -3.99F));
        PartDefinition p_cm6 = p_crown_march.addOrReplaceChild("cm6", CubeListBuilder.create()
                .texOffs(280, 90).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(14, 87).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(285, 90).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(290, 90).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.4F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cm8 = p_crown_march.addOrReplaceChild("cm8", CubeListBuilder.create()
                .texOffs(295, 90).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(21, 87).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(300, 90).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(305, 90).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cm10 = p_crown_march.addOrReplaceChild("cm10", CubeListBuilder.create()
                .texOffs(310, 90).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(28, 87).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(315, 90).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(320, 90).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_principality = p_head.addOrReplaceChild("crown_principality", CubeListBuilder.create()
                .texOffs(192, 74).addBox(-4.5F, -1.025F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(213, 74).addBox(-4.5F, -1.025F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(38, 29).addBox(-4.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(55, 29).addBox(3.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(70, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.31F))
                .texOffs(325, 90).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(118, 17).addBox(-4F, -2.25F, -4F, 8F, 2F, 8F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(365, 39).addBox(-3F, -3F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(128, 48).addBox(-0.5F, -3.7F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.18F, -0.2F, 0F))
                .texOffs(35, 87).addBox(-1F, -4.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.0536F, -0.0136F))
                .texOffs(387, 79).addBox(-0.5F, -5F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0536F, -0.38F, -0.0536F))
                .texOffs(77, 79).addBox(-0.5F, -4.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.0136F, -0.0136F, -0.38F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cp0 = p_crown_principality.addOrReplaceChild("cp0", CubeListBuilder.create()
                .texOffs(330, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(84, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(335, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(340, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(-3.99F, -0.5F, -3.99F));
        PartDefinition p_cp1 = p_crown_principality.addOrReplaceChild("cp1", CubeListBuilder.create()
                .texOffs(345, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(91, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(350, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(355, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(0F, -0.5F, -3.99F));
        PartDefinition p_cp2 = p_crown_principality.addOrReplaceChild("cp2", CubeListBuilder.create()
                .texOffs(360, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(98, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(365, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(370, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(3.99F, -0.5F, -3.99F));
        PartDefinition p_cp3 = p_crown_principality.addOrReplaceChild("cp3", CubeListBuilder.create()
                .texOffs(375, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(105, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(380, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(385, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp4 = p_crown_principality.addOrReplaceChild("cp4", CubeListBuilder.create()
                .texOffs(390, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(112, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(395, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(400, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp5 = p_crown_principality.addOrReplaceChild("cp5", CubeListBuilder.create()
                .texOffs(405, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(119, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(410, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(415, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp6 = p_crown_principality.addOrReplaceChild("cp6", CubeListBuilder.create()
                .texOffs(420, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(126, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(425, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(430, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cp7 = p_crown_principality.addOrReplaceChild("cp7", CubeListBuilder.create()
                .texOffs(435, 90).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(133, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(440, 90).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(445, 90).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_duchy = p_head.addOrReplaceChild("crown_duchy", CubeListBuilder.create()
                .texOffs(350, 63).addBox(-5F, -1.1F, -4.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(375, 63).addBox(-5F, -1.1F, 2.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(0, 29).addBox(-4.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(19, 29).addBox(2.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(0, 17).addBox(-4F, -3F, -4F, 8F, 3F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.3F))
                .texOffs(446, 29).addBox(-3F, -3.95F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, -0.45F, -0.2F))
                .texOffs(42, 87).addBox(-1F, -4.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.068F, -0.068F))
                .texOffs(392, 79).addBox(-0.5F, -5.4F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.028F, -0.4F, -0.028F))
                .texOffs(140, 79).addBox(-0.5F, -4.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.068F, -0.028F, -0.4F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cd0 = p_crown_duchy.addOrReplaceChild("cd0", CubeListBuilder.create()
                .texOffs(397, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(147, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(450, 90).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(455, 90).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(-3.99F, -0.8F, -3.99F));
        PartDefinition p_cd1 = p_crown_duchy.addOrReplaceChild("cd1", CubeListBuilder.create()
                .texOffs(402, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(154, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(460, 90).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(465, 90).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F))
                .texOffs(470, 90).addBox(-0.5F, -2.05F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.375F)),
                PartPose.offset(0F, -0.8F, -3.99F));
        PartDefinition p_cd2 = p_crown_duchy.addOrReplaceChild("cd2", CubeListBuilder.create()
                .texOffs(407, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(161, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(475, 90).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(480, 90).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(3.99F, -0.8F, -3.99F));
        PartDefinition p_cd3 = p_crown_duchy.addOrReplaceChild("cd3", CubeListBuilder.create()
                .texOffs(412, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(168, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(485, 90).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(490, 90).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd4 = p_crown_duchy.addOrReplaceChild("cd4", CubeListBuilder.create()
                .texOffs(417, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(175, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(495, 90).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(500, 90).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd5 = p_crown_duchy.addOrReplaceChild("cd5", CubeListBuilder.create()
                .texOffs(422, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(182, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(505, 90).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(0, 93).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd6 = p_crown_duchy.addOrReplaceChild("cd6", CubeListBuilder.create()
                .texOffs(427, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(189, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(5, 93).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(10, 93).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cd7 = p_crown_duchy.addOrReplaceChild("cd7", CubeListBuilder.create()
                .texOffs(432, 79).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(196, 79).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(15, 93).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(20, 93).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_cd_arch0 = p_crown_duchy.addOrReplaceChild("cd_arch0", CubeListBuilder.create()
                .texOffs(143, 48).addBox(-0.5F, -4.2F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cd_arch1 = p_crown_duchy.addOrReplaceChild("cd_arch1", CubeListBuilder.create()
                .texOffs(158, 48).addBox(-0.5F, -4.19F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.19F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_kingdom = p_head.addOrReplaceChild("crown_kingdom", CubeListBuilder.create()
                .texOffs(234, 74).addBox(-4.5F, -1.25F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(255, 74).addBox(-4.5F, -1.25F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(72, 29).addBox(-4.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(89, 29).addBox(3.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(100, 74).addBox(-4.5F, -1.725F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(123, 74).addBox(-4.5F, -1.725F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(124, 39).addBox(-4.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(143, 39).addBox(2.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(146, 74).addBox(-4.5F, 0.125F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(169, 74).addBox(-4.5F, 0.125F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(162, 39).addBox(-4.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(181, 39).addBox(2.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(203, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(25, 93).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(30, 93).addBox(-4.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(35, 93).addBox(3.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(347, 17).addBox(-3.5F, -2.8F, -3.5F, 7F, 2F, 7F)
                .texOffs(9, 69).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.4384F, -0.4384F))
                .texOffs(18, 69).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.3984F, -0.22F, -0.3984F))
                .texOffs(27, 69).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4384F, -0.3984F, -0.22F))
                .texOffs(40, 93).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.1976F, -0.1576F))
                .texOffs(45, 93).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1976F, -0.08F, -0.1976F))
                .texOffs(50, 93).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1576F, -0.1576F, -0.08F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_ck0 = p_crown_kingdom.addOrReplaceChild("ck0", CubeListBuilder.create()
                .texOffs(55, 93).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(210, 79).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(60, 93).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(65, 93).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(-3.99F, -1.1F, -3.99F));
        PartDefinition p_ck1 = p_crown_kingdom.addOrReplaceChild("ck1", CubeListBuilder.create()
                .texOffs(437, 79).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(217, 79).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(49, 87).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(70, 93).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(75, 93).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offset(0F, -1.1F, -3.99F));
        PartDefinition p_ck2 = p_crown_kingdom.addOrReplaceChild("ck2", CubeListBuilder.create()
                .texOffs(80, 93).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(224, 79).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(85, 93).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(90, 93).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(3.99F, -1.1F, -3.99F));
        PartDefinition p_ck3 = p_crown_kingdom.addOrReplaceChild("ck3", CubeListBuilder.create()
                .texOffs(95, 93).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(231, 79).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(100, 93).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(105, 93).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck4 = p_crown_kingdom.addOrReplaceChild("ck4", CubeListBuilder.create()
                .texOffs(442, 79).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(238, 79).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(56, 87).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(110, 93).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(115, 93).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(0F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck5 = p_crown_kingdom.addOrReplaceChild("ck5", CubeListBuilder.create()
                .texOffs(120, 93).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(245, 79).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(125, 93).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(130, 93).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck6 = p_crown_kingdom.addOrReplaceChild("ck6", CubeListBuilder.create()
                .texOffs(447, 79).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(252, 79).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(63, 87).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(135, 93).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(140, 93).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck7 = p_crown_kingdom.addOrReplaceChild("ck7", CubeListBuilder.create()
                .texOffs(452, 79).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(259, 79).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(70, 87).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(145, 93).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(150, 93).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_ck_arch0a = p_crown_kingdom.addOrReplaceChild("ck_arch0a", CubeListBuilder.create()
                .texOffs(36, 69).addBox(-0.5F, -0.575F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0a2 = p_ck_arch0a.addOrReplaceChild("ck_arch0a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0a1 = p_ck_arch0a.addOrReplaceChild("ck_arch0a1", CubeListBuilder.create()
                .texOffs(45, 69).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch0b = p_crown_kingdom.addOrReplaceChild("ck_arch0b", CubeListBuilder.create()
                .texOffs(54, 69).addBox(-0.5F, -0.575F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0b2 = p_ck_arch0b.addOrReplaceChild("ck_arch0b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0b1 = p_ck_arch0b.addOrReplaceChild("ck_arch0b1", CubeListBuilder.create()
                .texOffs(63, 69).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1a = p_crown_kingdom.addOrReplaceChild("ck_arch1a", CubeListBuilder.create()
                .texOffs(72, 69).addBox(-0.5F, -0.565F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1a2 = p_ck_arch1a.addOrReplaceChild("ck_arch1a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1a1 = p_ck_arch1a.addOrReplaceChild("ck_arch1a1", CubeListBuilder.create()
                .texOffs(81, 69).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1b = p_crown_kingdom.addOrReplaceChild("ck_arch1b", CubeListBuilder.create()
                .texOffs(90, 69).addBox(-0.5F, -0.565F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1b2 = p_ck_arch1b.addOrReplaceChild("ck_arch1b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1b1 = p_ck_arch1b.addOrReplaceChild("ck_arch1b1", CubeListBuilder.create()
                .texOffs(99, 69).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_hat = p_head.addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(324, 0).addBox(-5F, -1.75F, -4.95F, 10F, 2F, 10F, new CubeDeformation(-0.3F, -0.25F, -0.45F))
                .texOffs(451, 0).addBox(-4.5F, -2.9F, -4.45F, 9F, 2F, 9F, new CubeDeformation(-0.3F, -0.4F, -0.45F))
                .texOffs(390, 39).addBox(-3F, -3.15F, -2.9F, 6F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(108, 69).addBox(3.2F, -2.2F, -1.7F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(0F, -7F, 0.2F, -0.0698F, 0F, 0.1396F));
        PartDefinition p_feather0 = p_hat.addOrReplaceChild("feather0", CubeListBuilder.create()
                .texOffs(281, 48).addBox(-0.5F, -4.36F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.24F, -0.44F, -0.25F))
                .texOffs(457, 79).addBox(-0.5F, -5.648F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.048F, -0.02F)),
                PartPose.offsetAndRotation(4.4F, -1.2F, -0.6F, -0.2793F, 0F, 0.2793F));
        PartDefinition p_feather1 = p_hat.addOrReplaceChild("feather1", CubeListBuilder.create()
                .texOffs(351, 39).addBox(-0.5F, -5.35F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.24F, -0.45F, -0.15F))
                .texOffs(285, 63).addBox(-0.5F, -7.31F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3F, -0.31F, -0.456F)),
                PartPose.offsetAndRotation(4.56F, -1.2F, -0.6F, -0.5934F, 0F, 0.2793F));
        PartDefinition p_feather2 = p_hat.addOrReplaceChild("feather2", CubeListBuilder.create()
                .texOffs(358, 39).addBox(-0.5F, -5.49F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.24F, -0.31F, -0.2F))
                .texOffs(292, 63).addBox(-0.5F, -7.642F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3F, -0.242F, -0.488F)),
                PartPose.offsetAndRotation(4.28F, -1.2F, -0.6F, -0.9076F, 0F, 0.2793F));
        PartDefinition p_feather3 = p_hat.addOrReplaceChild("feather3", CubeListBuilder.create()
                .texOffs(288, 48).addBox(-0.5F, -4.57F, -1F, 1F, 5F, 2F, new CubeDeformation(-0.24F, -0.23F, -0.35F))
                .texOffs(10, 74).addBox(-0.5F, -6.646F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.446F, -0.084F)),
                PartPose.offsetAndRotation(4.48F, -1.2F, -0.6F, -1.2217F, 0F, 0.2793F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(258, 17).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(170, 29).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.12F))
                .texOffs(461, 39).addBox(-2F, 2F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(449, 48).addBox(-2.5F, 1.45F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.25F, -0.45F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(111, 56).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.02F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_rapier = p_weapon_r.addOrReplaceChild("rapier", CubeListBuilder.create()
                .texOffs(295, 48).addBox(-0.5F, -3F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.18F, -0.4F, -0.18F))
                .texOffs(177, 56).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1285F, -0.3F, -0.1285F))
                .texOffs(266, 79).addBox(-0.5F, 1.975F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2627F, -0.325F, -0.4272F))
                .texOffs(77, 87).addBox(-1F, 1.975F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4272F, -0.337F, -0.2627F))
                .texOffs(273, 79).addBox(-0.5F, 2.625F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1939F, -0.025F, -0.2609F))
                .texOffs(84, 87).addBox(-1F, 2.625F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2609F, -0.037F, -0.1939F))
                .texOffs(155, 93).addBox(-0.5F, 3.3F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.164F, -0.3F, -0.164F))
                .texOffs(117, 69).addBox(-0.5F, -3.325F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0025F, -0.275F, -0.299F))
                .texOffs(372, 83).addBox(-1.5F, -3.325F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.299F, -0.287F, -0.0025F))
                .texOffs(361, 56).addBox(-1F, -3.725F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2346F, -0.275F, -0.1522F))
                .texOffs(306, 74).addBox(-2F, -3.725F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.1522F, -0.287F, -0.2346F))
                .texOffs(38, 56).addBox(-1F, -4.05F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.139F, -0.35F, -0.4213F))
                .texOffs(276, 74).addBox(-2.5F, -4.05F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4213F, -0.362F, -0.139F))
                .texOffs(444, 69).addBox(-0.5F, -5.5F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.38F))
                .texOffs(299, 63).addBox(-0.5F, -8F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.445F, -0.26F, -0.38F))
                .texOffs(15, 74).addBox(-0.5F, -8F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.221F))
                .texOffs(306, 63).addBox(-0.5F, -10.4F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.401F, -0.26F, -0.4275F))
                .texOffs(20, 74).addBox(-0.5F, -10.4F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3073F, -0.3F, -0.2424F))
                .texOffs(313, 63).addBox(-0.5F, -12.8F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.445F, -0.26F, -0.475F))
                .texOffs(25, 74).addBox(-0.5F, -12.8F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3225F, -0.3F, -0.2637F))
                .texOffs(30, 74).addBox(-0.5F, -15.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.401F, -0.26F, -0.0225F))
                .texOffs(35, 74).addBox(-0.5F, -15.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3297F, -0.3F, -0.2851F))
                .texOffs(40, 74).addBox(-0.5F, -17.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.445F, -0.3F, -0.07F))
                .texOffs(45, 74).addBox(-0.5F, -17.6F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.345F, -0.3F, -0.3065F))
                .texOffs(50, 74).addBox(-0.5F, -20F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.441F, -0.3F, -0.1175F))
                .texOffs(55, 74).addBox(-0.5F, -20F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3522F, -0.3F, -0.3279F))
                .texOffs(60, 74).addBox(-0.5F, -22.4F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.445F, -0.3F, -0.165F))
                .texOffs(65, 74).addBox(-0.5F, -22.4F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3675F, -0.3F, -0.3493F))
                .texOffs(70, 74).addBox(-0.5F, -24.8F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.441F, -0.3F, -0.2125F))
                .texOffs(75, 74).addBox(-0.5F, -24.8F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3748F, -0.3F, -0.3706F))
                .texOffs(80, 74).addBox(-0.5F, -27.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.445F, -0.3F, -0.368F))
                .texOffs(85, 74).addBox(-0.5F, -27.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.39F, -0.3F, -0.4406F))
                .texOffs(160, 93).addBox(-0.5F, -27.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.46F, -0.05F, -0.43F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_rapier_o = p_rapier.addOrReplaceChild("rapier_o", CubeListBuilder.create()
                .texOffs(300, 48).addBox(-0.5F, -3F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.18F, -0.412F, -0.18F))
                .texOffs(182, 56).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.1285F, -0.312F, -0.1285F))
                .texOffs(280, 79).addBox(-0.5F, 1.975F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2627F, -0.349F, -0.4272F))
                .texOffs(91, 87).addBox(-1F, 1.975F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4272F, -0.361F, -0.2627F))
                .texOffs(287, 79).addBox(-0.5F, 2.625F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1939F, -0.049F, -0.2609F))
                .texOffs(98, 87).addBox(-1F, 2.625F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.2609F, -0.061F, -0.1939F))
                .texOffs(165, 93).addBox(-0.5F, 3.3F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.164F, -0.312F, -0.164F))
                .texOffs(126, 69).addBox(-0.5F, -3.325F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0025F, -0.299F, -0.299F))
                .texOffs(381, 83).addBox(-1.5F, -3.325F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.299F, -0.311F, -0.0025F))
                .texOffs(374, 56).addBox(-1F, -3.725F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2346F, -0.299F, -0.1522F))
                .texOffs(319, 74).addBox(-2F, -3.725F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.1522F, -0.311F, -0.2346F))
                .texOffs(53, 56).addBox(-1F, -4.05F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.139F, -0.374F, -0.4213F))
                .texOffs(291, 74).addBox(-2.5F, -4.05F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4213F, -0.386F, -0.139F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_rapier_w208 = p_rapier.addOrReplaceChild("rapier_w208", CubeListBuilder.create()
                .texOffs(170, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, -1.925F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_rapier_w209 = p_rapier.addOrReplaceChild("rapier_w209", CubeListBuilder.create()
                .texOffs(175, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, -1.375F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_rapier_w210 = p_rapier.addOrReplaceChild("rapier_w210", CubeListBuilder.create()
                .texOffs(180, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, -0.825F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_rapier_w211 = p_rapier.addOrReplaceChild("rapier_w211", CubeListBuilder.create()
                .texOffs(185, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, -0.275F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_rapier_w212 = p_rapier.addOrReplaceChild("rapier_w212", CubeListBuilder.create()
                .texOffs(190, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, 0.275F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_rapier_w213 = p_rapier.addOrReplaceChild("rapier_w213", CubeListBuilder.create()
                .texOffs(195, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, 0.825F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_rapier_w214 = p_rapier.addOrReplaceChild("rapier_w214", CubeListBuilder.create()
                .texOffs(200, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, 1.375F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_rapier_w215 = p_rapier.addOrReplaceChild("rapier_w215", CubeListBuilder.create()
                .texOffs(205, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0248F, -0.302F, -0.0248F)),
                PartPose.offsetAndRotation(0F, 1.925F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_quill_a = p_rapier.addOrReplaceChild("quill_a", CubeListBuilder.create()
                .texOffs(135, 69).addBox(-0.5F, -0.5F, -2.55F, 1F, 1F, 3F, new CubeDeformation(-0.28F, -0.28F, -0.45F)),
                PartPose.offsetAndRotation(0F, -2.7F, -1.1F, 0.2094F, 0F, 0F));
        PartDefinition p_quill2_a = p_quill_a.addOrReplaceChild("quill2_a", CubeListBuilder.create()
                .texOffs(294, 79).addBox(-0.5F, -0.5F, -1.6F, 1F, 1F, 2F, new CubeDeformation(-0.32F, -0.32F, -0.4F))
                .texOffs(210, 93).addBox(-0.5F, -0.5F, -1.875F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.18F, -0.175F)),
                PartPose.offsetAndRotation(0F, 0F, -2F, 0.384F, 0F, 0F));
        PartDefinition p_quill_b = p_rapier.addOrReplaceChild("quill_b", CubeListBuilder.create()
                .texOffs(144, 69).addBox(-0.5F, -0.5F, -0.45F, 1F, 1F, 3F, new CubeDeformation(-0.28F, -0.28F, -0.45F)),
                PartPose.offsetAndRotation(0F, -2.7F, 1.1F, 0.2094F, 0F, 0F));
        PartDefinition p_quill2_b = p_quill_b.addOrReplaceChild("quill2_b", CubeListBuilder.create()
                .texOffs(301, 79).addBox(-0.5F, -0.5F, -0.4F, 1F, 1F, 2F, new CubeDeformation(-0.32F, -0.32F, -0.4F))
                .texOffs(215, 93).addBox(-0.5F, -0.5F, 0.875F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.18F, -0.175F)),
                PartPose.offsetAndRotation(0F, 0F, 2F, 0.384F, 0F, 0F));
        PartDefinition p_bow0 = p_rapier.addOrReplaceChild("bow0", CubeListBuilder.create()
                .texOffs(90, 74).addBox(-0.5F, -0.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.3F)),
                PartPose.offsetAndRotation(0F, -2.8F, -1.7F, -0.2443F, 0F, 0F));
        PartDefinition p_bow1 = p_bow0.addOrReplaceChild("bow1", CubeListBuilder.create()
                .texOffs(95, 74).addBox(-0.5F, -0.3F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.31F, -0.3F, -0.31F)),
                PartPose.offsetAndRotation(0F, 2.5F, 0F, 0.4538F, 0F, 0F));
        PartDefinition p_bow2 = p_bow1.addOrReplaceChild("bow2", CubeListBuilder.create()
                .texOffs(462, 79).addBox(-0.5F, -0.25F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.32F, -0.25F, -0.32F)),
                PartPose.offsetAndRotation(0F, 2.3F, 0F, 0.733F, 0F, 0F));
        PartDefinition p_side0_r = p_rapier.addOrReplaceChild("side0_r", CubeListBuilder.create()
                .texOffs(467, 79).addBox(-0.5F, -0.15F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.15F, -0.33F)),
                PartPose.offsetAndRotation(-1.6F, -2.7F, -0.4F, 0F, 0F, -0.1745F));
        PartDefinition p_side1_r = p_side0_r.addOrReplaceChild("side1_r", CubeListBuilder.create()
                .texOffs(472, 79).addBox(-0.5F, -0.25F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.34F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(0F, 1.6F, 0F, 0.5934F, 0F, -0.4538F));
        PartDefinition p_side0_l = p_rapier.addOrReplaceChild("side0_l", CubeListBuilder.create()
                .texOffs(477, 79).addBox(-0.5F, -0.15F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.15F, -0.33F)),
                PartPose.offsetAndRotation(1.6F, -2.7F, -0.4F, 0F, 0F, 0.1745F));
        PartDefinition p_side1_l = p_side0_l.addOrReplaceChild("side1_l", CubeListBuilder.create()
                .texOffs(482, 79).addBox(-0.5F, -0.25F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.34F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(0F, 1.6F, 0F, 0.5934F, 0F, 0.4538F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(271, 17).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.2F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(183, 29).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.12F))
                .texOffs(478, 39).addBox(-2F, 2F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(470, 48).addBox(-2.5F, 1.45F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.25F, -0.45F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(124, 56).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.02F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_dagger = p_weapon_l.addOrReplaceChild("dagger", CubeListBuilder.create()
                .texOffs(187, 56).addBox(-0.5F, -2.45F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.196F, -0.15F, -0.196F))
                .texOffs(340, 63).addBox(-0.5F, -2F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1422F, 0F, -0.1422F))
                .texOffs(308, 79).addBox(-0.5F, 2.05F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2321F, -0.05F, -0.3533F))
                .texOffs(105, 87).addBox(-1F, 2.05F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3533F, -0.062F, -0.2321F))
                .texOffs(451, 69).addBox(-0.5F, -4.25F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.24F, -0.35F, -0.28F))
                .texOffs(458, 69).addBox(-0.5F, -5.5571F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.445F, -0.2029F, -0.4F))
                .texOffs(487, 79).addBox(-0.5F, -5.5571F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.2429F, -0.23F))
                .texOffs(465, 69).addBox(-0.5F, -7.0714F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.401F, -0.2029F, -0.4633F))
                .texOffs(492, 79).addBox(-0.5F, -7.0714F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.311F, -0.2429F, -0.2585F))
                .texOffs(497, 79).addBox(-0.5F, -8.5857F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.2429F, -0.0267F))
                .texOffs(502, 79).addBox(-0.5F, -8.5857F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.2429F, -0.287F))
                .texOffs(507, 79).addBox(-0.5F, -10.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.2429F, -0.09F))
                .texOffs(0, 83).addBox(-0.5F, -10.1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.341F, -0.2429F, -0.3155F))
                .texOffs(5, 83).addBox(-0.5F, -11.6143F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.2429F, -0.1533F))
                .texOffs(10, 83).addBox(-0.5F, -11.6143F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.36F, -0.2429F, -0.344F))
                .texOffs(15, 83).addBox(-0.5F, -13.1286F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.2429F, -0.2167F))
                .texOffs(20, 83).addBox(-0.5F, -13.1286F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.371F, -0.2429F, -0.3725F))
                .texOffs(25, 83).addBox(-0.5F, -14.6429F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.2429F, -0.379F))
                .texOffs(30, 83).addBox(-0.5F, -14.6429F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.39F, -0.2429F, -0.4456F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_dagger_o = p_dagger.addOrReplaceChild("dagger_o", CubeListBuilder.create()
                .texOffs(192, 56).addBox(-0.5F, -2.45F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.196F, -0.162F, -0.196F))
                .texOffs(345, 63).addBox(-0.5F, -2F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1422F, -0.012F, -0.1422F))
                .texOffs(315, 79).addBox(-0.5F, 2.05F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2321F, -0.074F, -0.3533F))
                .texOffs(112, 87).addBox(-1F, 2.05F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3533F, -0.086F, -0.2321F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_dagger_w229 = p_dagger.addOrReplaceChild("dagger_w229", CubeListBuilder.create()
                .texOffs(220, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, -1.7143F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_dagger_w230 = p_dagger.addOrReplaceChild("dagger_w230", CubeListBuilder.create()
                .texOffs(225, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, -1.1429F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_dagger_w231 = p_dagger.addOrReplaceChild("dagger_w231", CubeListBuilder.create()
                .texOffs(230, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, -0.5714F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_dagger_w232 = p_dagger.addOrReplaceChild("dagger_w232", CubeListBuilder.create()
                .texOffs(235, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_dagger_w233 = p_dagger.addOrReplaceChild("dagger_w233", CubeListBuilder.create()
                .texOffs(240, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, 0.5714F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_dagger_w234 = p_dagger.addOrReplaceChild("dagger_w234", CubeListBuilder.create()
                .texOffs(245, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, 1.1429F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_dagger_w235 = p_dagger.addOrReplaceChild("dagger_w235", CubeListBuilder.create()
                .texOffs(250, 93).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0424F, -0.302F, -0.0424F)),
                PartPose.offsetAndRotation(0F, 1.7143F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_catch_a = p_dagger.addOrReplaceChild("catch_a", CubeListBuilder.create()
                .texOffs(153, 69).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.26F, -0.26F, 0F))
                .texOffs(255, 93).addBox(-0.5F, -0.5F, -3.6F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.14F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.5F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_catch_b = p_dagger.addOrReplaceChild("catch_b", CubeListBuilder.create()
                .texOffs(162, 69).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 3F, new CubeDeformation(-0.26F, -0.26F, 0F))
                .texOffs(260, 93).addBox(-0.5F, -0.5F, 2.6F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.14F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.5F, 0F, 0.2793F, 0F, 0F));
        PartDefinition p_sail0 = p_dagger.addOrReplaceChild("sail0", CubeListBuilder.create()
                .texOffs(197, 83).addBox(-2F, -0.1F, -0.5F, 4F, 1F, 1F, new CubeDeformation(-0.488F, -0.1F, -0.34F)),
                PartPose.offsetAndRotation(0F, -2.5F, -1.55F, -0.0698F, 0F, 0F));
        PartDefinition p_sail1 = p_dagger.addOrReplaceChild("sail1", CubeListBuilder.create()
                .texOffs(390, 83).addBox(-1.5F, -0.1F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.24F, -0.1F, -0.34F)),
                PartPose.offsetAndRotation(0F, -1.75F, -1.5F, -0.0698F, 0F, 0F));
        PartDefinition p_sail2 = p_dagger.addOrReplaceChild("sail2", CubeListBuilder.create()
                .texOffs(119, 87).addBox(-1F, -0.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.028F, -0.1F, -0.34F)),
                PartPose.offsetAndRotation(0F, -1F, -1.45F, -0.0698F, 0F, 0F));
        PartDefinition p_sail3 = p_dagger.addOrReplaceChild("sail3", CubeListBuilder.create()
                .texOffs(126, 87).addBox(-1F, -0.1F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.316F, -0.1F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.25F, -1.4F, -0.0698F, 0F, 0F));
        PartDefinition p_sail4 = p_dagger.addOrReplaceChild("sail4", CubeListBuilder.create()
                .texOffs(265, 93).addBox(-0.5F, -0.1F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.068F, -0.1F, -0.34F)),
                PartPose.offsetAndRotation(0F, 0.5F, -1.35F, -0.0698F, 0F, 0F));
        PartDefinition p_sail5 = p_dagger.addOrReplaceChild("sail5", CubeListBuilder.create()
                .texOffs(270, 93).addBox(-0.5F, -0.15F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2552F, -0.15F, -0.34F)),
                PartPose.offsetAndRotation(0F, 1.25F, -1.3F, -0.0698F, 0F, 0F));
        PartDefinition p_wrap_arm = p_arm_l.addOrReplaceChild("wrap_arm", CubeListBuilder.create()
                .texOffs(495, 39).addBox(-2F, 0.6F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.15F, 0F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_puff1_r = p_shoulder_r.addOrReplaceChild("puff1_r", CubeListBuilder.create()
                .texOffs(418, 17).addBox(-2.8F, -2.1F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.4F, -0.1F, -0.1F))
                .texOffs(106, 29).addBox(-2.3F, -2.5F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.3F, -0.1F, 0F))
                .texOffs(216, 56).addBox(-2.35F, 2.1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_puff3_r = p_shoulder_r.addOrReplaceChild("puff3_r", CubeListBuilder.create()
                .texOffs(174, 17).addBox(-2.9F, -2.5F, -3F, 5F, 4F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(220, 17).addBox(-2.35F, -2.8F, -2.5F, 4F, 5F, 5F, new CubeDeformation(-0.05F, 0F, -0.3F))
                .texOffs(0, 56).addBox(-2.6F, 1.8F, -2.5F, 4F, 1F, 5F, new CubeDeformation(-0.1F, -0.1F, -0.2F))
                .texOffs(68, 56).addBox(-1.75F, 2.45F, -2F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.05F, -0.15F))
                .texOffs(318, 56).addBox(-0.7F, -3.2F, -2F, 3F, 1F, 4F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_puff1_l = p_shoulder_l.addOrReplaceChild("puff1_l", CubeListBuilder.create()
                .texOffs(439, 17).addBox(-2.2F, -2.1F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.4F, -0.1F, -0.1F))
                .texOffs(123, 29).addBox(-1.7F, -2.5F, -2F, 4F, 5F, 4F, new CubeDeformation(-0.3F, -0.1F, 0F))
                .texOffs(233, 56).addBox(-1.65F, 2.1F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.45F, -0.2F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_puff3_l = p_shoulder_l.addOrReplaceChild("puff3_l", CubeListBuilder.create()
                .texOffs(197, 17).addBox(-2.1F, -2.5F, -3F, 5F, 4F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.3F))
                .texOffs(239, 17).addBox(-1.65F, -2.8F, -2.5F, 4F, 5F, 5F, new CubeDeformation(-0.05F, 0F, -0.3F))
                .texOffs(19, 56).addBox(-1.4F, 1.8F, -2.5F, 4F, 1F, 5F, new CubeDeformation(-0.1F, -0.1F, -0.2F))
                .texOffs(83, 56).addBox(-1.25F, 2.45F, -2F, 3F, 2F, 4F, new CubeDeformation(-0.05F, -0.05F, -0.15F))
                .texOffs(333, 56).addBox(-2.3F, -3.2F, -2F, 3F, 1F, 4F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shirt = p_chest.addOrReplaceChild("shirt", CubeListBuilder.create()
                .texOffs(196, 29).addBox(-2.5F, -7.6F, -2.8F, 5F, 8F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_lapel_r = p_shirt.addOrReplaceChild("lapel_r", CubeListBuilder.create()
                .texOffs(324, 39).addBox(-2.2F, -3.6F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(-2F, -3.6F, -2.5F, 0F, -0.4538F, -0.0698F));
        PartDefinition p_lapel_l = p_shirt.addOrReplaceChild("lapel_l", CubeListBuilder.create()
                .texOffs(333, 39).addBox(-0.8F, -3.6F, -0.5F, 3F, 7F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(2F, -3.6F, -2.5F, 0F, 0.4538F, 0.0698F));
        PartDefinition p_breast2 = p_chest.addOrReplaceChild("breast2", CubeListBuilder.create()
                .texOffs(394, 0).addBox(-4F, -6.4F, -2.525F, 8F, 7F, 5F, new CubeDeformation(0.03F, -0.37F, -0.145F))
                .texOffs(0, 48).addBox(-3.5F, -5.95F, -3.15F, 7F, 6F, 1F, new CubeDeformation(-0.3F, -0.35F, -0.05F))
                .texOffs(148, 56).addBox(-2F, -5.2F, -3.7F, 4F, 5F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget2 = p_chest.addOrReplaceChild("gorget2", CubeListBuilder.create()
                .texOffs(415, 39).addBox(-3F, -8.15F, -2.55F, 6F, 2F, 5F, new CubeDeformation(-0.1F, -0.25F, -0.05F))
                .texOffs(208, 83).addBox(-2F, -6.6F, -3.05F, 4F, 1F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_breast3 = p_chest.addOrReplaceChild("breast3", CubeListBuilder.create()
                .texOffs(365, 0).addBox(-4.5F, -6.5F, -2.525F, 9F, 7F, 5F, new CubeDeformation(-0.37F, -0.27F, -0.045F))
                .texOffs(17, 48).addBox(-3.5F, -6F, -3.25F, 7F, 6F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.05F))
                .texOffs(271, 0).addBox(-5F, -8F, -5.1F, 10F, 10F, 3F, new CubeDeformation(-1.75F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_collar3 = p_chest.addOrReplaceChild("collar3", CubeListBuilder.create()
                .texOffs(305, 48).addBox(-5F, -1.25F, -0.75F, 10F, 2F, 4F, new CubeDeformation(-0.4F, -0.05F, -0.15F))
                .texOffs(387, 56).addBox(-4.65F, -1.05F, -3.05F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.05F, -0.35F))
                .texOffs(472, 69).addBox(-3.8F, 0.5F, -3.1F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(400, 56).addBox(1.65F, -1.05F, -3.05F, 3F, 2F, 3F, new CubeDeformation(-0.15F, -0.05F, -0.35F))
                .texOffs(479, 69).addBox(1.8F, 0.5F, -3.1F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_ruff = p_chest.addOrReplaceChild("ruff", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, -7.7F, -0.1F, 0.1047F, 0F, 0F));
        PartDefinition p_ruff0 = p_ruff.addOrReplaceChild("ruff0", CubeListBuilder.create()
                .texOffs(99, 63).addBox(-1F, -1F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(171, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.2618F, 0F));
        PartDefinition p_ruff1 = p_ruff.addOrReplaceChild("ruff1", CubeListBuilder.create()
                .texOffs(110, 63).addBox(-1F, -0.97F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(180, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_ruff2 = p_ruff.addOrReplaceChild("ruff2", CubeListBuilder.create()
                .texOffs(121, 63).addBox(-1F, -1F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(189, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.309F, 0F));
        PartDefinition p_ruff3 = p_ruff.addOrReplaceChild("ruff3", CubeListBuilder.create()
                .texOffs(132, 63).addBox(-1F, -0.97F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(198, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.8326F, 0F));
        PartDefinition p_ruff4 = p_ruff.addOrReplaceChild("ruff4", CubeListBuilder.create()
                .texOffs(143, 63).addBox(-1F, -1F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(207, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 2.3562F, 0F));
        PartDefinition p_ruff5 = p_ruff.addOrReplaceChild("ruff5", CubeListBuilder.create()
                .texOffs(154, 63).addBox(-1F, -0.97F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(216, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 2.8798F, 0F));
        PartDefinition p_ruff6 = p_ruff.addOrReplaceChild("ruff6", CubeListBuilder.create()
                .texOffs(165, 63).addBox(-1F, -1F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(225, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 3.4034F, 0F));
        PartDefinition p_ruff7 = p_ruff.addOrReplaceChild("ruff7", CubeListBuilder.create()
                .texOffs(176, 63).addBox(-1F, -0.97F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(234, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 3.927F, 0F));
        PartDefinition p_ruff8 = p_ruff.addOrReplaceChild("ruff8", CubeListBuilder.create()
                .texOffs(187, 63).addBox(-1F, -1F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(243, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 4.4506F, 0F));
        PartDefinition p_ruff9 = p_ruff.addOrReplaceChild("ruff9", CubeListBuilder.create()
                .texOffs(198, 63).addBox(-1F, -0.97F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(252, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 4.9742F, 0F));
        PartDefinition p_ruff10 = p_ruff.addOrReplaceChild("ruff10", CubeListBuilder.create()
                .texOffs(209, 63).addBox(-1F, -1F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(261, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 5.4978F, 0F));
        PartDefinition p_ruff11 = p_ruff.addOrReplaceChild("ruff11", CubeListBuilder.create()
                .texOffs(220, 63).addBox(-1F, -0.97F, -3.95F, 2F, 2F, 3F, new CubeDeformation(-0.05F, -0.45F, -0.25F))
                .texOffs(270, 69).addBox(-1F, -1F, -3.525F, 2F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.075F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 6.0214F, 0F));
        PartDefinition p_order = p_chest.addOrReplaceChild("order", CubeListBuilder.create()
                .texOffs(310, 17).addBox(-5.5F, -1F, -3.935F, 11F, 2F, 7F, new CubeDeformation(-0.1F, -0.05F, -0.315F)),
                PartPose.offsetAndRotation(0F, -3.2F, 0F, 0F, 0F, -0.733F));
        PartDefinition p_star = p_chest.addOrReplaceChild("star", CubeListBuilder.create()
                .texOffs(279, 69).addBox(-0.5F, -0.325F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0216F, -0.325F, -0.3452F))
                .texOffs(399, 83).addBox(-1.5F, -0.325F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3452F, -0.337F, -0.0216F))
                .texOffs(275, 93).addBox(-0.5F, -0.025F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.325F, -0.004F)),
                PartPose.offsetAndRotation(-1.9F, -1.4F, -3.65F, 1.5708F, 0F, 0F));
        PartDefinition p_star_o = p_star.addOrReplaceChild("star_o", CubeListBuilder.create()
                .texOffs(288, 69).addBox(-0.5F, -0.325F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0216F, -0.349F, -0.3452F))
                .texOffs(408, 83).addBox(-1.5F, -0.325F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3452F, -0.361F, -0.0216F))
                .texOffs(280, 93).addBox(-0.5F, -0.025F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.337F, -0.004F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(471, 29).addBox(-5F, 0F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0.9F, -5.6F, 2.7F, 0.1047F, 0F, -0.0698F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(0, 39).addBox(-5F, 0.1F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.17F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(438, 39).addBox(-5F, 0.2F, -0.15F, 10F, 6F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cord = p_chest.addOrReplaceChild("cord", CubeListBuilder.create()
                .texOffs(161, 83).addBox(-4.3F, -0.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(-0.1F, -0.22F, -0.2F))
                .texOffs(322, 79).addBox(2.4F, -1F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.1F, 0F)),
                PartPose.offsetAndRotation(1.2F, -5.2F, -2.7F, 0F, 0F, 0.5236F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(284, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.3F))
                .texOffs(460, 17).addBox(-2.5F, -0.6F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(250, 56).addBox(-2F, 3.2F, -2F, 4F, 1F, 4F)
                .texOffs(267, 56).addBox(-2F, 3.75F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.05F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(209, 29).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.2F))
                .texOffs(44, 39).addBox(-2.5F, -2.5F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.3F, -0.25F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(34, 48).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(413, 56).addBox(-1.5F, -0.15F, -4.15F, 3F, 2F, 3F, new CubeDeformation(0F, -0.31F, -0.35F))
                .texOffs(329, 79).addBox(-1F, -0.9F, -2.45F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.15F))
                .texOffs(336, 79).addBox(-0.5F, -0.75F, 1.2F, 1F, 1F, 2F, new CubeDeformation(-0.28F, -0.25F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(297, 17).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.3F))
                .texOffs(481, 17).addBox(-2.5F, -0.6F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(284, 56).addBox(-2F, 3.2F, -2F, 4F, 1F, 4F)
                .texOffs(301, 56).addBox(-2F, 3.75F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.05F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(222, 29).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.2F))
                .texOffs(65, 39).addBox(-2.5F, -2.5F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.3F, -0.25F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(51, 48).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(426, 56).addBox(-1.5F, -0.15F, -4.15F, 3F, 2F, 3F, new CubeDeformation(0F, -0.31F, -0.35F))
                .texOffs(343, 79).addBox(-1F, -0.9F, -2.45F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.4F, -0.15F))
                .texOffs(350, 79).addBox(-0.5F, -0.75F, 1.2F, 1F, 1F, 2F, new CubeDeformation(-0.28F, -0.25F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(417, 63).addBox(-3F, -0.2F, -0.5F, 6F, 3F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.18F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create(),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(432, 63).addBox(-3F, -0.2F, -0.5F, 6F, 3F, 1F, new CubeDeformation(-0.4F, -0.2F, -0.18F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create(),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create(),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create(),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_sash1 = p_hips.addOrReplaceChild("sash1", CubeListBuilder.create()
                .texOffs(342, 39).addBox(-0.5F, 0F, -1.5F, 1F, 5F, 3F, new CubeDeformation(0F, 0F, -0.4F)),
                PartPose.offsetAndRotation(3.4F, -0.3F, 1.2F, 0.0698F, 0F, -0.1222F));
        PartDefinition p_sash2 = p_sash1.addOrReplaceChild("sash2", CubeListBuilder.create()
                .texOffs(258, 48).addBox(-0.5F, -0.3F, -1.5F, 1F, 4F, 3F, new CubeDeformation(-0.05F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 4.8F, 0F, 0.0349F, 0F, 0F));
        PartDefinition p_scabbard = p_hips.addOrReplaceChild("scabbard", CubeListBuilder.create()
                .texOffs(264, 0).addBox(-0.5F, -0.6F, -1F, 1F, 14F, 2F, new CubeDeformation(-0.12F, 0F, -0.38F))
                .texOffs(486, 69).addBox(-0.5F, -1.25F, -1F, 1F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(493, 69).addBox(-0.5F, 12.5F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.04F, -0.1F, -0.45F)),
                PartPose.offsetAndRotation(4.2F, 0.3F, 0.6F, 0.7679F, 0.0698F, -0.1047F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
