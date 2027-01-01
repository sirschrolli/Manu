package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Haudegens unter den kleineren Herrschern (2.0): Pelz, bloße Arme oder schwere Schultern, Hörnerhelm, Streitaxt (axe) mit einem oder zwei Blättern.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class BruteGeometry {
    public static final int TEXTURE_WIDTH = 512;
    public static final int TEXTURE_HEIGHT = 256;

    private BruteGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(305, 45).addBox(-4.5F, -1.2F, -3F, 9F, 3F, 6F, new CubeDeformation(-0.28F, 0.02F, -0.38F))
                .texOffs(409, 32).addBox(-5F, -2.2F, -3.5F, 10F, 3F, 7F, new CubeDeformation(-0.45F, -0.3F, -0.45F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(175, 32).addBox(-4.5F, -5.2F, -2.5F, 9F, 6F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.1F))
                .texOffs(0, 32).addBox(-4.5F, -5.35F, -3F, 9F, 6F, 6F, new CubeDeformation(-0.3F, -0.45F, -0.48F))
                .texOffs(144, 32).addBox(-4.5F, -4.15F, -3F, 9F, 5F, 6F, new CubeDeformation(-0.2F, -0.15F, -0.38F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(375, 0).addBox(-4.5F, -7F, -3F, 9F, 7F, 6F, new CubeDeformation(0.02F, 0.02F, -0.38F))
                .texOffs(379, 92).addBox(-3F, -7.9F, -2F, 6F, 1F, 4F, new CubeDeformation(-0.4F, -0.1F, 0F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(422, 75).addBox(-2F, -1.9F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.3F, -0.1F, -0.4F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_face_m2 = p_head.addOrReplaceChild("face_m2", CubeListBuilder.create()
                .texOffs(10, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(262, 120).addBox(-1F, -4.4F, -4.225F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.075F))
                .texOffs(288, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(295, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m2_r = p_face_m2.addOrReplaceChild("face_m2_r", CubeListBuilder.create()
                .texOffs(256, 128).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.2094F));
        PartDefinition p_face_m2_l = p_face_m2.addOrReplaceChild("face_m2_l", CubeListBuilder.create()
                .texOffs(265, 128).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.2094F));
        PartDefinition p_face_m3 = p_head.addOrReplaceChild("face_m3", CubeListBuilder.create()
                .texOffs(43, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(269, 120).addBox(-1F, -4.4F, -4.225F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.075F))
                .texOffs(302, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(309, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m3_r = p_face_m3.addOrReplaceChild("face_m3_r", CubeListBuilder.create()
                .texOffs(274, 128).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_m3_l = p_face_m3.addOrReplaceChild("face_m3_l", CubeListBuilder.create()
                .texOffs(283, 128).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_m5 = p_head.addOrReplaceChild("face_m5", CubeListBuilder.create()
                .texOffs(76, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(316, 110).addBox(-0.5F, -4.9F, -4.825F, 1F, 2F, 2F, new CubeDeformation(-0.08F, -0.3F, -0.475F))
                .texOffs(375, 132).addBox(-0.5F, -3.5F, -4.225F, 1F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.035F))
                .texOffs(323, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(330, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m5_r = p_face_m5.addOrReplaceChild("face_m5_r", CubeListBuilder.create()
                .texOffs(292, 128).addBox(-1.5F, -0.5375F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.0875F, -0.125F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_m5_l = p_face_m5.addOrReplaceChild("face_m5_l", CubeListBuilder.create()
                .texOffs(301, 128).addBox(-1.5F, -0.5375F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.0875F, -0.125F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m7 = p_head.addOrReplaceChild("face_m7", CubeListBuilder.create()
                .texOffs(109, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(287, 124).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(337, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(344, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m7_r = p_face_m7.addOrReplaceChild("face_m7_r", CubeListBuilder.create()
                .texOffs(310, 128).addBox(-1.5F, -0.525F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.225F, -0.225F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0873F));
        PartDefinition p_face_m7_l = p_face_m7.addOrReplaceChild("face_m7_l", CubeListBuilder.create()
                .texOffs(319, 128).addBox(-1.5F, -0.525F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.225F, -0.225F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0873F));
        PartDefinition p_face_m9 = p_head.addOrReplaceChild("face_m9", CubeListBuilder.create()
                .texOffs(142, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(276, 120).addBox(-1F, -4.4F, -4.225F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.075F))
                .texOffs(351, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(358, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m9_r = p_face_m9.addOrReplaceChild("face_m9_r", CubeListBuilder.create()
                .texOffs(328, 128).addBox(-1.5F, -0.535F, -0.65F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.115F, -0.15F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.2443F));
        PartDefinition p_face_m9_l = p_face_m9.addOrReplaceChild("face_m9_l", CubeListBuilder.create()
                .texOffs(337, 128).addBox(-1.5F, -0.535F, -0.65F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.115F, -0.15F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.2443F));
        PartDefinition p_face_f2 = p_head.addOrReplaceChild("face_f2", CubeListBuilder.create()
                .texOffs(175, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(292, 124).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(365, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(372, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f2_r = p_face_f2.addOrReplaceChild("face_f2_r", CubeListBuilder.create()
                .texOffs(346, 128).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_f2_l = p_face_f2.addOrReplaceChild("face_f2_l", CubeListBuilder.create()
                .texOffs(355, 128).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_f4 = p_head.addOrReplaceChild("face_f4", CubeListBuilder.create()
                .texOffs(208, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(297, 124).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(379, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(386, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f4_r = p_face_f4.addOrReplaceChild("face_f4_r", CubeListBuilder.create()
                .texOffs(364, 128).addBox(-1.5F, -0.518F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.302F, -0.275F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.192F));
        PartDefinition p_face_f4_l = p_face_f4.addOrReplaceChild("face_f4_l", CubeListBuilder.create()
                .texOffs(373, 128).addBox(-1.5F, -0.518F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.302F, -0.275F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.192F));
        PartDefinition p_face_f3 = p_head.addOrReplaceChild("face_f3", CubeListBuilder.create()
                .texOffs(241, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(302, 124).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(393, 110).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(400, 110).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f3_r = p_face_f3.addOrReplaceChild("face_f3_r", CubeListBuilder.create()
                .texOffs(382, 128).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0524F));
        PartDefinition p_face_f3_l = p_face_f3.addOrReplaceChild("face_f3_l", CubeListBuilder.create()
                .texOffs(391, 128).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0524F));
        PartDefinition p_hair_wild = p_head.addOrReplaceChild("hair_wild", CubeListBuilder.create()
                .texOffs(204, 32).addBox(-4F, -8.25F, 1.8F, 8F, 8F, 3F, new CubeDeformation(-0.1F, -0.35F, -0.4F))
                .texOffs(81, 32).addBox(-4.65F, -8.1F, -1.5F, 2F, 7F, 5F, new CubeDeformation(-0.35F, -0.3F, -0.1F))
                .texOffs(240, 92).addBox(-4.45F, -7.8F, -3.2F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.2F, 0F))
                .texOffs(96, 32).addBox(2.65F, -8.1F, -1.5F, 2F, 7F, 5F, new CubeDeformation(-0.35F, -0.3F, -0.1F))
                .texOffs(249, 92).addBox(2.45F, -7.8F, -3.2F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.2F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_wild_top = p_hair_wild.addOrReplaceChild("hair_wild_top", CubeListBuilder.create()
                .texOffs(432, 56).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(322, 84).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(407, 110).addBox(-3.95F, -8.1F, -3.95F, 2F, 3F, 1F, new CubeDeformation(-0.25F, -0.4F, -0.15F))
                .texOffs(283, 120).addBox(-2.25F, -8F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.3F, -0.07F))
                .texOffs(290, 120).addBox(-0.75F, -7.75F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.01F, -0.15F))
                .texOffs(297, 120).addBox(0.85F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.07F))
                .texOffs(414, 110).addBox(1.85F, -8.15F, -3.95F, 2F, 3F, 1F, new CubeDeformation(-0.25F, -0.41F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wild0 = p_hair_wild.addOrReplaceChild("wild0", CubeListBuilder.create()
                .texOffs(421, 110).addBox(-1F, -0.52F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.15F, -0.32F, 0F))
                .texOffs(304, 120).addBox(-1F, 1.79F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.456F, -0.19F, -0.14F)),
                PartPose.offsetAndRotation(-3.9F, -6.2F, 1.2F, 0.2443F, 0F, 0.4538F));
        PartDefinition p_wild1 = p_hair_wild.addOrReplaceChild("wild1", CubeListBuilder.create()
                .texOffs(428, 110).addBox(-1F, -0.58F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.15F, -0.38F, 0F))
                .texOffs(311, 120).addBox(-1F, 1.635F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.456F, -0.235F, -0.14F)),
                PartPose.offsetAndRotation(3.9F, -6.4F, 0.8F, 0.2094F, 0F, -0.4887F));
        PartDefinition p_wild2 = p_hair_wild.addOrReplaceChild("wild2", CubeListBuilder.create()
                .texOffs(435, 110).addBox(-1F, -0.28F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.08F, 0F))
                .texOffs(318, 120).addBox(-1F, 2.41F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.424F, -0.01F, -0.14F)),
                PartPose.offsetAndRotation(-3.7F, -3.4F, 2.4F, 0.3491F, 0F, 0.3142F));
        PartDefinition p_wild3 = p_hair_wild.addOrReplaceChild("wild3", CubeListBuilder.create()
                .texOffs(442, 110).addBox(-1F, -0.34F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.14F, 0F))
                .texOffs(325, 120).addBox(-1F, 2.255F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.424F, -0.055F, -0.14F)),
                PartPose.offsetAndRotation(3.7F, -3.6F, 2.4F, 0.3491F, 0F, -0.3142F));
        PartDefinition p_wild4 = p_hair_wild.addOrReplaceChild("wild4", CubeListBuilder.create()
                .texOffs(332, 120).addBox(-1F, -0.2F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, 0F, 0F))
                .texOffs(339, 120).addBox(-1F, 1.325F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.424F, -0.325F, -0.14F)),
                PartPose.offsetAndRotation(-2F, -8F, 3F, 1.0821F, 0F, 0.1396F));
        PartDefinition p_wild5 = p_hair_wild.addOrReplaceChild("wild5", CubeListBuilder.create()
                .texOffs(449, 110).addBox(-1F, -0.64F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.44F, 0F))
                .texOffs(346, 120).addBox(-1F, 1.48F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.424F, -0.28F, -0.14F)),
                PartPose.offsetAndRotation(1.4F, -8F, 3.2F, 1.0472F, 0F, -0.1396F));
        PartDefinition p_wild6 = p_hair_wild.addOrReplaceChild("wild6", CubeListBuilder.create()
                .texOffs(456, 110).addBox(-1F, -0.58F, -0.5F, 2F, 3F, 1F, new CubeDeformation(0F, -0.38F, 0F))
                .texOffs(353, 120).addBox(-1F, 1.635F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.36F, -0.235F, -0.14F)),
                PartPose.offsetAndRotation(0F, -7.2F, 4.2F, 0.7679F, 0F, 0F));
        PartDefinition p_mane1 = p_hair_wild.addOrReplaceChild("mane1", CubeListBuilder.create()
                .texOffs(41, 84).addBox(-4.7F, -0.8F, -0.85F, 3F, 5F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.05F))
                .texOffs(52, 84).addBox(-2.55F, -0.8F, -0.65F, 3F, 5F, 2F, new CubeDeformation(-0.35F, -0.36F, -0.05F))
                .texOffs(63, 84).addBox(-0.35F, -0.8F, -0.85F, 3F, 5F, 2F, new CubeDeformation(-0.35F, -0.32F, -0.05F))
                .texOffs(74, 84).addBox(1.8F, -0.8F, -0.65F, 3F, 5F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.05F)),
                PartPose.offsetAndRotation(0F, -1F, 3.4F, 0.1745F, 0F, 0F));
        PartDefinition p_mane2 = p_mane1.addOrReplaceChild("mane2", CubeListBuilder.create()
                .texOffs(77, 99).addBox(-4.1F, -0.2F, -0.9F, 2F, 3F, 2F, new CubeDeformation(-0.1F, 0F, -0.3F))
                .texOffs(140, 84).addBox(-2.3F, -0.5F, -0.7F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.3F))
                .texOffs(258, 92).addBox(-0.5F, -0.4F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.3F))
                .texOffs(149, 84).addBox(1.25F, -0.4F, -0.7F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.3F))
                .texOffs(86, 99).addBox(2.6F, -0.3F, -0.9F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.06F, -0.3F)),
                PartPose.offsetAndRotation(0F, 3.6F, 0.1F, 0.0349F, 0F, 0F));
        PartDefinition p_hair_braids = p_head.addOrReplaceChild("hair_braids", CubeListBuilder.create()
                .texOffs(413, 45).addBox(-4F, -7.8F, 2.2F, 8F, 7F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.3F))
                .texOffs(406, 0).addBox(-3.975F, -7.95F, -2.4F, 1F, 7F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.4F))
                .texOffs(312, 92).addBox(-3.85F, -7.95F, -3.5F, 1F, 4F, 2F, new CubeDeformation(-0.05F, -0.41F, -0.3F))
                .texOffs(421, 0).addBox(2.975F, -7.95F, -2.4F, 1F, 7F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.4F))
                .texOffs(319, 92).addBox(2.85F, -7.95F, -3.5F, 1F, 4F, 2F, new CubeDeformation(-0.05F, -0.41F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_braids_top = p_hair_braids.addOrReplaceChild("hair_braids_top", CubeListBuilder.create()
                .texOffs(463, 56).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(345, 84).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(360, 120).addBox(-3.65F, -7.85F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.11F, -0.15F))
                .texOffs(81, 132).addBox(-2.15F, -7.7F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, 0F, -0.07F))
                .texOffs(88, 132).addBox(0.35F, -7.7F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, 0.04F, -0.11F))
                .texOffs(367, 120).addBox(1.75F, -7.85F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.15F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_braid_r = p_hair_braids.addOrReplaceChild("braid_r", CubeListBuilder.create()
                .texOffs(132, 105).addBox(-1F, -0.4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.14F, -0.4F, -0.14F))
                .texOffs(141, 105).addBox(-1F, 0.85F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.21F, -0.4F, -0.21F))
                .texOffs(150, 105).addBox(-1F, 2.1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.4F, -0.28F))
                .texOffs(159, 105).addBox(-1F, 3.35F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.35F)),
                PartPose.offsetAndRotation(-3.5F, -1.8F, -1.6F, -0.1745F, 0F, 0.1222F));
        PartDefinition p_braid_r2 = p_braid_r.addOrReplaceChild("braid_r2", CubeListBuilder.create()
                .texOffs(168, 105).addBox(-1F, -0.45F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.45F, -0.4F))
                .texOffs(177, 105).addBox(-1F, 0.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.47F, -0.45F, -0.47F))
                .texOffs(307, 124).addBox(-0.5F, 1.85F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.04F, -0.45F, -0.04F))
                .texOffs(55, 120).addBox(-1F, 3.15F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.38F, -0.15F, -0.38F))
                .texOffs(312, 124).addBox(-0.5F, 3.45F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.45F, -0.08F)),
                PartPose.offsetAndRotation(0F, 4.9F, 0F, 0.0524F, 0F, 0F));
        PartDefinition p_braid_l = p_hair_braids.addOrReplaceChild("braid_l", CubeListBuilder.create()
                .texOffs(186, 105).addBox(-1F, -0.4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.14F, -0.4F, -0.14F))
                .texOffs(195, 105).addBox(-1F, 0.85F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.21F, -0.4F, -0.21F))
                .texOffs(204, 105).addBox(-1F, 2.1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.28F, -0.4F, -0.28F))
                .texOffs(213, 105).addBox(-1F, 3.35F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.35F, -0.4F, -0.35F)),
                PartPose.offsetAndRotation(3.5F, -1.8F, -1.6F, -0.1745F, 0F, -0.1222F));
        PartDefinition p_braid_l2 = p_braid_l.addOrReplaceChild("braid_l2", CubeListBuilder.create()
                .texOffs(222, 105).addBox(-1F, -0.45F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.45F, -0.4F))
                .texOffs(231, 105).addBox(-1F, 0.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.47F, -0.45F, -0.47F))
                .texOffs(317, 124).addBox(-0.5F, 1.85F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.04F, -0.45F, -0.04F))
                .texOffs(64, 120).addBox(-1F, 3.15F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.38F, -0.15F, -0.38F))
                .texOffs(322, 124).addBox(-0.5F, 3.45F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.45F, -0.08F)),
                PartPose.offsetAndRotation(0F, 4.9F, 0F, 0.0524F, 0F, 0F));
        PartDefinition p_hair_bald = p_head.addOrReplaceChild("hair_bald", CubeListBuilder.create()
                .texOffs(105, 92).addBox(-3.5F, -4.7F, 2.25F, 7F, 4F, 2F, new CubeDeformation(0F, -0.1F, -0.45F))
                .texOffs(158, 84).addBox(-3.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(95, 99).addBox(-3.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F))
                .texOffs(167, 84).addBox(2.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(104, 99).addBox(2.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bald_l = p_hair_bald.addOrReplaceChild("bald_l", CubeListBuilder.create()
                .texOffs(73, 120).addBox(-1.5F, -0.2F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.2F, 0F, -0.05F))
                .texOffs(374, 120).addBox(-1F, 1.325F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.325F, -0.176F)),
                PartPose.offsetAndRotation(1.6F, -1.2F, 3.3F, 0.1745F, 0F, -0.1047F));
        PartDefinition p_bald_r = p_hair_bald.addOrReplaceChild("bald_r", CubeListBuilder.create()
                .texOffs(240, 105).addBox(-1.5F, -0.58F, -0.5F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.38F, -0.05F))
                .texOffs(381, 120).addBox(-1F, 1.635F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.235F, -0.176F)),
                PartPose.offsetAndRotation(-1.6F, -1.2F, 3.3F, 0.1745F, 0F, 0.1047F));
        PartDefinition p_hair_long = p_head.addOrReplaceChild("hair_long", CubeListBuilder.create()
                .texOffs(434, 45).addBox(-4F, -7.6F, 2.2F, 8F, 7F, 2F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(436, 0).addBox(-3.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(221, 84).addBox(-3.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F))
                .texOffs(449, 0).addBox(2.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(228, 84).addBox(2.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_long_top = p_hair_long.addOrReplaceChild("hair_long_top", CubeListBuilder.create()
                .texOffs(0, 66).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(368, 84).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(388, 120).addBox(-3.65F, -7.95F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.21F, -0.15F))
                .texOffs(95, 132).addBox(-2.15F, -7.75F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.07F))
                .texOffs(102, 132).addBox(0.35F, -7.75F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.01F, -0.11F))
                .texOffs(395, 120).addBox(1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_long_lock_r = p_hair_long.addOrReplaceChild("long_lock_r", CubeListBuilder.create()
                .texOffs(302, 99).addBox(-0.5F, -0.54F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.34F, -0.05F))
                .texOffs(189, 115).addBox(-0.5F, 2.53F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.33F, -0.176F)),
                PartPose.offsetAndRotation(-3.4F, -2.8F, -2.4F, 0F, 0F, 0.0698F));
        PartDefinition p_long_lock_l = p_hair_long.addOrReplaceChild("long_lock_l", CubeListBuilder.create()
                .texOffs(307, 99).addBox(-0.5F, -0.66F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.46F, -0.05F))
                .texOffs(194, 115).addBox(-0.5F, 2.22F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.42F, -0.176F)),
                PartPose.offsetAndRotation(3.4F, -2.8F, -2.4F, 0F, 0F, -0.0698F));
        PartDefinition p_long1 = p_hair_long.addOrReplaceChild("long1", CubeListBuilder.create()
                .texOffs(176, 84).addBox(-3.7F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, -0.25F))
                .texOffs(185, 84).addBox(-1.85F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.16F, -0.25F))
                .texOffs(194, 84).addBox(-0.05F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.12F, -0.25F))
                .texOffs(203, 84).addBox(1.75F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -0.9F, 3.1F, 0.1047F, 0F, 0F));
        PartDefinition p_long2 = p_long1.addOrReplaceChild("long2", CubeListBuilder.create()
                .texOffs(267, 92).addBox(-3.6F, -0.5F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(212, 84).addBox(-1.85F, -0.4F, -0.74F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.4F))
                .texOffs(276, 92).addBox(-0.1F, -0.2F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(113, 99).addBox(1.45F, -0.2F, -0.74F, 2F, 3F, 2F, new CubeDeformation(-0.25F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 4F, 0.1F, 0.0349F, 0F, 0F));
        PartDefinition p_hair_tail = p_head.addOrReplaceChild("hair_tail", CubeListBuilder.create()
                .texOffs(331, 66).addBox(-3.5F, -7.6F, 2.2F, 7F, 6F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(295, 32).addBox(-3.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F))
                .texOffs(310, 32).addBox(2.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_tail_top = p_hair_tail.addOrReplaceChild("hair_tail_top", CubeListBuilder.create()
                .texOffs(31, 66).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(391, 84).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(109, 132).addBox(-3.65F, -7.8F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(116, 132).addBox(-1.95F, -7.9F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.16F, -0.11F))
                .texOffs(123, 132).addBox(-0.25F, -7.9F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(130, 132).addBox(1.55F, -7.8F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tail1 = p_hair_tail.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(249, 105).addBox(-1F, -1.05F, -0.85F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.35F, -0.15F))
                .texOffs(85, 84).addBox(-1.5F, 0.15F, -0.75F, 3F, 5F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, -3.4F, 3.7F, 0.384F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(122, 99).addBox(-1F, -0.25F, -0.875F, 2F, 3F, 2F, new CubeDeformation(0F, -0.15F, -0.325F))
                .texOffs(463, 110).addBox(-1F, 1.9F, -0.425F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.5F, -0.025F)),
                PartPose.offsetAndRotation(0F, 4.6F, 0.2F, -0.1047F, 0F, 0F));
        PartDefinition p_hair_short = p_head.addOrReplaceChild("hair_short", CubeListBuilder.create()
                .texOffs(350, 66).addBox(-3.5F, -7.7F, 2.225F, 7F, 6F, 2F, new CubeDeformation(0F, -0.3F, -0.475F))
                .texOffs(203, 56).addBox(-3.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(131, 99).addBox(-3.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F))
                .texOffs(218, 56).addBox(2.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(140, 99).addBox(2.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_short_top = p_hair_short.addOrReplaceChild("hair_short_top", CubeListBuilder.create()
                .texOffs(62, 66).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(414, 84).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(402, 120).addBox(-3.55F, -7.7F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.15F))
                .texOffs(409, 120).addBox(-1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F))
                .texOffs(416, 120).addBox(-0.55F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.11F))
                .texOffs(423, 120).addBox(1.05F, -7.95F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.11F))
                .texOffs(430, 120).addBox(2.15F, -8.1F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.36F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_full = p_head.addOrReplaceChild("beard_full", CubeListBuilder.create()
                .texOffs(85, 75).addBox(-4.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(470, 110).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(96, 75).addBox(2.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(477, 110).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(392, 99).addBox(-3F, -1.425F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.075F, -0.225F))
                .texOffs(400, 128).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(443, 99).addBox(-2F, -0.25F, -4F, 4F, 2F, 2F, new CubeDeformation(-0.1F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_full_mr = p_beard_full.addOrReplaceChild("beard_full_mr", CubeListBuilder.create()
                .texOffs(409, 128).addBox(-2.311F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(380, 132).addBox(-2.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.3491F));
        PartDefinition p_beard_full_ml = p_beard_full.addOrReplaceChild("beard_full_ml", CubeListBuilder.create()
                .texOffs(418, 128).addBox(-0.689F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(385, 132).addBox(1.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.3491F));
        PartDefinition p_beard_long = p_head.addOrReplaceChild("beard_long", CubeListBuilder.create()
                .texOffs(96, 84).addBox(-4.075F, -3.6F, -3.735F, 2F, 4F, 3F, new CubeDeformation(-0.425F, 0.04F, -0.265F))
                .texOffs(484, 110).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(107, 84).addBox(2.075F, -3.6F, -3.735F, 2F, 4F, 3F, new CubeDeformation(-0.425F, 0.04F, -0.265F))
                .texOffs(491, 110).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(409, 99).addBox(-3F, -1.475F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.125F, -0.225F))
                .texOffs(427, 128).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_long_mr = p_beard_long.addOrReplaceChild("beard_long_mr", CubeListBuilder.create()
                .texOffs(436, 128).addBox(-2.455F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.295F, -0.17F, -0.075F))
                .texOffs(137, 132).addBox(-3.43F, -0.38F, -0.6F, 2F, 1F, 1F, new CubeDeformation(-0.43F, -0.17F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.4189F));
        PartDefinition p_beard_long_ml = p_beard_long.addOrReplaceChild("beard_long_ml", CubeListBuilder.create()
                .texOffs(445, 128).addBox(-0.545F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.295F, -0.17F, -0.075F))
                .texOffs(144, 132).addBox(1.43F, -0.38F, -0.6F, 2F, 1F, 1F, new CubeDeformation(-0.43F, -0.17F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.4189F));
        PartDefinition p_beard_long1 = p_beard_long.addOrReplaceChild("beard_long1", CubeListBuilder.create()
                .texOffs(419, 92).addBox(-3F, -0.5F, -1.05F, 6F, 3F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.15F))
                .texOffs(456, 99).addBox(-2F, 1.75F, -1.075F, 4F, 2F, 2F, new CubeDeformation(-0.3F, -0.15F, -0.225F)),
                PartPose.offsetAndRotation(0F, 0F, -3.1F, -0.1047F, 0F, 0F));
        PartDefinition p_beard_long2 = p_beard_long1.addOrReplaceChild("beard_long2", CubeListBuilder.create()
                .texOffs(82, 120).addBox(-1F, -0.15F, -1.075F, 2F, 1F, 2F, new CubeDeformation(-0.05F, -0.15F, -0.325F))
                .texOffs(495, 99).addBox(-1.5F, 0.4F, -1.075F, 3F, 2F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.375F))
                .texOffs(437, 120).addBox(-1F, 1.65F, -0.55F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(0F, 3.4F, 0F, 0.0524F, 0F, 0F));
        PartDefinition p_beard_fork = p_head.addOrReplaceChild("beard_fork", CubeListBuilder.create()
                .texOffs(118, 84).addBox(-4.075F, -3.6F, -3.735F, 2F, 4F, 3F, new CubeDeformation(-0.425F, 0.04F, -0.265F))
                .texOffs(498, 110).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(129, 84).addBox(2.075F, -3.6F, -3.735F, 2F, 4F, 3F, new CubeDeformation(-0.425F, 0.04F, -0.265F))
                .texOffs(505, 110).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(426, 99).addBox(-3F, -1.475F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.125F, -0.225F))
                .texOffs(454, 128).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_fork_mr = p_beard_fork.addOrReplaceChild("beard_fork_mr", CubeListBuilder.create()
                .texOffs(463, 128).addBox(-2.383F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.367F, -0.225F, -0.075F))
                .texOffs(151, 132).addBox(-3.268F, -0.4F, -0.6F, 2F, 1F, 1F, new CubeDeformation(-0.468F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.2443F));
        PartDefinition p_beard_fork_ml = p_beard_fork.addOrReplaceChild("beard_fork_ml", CubeListBuilder.create()
                .texOffs(472, 128).addBox(-0.617F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.367F, -0.225F, -0.075F))
                .texOffs(158, 132).addBox(1.268F, -0.4F, -0.6F, 2F, 1F, 1F, new CubeDeformation(-0.468F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.2443F));
        PartDefinition p_beard_fork1 = p_beard_fork.addOrReplaceChild("beard_fork1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0.1F, -3.1F, -0.0873F, 0F, 0F));
        PartDefinition p_fork_r = p_beard_fork1.addOrReplaceChild("fork_r", CubeListBuilder.create()
                .texOffs(258, 105).addBox(-1F, -0.2F, -1.05F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(91, 120).addBox(-1F, 1.5F, -1.05F, 2F, 1F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.35F))
                .texOffs(444, 120).addBox(-1F, 1.9F, -0.525F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.025F)),
                PartPose.offsetAndRotation(-1.2F, 0F, 0F, 0F, 0F, 0.1571F));
        PartDefinition p_fork_l = p_beard_fork1.addOrReplaceChild("fork_l", CubeListBuilder.create()
                .texOffs(267, 105).addBox(-1F, -0.2F, -1.05F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(100, 120).addBox(-1F, 1.5F, -1.05F, 2F, 1F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.35F))
                .texOffs(451, 120).addBox(-1F, 1.9F, -0.525F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.025F)),
                PartPose.offsetAndRotation(1.2F, 0F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_beard_stache = p_head.addOrReplaceChild("beard_stache", CubeListBuilder.create()
                .texOffs(390, 132).addBox(-0.5F, -1.25F, -4.025F, 1F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.175F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_stache_mr = p_beard_stache.addOrReplaceChild("beard_stache_mr", CubeListBuilder.create()
                .texOffs(481, 128).addBox(-2.475F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(-0.2F, -2.4F, -3.55F, 0F, 0F, -0.2094F));
        PartDefinition p_beard_stache_mr2 = p_beard_stache_mr.addOrReplaceChild("beard_stache_mr2", CubeListBuilder.create()
                .texOffs(165, 132).addBox(-1.675F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(-2.1F, 0.05F, -0.15F, 0F, 0F, 0.6632F));
        PartDefinition p_beard_stache_mr3 = p_beard_stache_mr2.addOrReplaceChild("beard_stache_mr3", CubeListBuilder.create()
                .texOffs(395, 132).addBox(-0.9F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(-1.4F, 0F, 0F, 0F, 0F, 0.9076F));
        PartDefinition p_beard_stache_ml = p_beard_stache.addOrReplaceChild("beard_stache_ml", CubeListBuilder.create()
                .texOffs(490, 128).addBox(-0.525F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(0.2F, -2.4F, -3.55F, 0F, 0F, 0.2094F));
        PartDefinition p_beard_stache_ml2 = p_beard_stache_ml.addOrReplaceChild("beard_stache_ml2", CubeListBuilder.create()
                .texOffs(172, 132).addBox(-0.325F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(2.1F, 0.05F, -0.15F, 0F, 0F, -0.6632F));
        PartDefinition p_beard_stache_ml3 = p_beard_stache_ml2.addOrReplaceChild("beard_stache_ml3", CubeListBuilder.create()
                .texOffs(400, 132).addBox(-0.1F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(1.4F, 0F, 0F, 0F, 0F, -0.9076F));
        PartDefinition p_crown_barony = p_head.addOrReplaceChild("crown_barony", CubeListBuilder.create()
                .texOffs(115, 128).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(136, 128).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(483, 66).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(0, 75).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(458, 120).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(405, 132).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(410, 132).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(415, 132).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(420, 132).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(425, 132).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(430, 132).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(435, 132).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(440, 132).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(445, 132).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(450, 132).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(455, 132).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(460, 132).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(465, 132).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(470, 132).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(475, 132).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(480, 132).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(485, 132).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(490, 132).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(495, 132).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(500, 132).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(505, 132).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(0, 135).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F))
                .texOffs(5, 135).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(10, 135).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(15, 135).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_crown_county = p_head.addOrReplaceChild("crown_county", CubeListBuilder.create()
                .texOffs(157, 128).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(178, 128).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(17, 75).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(34, 75).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(465, 120).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(20, 135).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cc0 = p_crown_county.addOrReplaceChild("cc0", CubeListBuilder.create()
                .texOffs(25, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(30, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(35, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(40, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(45, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-3.99F, -0.3F, -3.99F));
        PartDefinition p_cc1 = p_crown_county.addOrReplaceChild("cc1", CubeListBuilder.create()
                .texOffs(50, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(55, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(60, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(65, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(70, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-1.995F, -0.3F, -3.99F));
        PartDefinition p_cc2 = p_crown_county.addOrReplaceChild("cc2", CubeListBuilder.create()
                .texOffs(75, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(80, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(85, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(90, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(95, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(0F, -0.3F, -3.99F));
        PartDefinition p_cc3 = p_crown_county.addOrReplaceChild("cc3", CubeListBuilder.create()
                .texOffs(100, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(105, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(110, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(115, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(120, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(1.995F, -0.3F, -3.99F));
        PartDefinition p_cc4 = p_crown_county.addOrReplaceChild("cc4", CubeListBuilder.create()
                .texOffs(125, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(130, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(135, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(140, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(145, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(3.99F, -0.3F, -3.99F));
        PartDefinition p_cc5 = p_crown_county.addOrReplaceChild("cc5", CubeListBuilder.create()
                .texOffs(150, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(155, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(160, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(165, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(170, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc6 = p_crown_county.addOrReplaceChild("cc6", CubeListBuilder.create()
                .texOffs(175, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(180, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(185, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(190, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(195, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(0F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc7 = p_crown_county.addOrReplaceChild("cc7", CubeListBuilder.create()
                .texOffs(200, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(205, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(210, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(215, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(220, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc8 = p_crown_county.addOrReplaceChild("cc8", CubeListBuilder.create()
                .texOffs(225, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(230, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(235, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(240, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(245, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc9 = p_crown_county.addOrReplaceChild("cc9", CubeListBuilder.create()
                .texOffs(250, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(255, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(260, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(265, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(270, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, -1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_cc10 = p_crown_county.addOrReplaceChild("cc10", CubeListBuilder.create()
                .texOffs(275, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(280, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(285, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(290, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(295, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc11 = p_crown_county.addOrReplaceChild("cc11", CubeListBuilder.create()
                .texOffs(300, 135).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(305, 135).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(310, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(315, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(320, 135).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_march = p_head.addOrReplaceChild("crown_march", CubeListBuilder.create()
                .texOffs(199, 128).addBox(-4.5F, -0.5F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(220, 128).addBox(-4.5F, -0.5F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(51, 75).addBox(-4.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(68, 75).addBox(3.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(472, 120).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(325, 135).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(330, 135).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(335, 135).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(340, 135).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(345, 135).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(350, 135).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(355, 135).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(360, 135).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(365, 135).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(370, 135).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(375, 135).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(380, 135).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(385, 135).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(390, 135).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(395, 135).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(400, 135).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F))
                .texOffs(405, 135).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(410, 135).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(415, 135).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cm0 = p_crown_march.addOrReplaceChild("cm0", CubeListBuilder.create()
                .texOffs(420, 135).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(179, 132).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(425, 135).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(430, 135).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(-3.99F, -0.4F, -3.99F));
        PartDefinition p_cm2 = p_crown_march.addOrReplaceChild("cm2", CubeListBuilder.create()
                .texOffs(435, 135).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(186, 132).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(440, 135).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(445, 135).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(0F, -0.4F, -3.99F));
        PartDefinition p_cm4 = p_crown_march.addOrReplaceChild("cm4", CubeListBuilder.create()
                .texOffs(450, 135).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(193, 132).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(455, 135).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(460, 135).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(3.99F, -0.4F, -3.99F));
        PartDefinition p_cm6 = p_crown_march.addOrReplaceChild("cm6", CubeListBuilder.create()
                .texOffs(465, 135).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(200, 132).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(470, 135).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(475, 135).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.4F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cm8 = p_crown_march.addOrReplaceChild("cm8", CubeListBuilder.create()
                .texOffs(480, 135).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(207, 132).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(485, 135).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(490, 135).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cm10 = p_crown_march.addOrReplaceChild("cm10", CubeListBuilder.create()
                .texOffs(495, 135).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(214, 132).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(500, 135).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(505, 135).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_principality = p_head.addOrReplaceChild("crown_principality", CubeListBuilder.create()
                .texOffs(301, 115).addBox(-4.5F, -1.025F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(322, 115).addBox(-4.5F, -1.025F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(118, 56).addBox(-4.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(135, 56).addBox(3.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(479, 120).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.31F))
                .texOffs(0, 138).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(444, 32).addBox(-4F, -2.25F, -4F, 8F, 2F, 8F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(143, 75).addBox(-3F, -3F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(473, 75).addBox(-0.5F, -3.7F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.18F, -0.2F, 0F))
                .texOffs(221, 132).addBox(-1F, -4.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.0536F, -0.0136F))
                .texOffs(327, 124).addBox(-0.5F, -5F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0536F, -0.38F, -0.0536F))
                .texOffs(486, 120).addBox(-0.5F, -4.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.0136F, -0.0136F, -0.38F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cp0 = p_crown_principality.addOrReplaceChild("cp0", CubeListBuilder.create()
                .texOffs(5, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(493, 120).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(10, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(15, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(-3.99F, -0.5F, -3.99F));
        PartDefinition p_cp1 = p_crown_principality.addOrReplaceChild("cp1", CubeListBuilder.create()
                .texOffs(20, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(500, 120).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(25, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(30, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(0F, -0.5F, -3.99F));
        PartDefinition p_cp2 = p_crown_principality.addOrReplaceChild("cp2", CubeListBuilder.create()
                .texOffs(35, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(0, 124).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(40, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(45, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(3.99F, -0.5F, -3.99F));
        PartDefinition p_cp3 = p_crown_principality.addOrReplaceChild("cp3", CubeListBuilder.create()
                .texOffs(50, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(7, 124).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(55, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(60, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp4 = p_crown_principality.addOrReplaceChild("cp4", CubeListBuilder.create()
                .texOffs(65, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(14, 124).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(70, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(75, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp5 = p_crown_principality.addOrReplaceChild("cp5", CubeListBuilder.create()
                .texOffs(80, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(21, 124).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(85, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(90, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp6 = p_crown_principality.addOrReplaceChild("cp6", CubeListBuilder.create()
                .texOffs(95, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(28, 124).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(100, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(105, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cp7 = p_crown_principality.addOrReplaceChild("cp7", CubeListBuilder.create()
                .texOffs(110, 138).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(35, 124).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(115, 138).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(120, 138).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_duchy = p_head.addOrReplaceChild("crown_duchy", CubeListBuilder.create()
                .texOffs(317, 99).addBox(-5F, -1.1F, -4.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(342, 99).addBox(-5F, -1.1F, 2.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(42, 56).addBox(-4.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(61, 56).addBox(2.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(111, 32).addBox(-4F, -3F, -4F, 8F, 3F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.3F))
                .texOffs(155, 66).addBox(-3F, -3.95F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, -0.45F, -0.2F))
                .texOffs(228, 132).addBox(-1F, -4.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.068F, -0.068F))
                .texOffs(332, 124).addBox(-0.5F, -5.4F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.028F, -0.4F, -0.028F))
                .texOffs(42, 124).addBox(-0.5F, -4.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.068F, -0.028F, -0.4F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cd0 = p_crown_duchy.addOrReplaceChild("cd0", CubeListBuilder.create()
                .texOffs(337, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(49, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(125, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(130, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(-3.99F, -0.8F, -3.99F));
        PartDefinition p_cd1 = p_crown_duchy.addOrReplaceChild("cd1", CubeListBuilder.create()
                .texOffs(342, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(56, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(135, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(140, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F))
                .texOffs(145, 138).addBox(-0.5F, -2.05F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.375F)),
                PartPose.offset(0F, -0.8F, -3.99F));
        PartDefinition p_cd2 = p_crown_duchy.addOrReplaceChild("cd2", CubeListBuilder.create()
                .texOffs(347, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(63, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(150, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(155, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(3.99F, -0.8F, -3.99F));
        PartDefinition p_cd3 = p_crown_duchy.addOrReplaceChild("cd3", CubeListBuilder.create()
                .texOffs(352, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(70, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(160, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(165, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd4 = p_crown_duchy.addOrReplaceChild("cd4", CubeListBuilder.create()
                .texOffs(357, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(77, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(170, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(175, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd5 = p_crown_duchy.addOrReplaceChild("cd5", CubeListBuilder.create()
                .texOffs(362, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(84, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(180, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(185, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd6 = p_crown_duchy.addOrReplaceChild("cd6", CubeListBuilder.create()
                .texOffs(367, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(91, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(190, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(195, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cd7 = p_crown_duchy.addOrReplaceChild("cd7", CubeListBuilder.create()
                .texOffs(372, 124).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(98, 124).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(200, 138).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(205, 138).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_cd_arch0 = p_crown_duchy.addOrReplaceChild("cd_arch0", CubeListBuilder.create()
                .texOffs(488, 75).addBox(-0.5F, -4.2F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cd_arch1 = p_crown_duchy.addOrReplaceChild("cd_arch1", CubeListBuilder.create()
                .texOffs(0, 84).addBox(-0.5F, -4.19F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.19F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_kingdom = p_head.addOrReplaceChild("crown_kingdom", CubeListBuilder.create()
                .texOffs(343, 115).addBox(-4.5F, -1.25F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(364, 115).addBox(-4.5F, -1.25F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(152, 56).addBox(-4.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(169, 56).addBox(3.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(209, 115).addBox(-4.5F, -1.725F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(232, 115).addBox(-4.5F, -1.725F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(369, 66).addBox(-4.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(388, 66).addBox(2.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(255, 115).addBox(-4.5F, 0.125F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(278, 115).addBox(-4.5F, 0.125F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(407, 66).addBox(-4.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(426, 66).addBox(2.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(105, 124).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(210, 138).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(215, 138).addBox(-4.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(220, 138).addBox(3.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(336, 45).addBox(-3.5F, -2.8F, -3.5F, 7F, 2F, 7F)
                .texOffs(276, 105).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.4384F, -0.4384F))
                .texOffs(285, 105).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.3984F, -0.22F, -0.3984F))
                .texOffs(294, 105).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4384F, -0.3984F, -0.22F))
                .texOffs(225, 138).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.1976F, -0.1576F))
                .texOffs(230, 138).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1976F, -0.08F, -0.1976F))
                .texOffs(235, 138).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1576F, -0.1576F, -0.08F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_ck0 = p_crown_kingdom.addOrReplaceChild("ck0", CubeListBuilder.create()
                .texOffs(240, 138).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(112, 124).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(245, 138).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(250, 138).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(-3.99F, -1.1F, -3.99F));
        PartDefinition p_ck1 = p_crown_kingdom.addOrReplaceChild("ck1", CubeListBuilder.create()
                .texOffs(377, 124).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(119, 124).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(235, 132).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(255, 138).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(260, 138).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offset(0F, -1.1F, -3.99F));
        PartDefinition p_ck2 = p_crown_kingdom.addOrReplaceChild("ck2", CubeListBuilder.create()
                .texOffs(265, 138).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(126, 124).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(270, 138).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(275, 138).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(3.99F, -1.1F, -3.99F));
        PartDefinition p_ck3 = p_crown_kingdom.addOrReplaceChild("ck3", CubeListBuilder.create()
                .texOffs(280, 138).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(133, 124).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(285, 138).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(290, 138).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck4 = p_crown_kingdom.addOrReplaceChild("ck4", CubeListBuilder.create()
                .texOffs(382, 124).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(140, 124).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(242, 132).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(295, 138).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(300, 138).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(0F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck5 = p_crown_kingdom.addOrReplaceChild("ck5", CubeListBuilder.create()
                .texOffs(305, 138).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(147, 124).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(310, 138).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(315, 138).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck6 = p_crown_kingdom.addOrReplaceChild("ck6", CubeListBuilder.create()
                .texOffs(387, 124).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(154, 124).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(249, 132).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(320, 138).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(325, 138).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck7 = p_crown_kingdom.addOrReplaceChild("ck7", CubeListBuilder.create()
                .texOffs(392, 124).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(161, 124).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(256, 132).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(330, 138).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(335, 138).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_ck_arch0a = p_crown_kingdom.addOrReplaceChild("ck_arch0a", CubeListBuilder.create()
                .texOffs(303, 105).addBox(-0.5F, -0.575F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0a2 = p_ck_arch0a.addOrReplaceChild("ck_arch0a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0a1 = p_ck_arch0a.addOrReplaceChild("ck_arch0a1", CubeListBuilder.create()
                .texOffs(312, 105).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch0b = p_crown_kingdom.addOrReplaceChild("ck_arch0b", CubeListBuilder.create()
                .texOffs(321, 105).addBox(-0.5F, -0.575F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0b2 = p_ck_arch0b.addOrReplaceChild("ck_arch0b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0b1 = p_ck_arch0b.addOrReplaceChild("ck_arch0b1", CubeListBuilder.create()
                .texOffs(330, 105).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1a = p_crown_kingdom.addOrReplaceChild("ck_arch1a", CubeListBuilder.create()
                .texOffs(339, 105).addBox(-0.5F, -0.565F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1a2 = p_ck_arch1a.addOrReplaceChild("ck_arch1a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1a1 = p_ck_arch1a.addOrReplaceChild("ck_arch1a1", CubeListBuilder.create()
                .texOffs(348, 105).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1b = p_crown_kingdom.addOrReplaceChild("ck_arch1b", CubeListBuilder.create()
                .texOffs(357, 105).addBox(-0.5F, -0.565F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1b2 = p_ck_arch1b.addOrReplaceChild("ck_arch1b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1b1 = p_ck_arch1b.addOrReplaceChild("ck_arch1b1", CubeListBuilder.create()
                .texOffs(366, 105).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_helm = p_head.addOrReplaceChild("helm", CubeListBuilder.create()
                .texOffs(462, 0).addBox(-4F, -8.65F, -3.75F, 8F, 4F, 8F, new CubeDeformation(-0.1F, -0.35F, -0.35F))
                .texOffs(168, 75).addBox(-3F, -9.15F, -2.7F, 6F, 1F, 6F, new CubeDeformation(0F, -0.05F, -0.3F))
                .texOffs(186, 56).addBox(-0.5F, -9.75F, -3.3F, 1F, 2F, 7F, new CubeDeformation(0F, -0.25F, -0.3F))
                .texOffs(272, 45).addBox(-4F, -5.75F, -3.975F, 8F, 1F, 8F, new CubeDeformation(0.03F, -0.15F, 0.015F))
                .texOffs(0, 115).addBox(-1F, -5.8F, -4.65F, 2F, 3F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.05F))
                .texOffs(107, 75).addBox(-4.325F, -5.4F, -4F, 2F, 5F, 3F, new CubeDeformation(-0.335F, -0.32F, -0.4F))
                .texOffs(233, 56).addBox(-4.025F, -5.1F, -1.85F, 1F, 3F, 6F, new CubeDeformation(-0.075F, -0.06F, -0.35F))
                .texOffs(118, 75).addBox(2.325F, -5.4F, -4F, 2F, 5F, 3F, new CubeDeformation(-0.335F, -0.32F, -0.4F))
                .texOffs(248, 56).addBox(3.025F, -5.1F, -1.85F, 1F, 3F, 6F, new CubeDeformation(-0.075F, -0.06F, -0.35F))
                .texOffs(400, 92).addBox(-4F, -5.4F, 3F, 8F, 4F, 1F, new CubeDeformation(-0.2F, -0.4F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_horn_r0 = p_helm.addOrReplaceChild("horn_r0", CubeListBuilder.create()
                .texOffs(375, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.16F, 0F, -0.16F))
                .texOffs(0, 105).addBox(-1F, -1.1F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4949F, -0.2F, -0.2805F))
                .texOffs(467, 115).addBox(-1.5F, -1.1F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2805F, -0.212F, -0.4949F)),
                PartPose.offsetAndRotation(-3.9F, -7.2F, -0.2F, 0.1047F, 0F, -1.1519F));
        PartDefinition p_horn_r0_o = p_horn_r0.addOrReplaceChild("horn_r0_o", CubeListBuilder.create()
                .texOffs(384, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.16F, -0.012F, -0.16F))
                .texOffs(11, 105).addBox(-1F, -1.1F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4949F, -0.224F, -0.2805F))
                .texOffs(478, 115).addBox(-1.5F, -1.1F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2805F, -0.236F, -0.4949F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_r1 = p_horn_r0.addOrReplaceChild("horn_r1", CubeListBuilder.create()
                .texOffs(393, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.264F, 0F, -0.264F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, 0.3491F));
        PartDefinition p_horn_r1_o = p_horn_r1.addOrReplaceChild("horn_r1_o", CubeListBuilder.create()
                .texOffs(402, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.264F, -0.012F, -0.264F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_r2 = p_horn_r1.addOrReplaceChild("horn_r2", CubeListBuilder.create()
                .texOffs(411, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.392F, 0F, -0.392F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, 0.4189F));
        PartDefinition p_horn_r2_o = p_horn_r2.addOrReplaceChild("horn_r2_o", CubeListBuilder.create()
                .texOffs(420, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.392F, -0.012F, -0.392F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_r3 = p_horn_r2.addOrReplaceChild("horn_r3", CubeListBuilder.create()
                .texOffs(397, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.052F, 0F, -0.052F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, 0.4189F));
        PartDefinition p_horn_r3_o = p_horn_r3.addOrReplaceChild("horn_r3_o", CubeListBuilder.create()
                .texOffs(402, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.052F, -0.012F, -0.052F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_r4 = p_horn_r3.addOrReplaceChild("horn_r4", CubeListBuilder.create()
                .texOffs(407, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.228F, 0F, -0.228F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, 0.3491F));
        PartDefinition p_horn_r4_o = p_horn_r4.addOrReplaceChild("horn_r4_o", CubeListBuilder.create()
                .texOffs(412, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.228F, -0.012F, -0.228F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_l0 = p_helm.addOrReplaceChild("horn_l0", CubeListBuilder.create()
                .texOffs(429, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.16F, 0F, -0.16F))
                .texOffs(22, 105).addBox(-1F, -1.1F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4949F, -0.2F, -0.2805F))
                .texOffs(489, 115).addBox(-1.5F, -1.1F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2805F, -0.212F, -0.4949F)),
                PartPose.offsetAndRotation(3.9F, -7.2F, -0.2F, 0.1047F, 0F, 1.1519F));
        PartDefinition p_horn_l0_o = p_horn_l0.addOrReplaceChild("horn_l0_o", CubeListBuilder.create()
                .texOffs(438, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.16F, -0.012F, -0.16F))
                .texOffs(33, 105).addBox(-1F, -1.1F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4949F, -0.224F, -0.2805F))
                .texOffs(500, 115).addBox(-1.5F, -1.1F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2805F, -0.236F, -0.4949F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_l1 = p_horn_l0.addOrReplaceChild("horn_l1", CubeListBuilder.create()
                .texOffs(447, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.264F, 0F, -0.264F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, -0.3491F));
        PartDefinition p_horn_l1_o = p_horn_l1.addOrReplaceChild("horn_l1_o", CubeListBuilder.create()
                .texOffs(456, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.264F, -0.012F, -0.264F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_l2 = p_horn_l1.addOrReplaceChild("horn_l2", CubeListBuilder.create()
                .texOffs(465, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.392F, 0F, -0.392F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, -0.4189F));
        PartDefinition p_horn_l2_o = p_horn_l2.addOrReplaceChild("horn_l2_o", CubeListBuilder.create()
                .texOffs(474, 105).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.392F, -0.012F, -0.392F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_l3 = p_horn_l2.addOrReplaceChild("horn_l3", CubeListBuilder.create()
                .texOffs(417, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.052F, 0F, -0.052F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, -0.4189F));
        PartDefinition p_horn_l3_o = p_horn_l3.addOrReplaceChild("horn_l3_o", CubeListBuilder.create()
                .texOffs(422, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.052F, -0.012F, -0.052F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_horn_l4 = p_horn_l3.addOrReplaceChild("horn_l4", CubeListBuilder.create()
                .texOffs(427, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.228F, 0F, -0.228F)),
                PartPose.offsetAndRotation(0F, -1.75F, 0F, 0F, 0F, -0.3491F));
        PartDefinition p_horn_l4_o = p_horn_l4.addOrReplaceChild("horn_l4_o", CubeListBuilder.create()
                .texOffs(432, 124).addBox(-0.5F, -1.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.228F, -0.012F, -0.228F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(227, 32).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.12F))
                .texOffs(226, 66).addBox(-2.5F, 0.6F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(169, 45).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F)
                .texOffs(455, 45).addBox(-2.5F, 1.2F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(437, 84).addBox(-2.5F, 1F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(458, 84).addBox(-2.5F, 4.35F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(439, 75).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.14F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_axe = p_weapon_r.addOrReplaceChild("axe", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -22.3F, -0.5F, 1F, 30F, 1F, new CubeDeformation(-0.036F, -0.3F, -0.036F))
                .texOffs(278, 56).addBox(-1F, -3.5F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.4496F, -0.3F, -0.4496F))
                .texOffs(149, 99).addBox(-1F, 4.15F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4771F, -0.15F, -0.4771F))
                .texOffs(168, 124).addBox(-0.5F, -4.09F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.29F, -0.0946F))
                .texOffs(263, 132).addBox(-1F, -4.09F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.302F, -0.125F))
                .texOffs(175, 124).addBox(-0.5F, 3.21F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.29F, -0.0946F))
                .texOffs(270, 132).addBox(-1F, 3.21F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.302F, -0.125F))
                .texOffs(182, 124).addBox(-0.5F, -9.29F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.29F, -0.0946F))
                .texOffs(277, 132).addBox(-1F, -9.29F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.302F, -0.125F))
                .texOffs(189, 124).addBox(-0.5F, -12.89F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.29F, -0.0946F))
                .texOffs(284, 132).addBox(-1F, -12.89F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.302F, -0.125F))
                .texOffs(196, 124).addBox(-0.5F, 6.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1479F, -0.3F, -0.15F))
                .texOffs(291, 132).addBox(-1F, 6.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.312F, -0.1479F))
                .texOffs(483, 105).addBox(-0.5F, 7.55F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0714F, -0.05F, -0.4653F))
                .texOffs(499, 128).addBox(-1.5F, 7.55F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4653F, -0.062F, -0.0714F))
                .texOffs(340, 138).addBox(-0.5F, 8.45F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.05F, -0.2F))
                .texOffs(340, 92).addBox(-0.5F, -17.8F, -1.18F, 1F, 5F, 1F, new CubeDeformation(-0.24F, -0.4F, -0.32F))
                .texOffs(345, 92).addBox(-0.5F, -17.8F, 0.18F, 1F, 5F, 1F, new CubeDeformation(-0.24F, -0.4F, -0.32F))
                .texOffs(326, 92).addBox(-0.5F, -21.6F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.0944F, 0F, -0.0207F))
                .texOffs(239, 99).addBox(-1F, -21.6F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.0207F, -0.012F, -0.0944F))
                .texOffs(492, 105).addBox(-0.5F, -22.22F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0178F, -0.32F, -0.3359F))
                .texOffs(0, 132).addBox(-1.5F, -22.22F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3359F, -0.332F, -0.0178F))
                .texOffs(501, 105).addBox(-0.5F, -18.02F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0178F, -0.32F, -0.3359F))
                .texOffs(9, 132).addBox(-1.5F, -18.02F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3359F, -0.332F, -0.0178F))
                .texOffs(437, 124).addBox(-0.5F, -23.75F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.15F, -0.2F))
                .texOffs(442, 124).addBox(-0.5F, -25.2F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.31F, -0.3F, -0.31F))
                .texOffs(447, 124).addBox(-0.5F, -26.35F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.41F, -0.45F, -0.41F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_axe_o = p_axe.addOrReplaceChild("axe_o", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-0.5F, -22.3F, -0.5F, 1F, 30F, 1F, new CubeDeformation(-0.036F, -0.312F, -0.036F))
                .texOffs(287, 56).addBox(-1F, -3.5F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.4496F, -0.312F, -0.4496F))
                .texOffs(158, 99).addBox(-1F, 4.15F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4771F, -0.162F, -0.4771F))
                .texOffs(203, 124).addBox(-0.5F, -4.09F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.314F, -0.0946F))
                .texOffs(298, 132).addBox(-1F, -4.09F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.326F, -0.125F))
                .texOffs(210, 124).addBox(-0.5F, 3.21F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.314F, -0.0946F))
                .texOffs(305, 132).addBox(-1F, 3.21F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.326F, -0.125F))
                .texOffs(217, 124).addBox(-0.5F, -9.29F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.314F, -0.0946F))
                .texOffs(312, 132).addBox(-1F, -9.29F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.326F, -0.125F))
                .texOffs(224, 124).addBox(-0.5F, -12.89F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.125F, -0.314F, -0.0946F))
                .texOffs(319, 132).addBox(-1F, -12.89F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0946F, -0.326F, -0.125F))
                .texOffs(231, 124).addBox(-0.5F, 6.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1479F, -0.324F, -0.15F))
                .texOffs(326, 132).addBox(-1F, 6.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.336F, -0.1479F))
                .texOffs(0, 110).addBox(-0.5F, 7.55F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0714F, -0.074F, -0.4653F))
                .texOffs(18, 132).addBox(-1.5F, 7.55F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4653F, -0.086F, -0.0714F))
                .texOffs(333, 92).addBox(-0.5F, -21.6F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.0944F, -0.024F, -0.0207F))
                .texOffs(246, 99).addBox(-1F, -21.6F, -0.5F, 2F, 4F, 1F, new CubeDeformation(-0.0207F, -0.036F, -0.0944F))
                .texOffs(9, 110).addBox(-0.5F, -22.22F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0178F, -0.344F, -0.3359F))
                .texOffs(27, 132).addBox(-1.5F, -22.22F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3359F, -0.356F, -0.0178F))
                .texOffs(18, 110).addBox(-0.5F, -18.02F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0178F, -0.344F, -0.3359F))
                .texOffs(36, 132).addBox(-1.5F, -18.02F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.3359F, -0.356F, -0.0178F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_axe_w244 = p_axe.addOrReplaceChild("axe_w244", CubeListBuilder.create()
                .texOffs(109, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -2.8444F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w245 = p_axe.addOrReplaceChild("axe_w245", CubeListBuilder.create()
                .texOffs(118, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -2.1333F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_axe_w246 = p_axe.addOrReplaceChild("axe_w246", CubeListBuilder.create()
                .texOffs(127, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -1.4222F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w247 = p_axe.addOrReplaceChild("axe_w247", CubeListBuilder.create()
                .texOffs(136, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, -0.7111F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_axe_w248 = p_axe.addOrReplaceChild("axe_w248", CubeListBuilder.create()
                .texOffs(145, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w249 = p_axe.addOrReplaceChild("axe_w249", CubeListBuilder.create()
                .texOffs(154, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 0.7111F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_axe_w250 = p_axe.addOrReplaceChild("axe_w250", CubeListBuilder.create()
                .texOffs(163, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 1.4222F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w251 = p_axe.addOrReplaceChild("axe_w251", CubeListBuilder.create()
                .texOffs(172, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 2.1333F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_axe_w252 = p_axe.addOrReplaceChild("axe_w252", CubeListBuilder.create()
                .texOffs(181, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.296F, -0.2408F, -0.296F)),
                PartPose.offsetAndRotation(0F, 2.8444F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w253 = p_axe.addOrReplaceChild("axe_w253", CubeListBuilder.create()
                .texOffs(190, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 4.6375F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w254 = p_axe.addOrReplaceChild("axe_w254", CubeListBuilder.create()
                .texOffs(199, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 5.3125F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_axe_w255 = p_axe.addOrReplaceChild("axe_w255", CubeListBuilder.create()
                .texOffs(208, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 5.9875F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_axe_w256 = p_axe.addOrReplaceChild("axe_w256", CubeListBuilder.create()
                .texOffs(217, 120).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.3312F, -0.2408F, -0.3312F)),
                PartPose.offsetAndRotation(0F, 6.6625F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_axe_single = p_axe.addOrReplaceChild("axe_single", CubeListBuilder.create(),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_s_root = p_axe_single.addOrReplaceChild("blade_s_root", CubeListBuilder.create()
                .texOffs(285, 92).addBox(-1F, -2F, -1.75F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.25F))
                .texOffs(253, 99).addBox(-0.5F, -1.5F, -3.05F, 1F, 3F, 2F, new CubeDeformation(-0.08F, -0.2F, -0.25F)),
                PartPose.offset(0F, -19.6F, -0.4F));
        PartDefinition p_blade_s0 = p_blade_s_root.addOrReplaceChild("blade_s0", CubeListBuilder.create()
                .texOffs(501, 92).addBox(-0.5F, -0.5F, -5.1599F, 1F, 1F, 4F, new CubeDeformation(-0.2F, -0.1112F, -0.4401F))
                .texOffs(167, 99).addBox(-0.5F, -1F, -7.1661F, 1F, 2F, 3F, new CubeDeformation(-0.31F, -0.4038F, -0.4536F))
                .texOffs(452, 124).addBox(-0.5F, -1F, -7.6225F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.3001F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.3818F, 0F, 0F));
        PartDefinition p_blade_s1 = p_blade_s_root.addOrReplaceChild("blade_s1", CubeListBuilder.create()
                .texOffs(0, 99).addBox(-0.5F, -0.5F, -5.1056F, 1F, 1F, 4F, new CubeDeformation(-0.2F, -0.1187F, -0.4944F))
                .texOffs(176, 99).addBox(-0.5F, -1F, -7.0244F, 1F, 2F, 3F, new CubeDeformation(-0.306F, -0.4154F, -0.4869F))
                .texOffs(457, 124).addBox(-0.5F, -1F, -7.4475F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.3137F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.2378F, 0F, 0F));
        PartDefinition p_blade_s2 = p_blade_s_root.addOrReplaceChild("blade_s2", CubeListBuilder.create()
                .texOffs(27, 110).addBox(-0.5F, -0.5F, -4.5514F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1263F, -0.0486F))
                .texOffs(7, 115).addBox(-0.5F, -1F, -6.3826F, 1F, 2F, 2F, new CubeDeformation(-0.302F, -0.427F, -0.0201F))
                .texOffs(462, 124).addBox(-0.5F, -1F, -7.2725F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.3273F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.0938F, 0F, 0F));
        PartDefinition p_blade_s3 = p_blade_s_root.addOrReplaceChild("blade_s3", CubeListBuilder.create()
                .texOffs(36, 110).addBox(-0.5F, -0.5F, -4.4971F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1338F, -0.1029F))
                .texOffs(14, 115).addBox(-0.5F, -1F, -6.2409F, 1F, 2F, 2F, new CubeDeformation(-0.31F, -0.4386F, -0.0534F))
                .texOffs(467, 124).addBox(-0.5F, -1F, -7.0975F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.3409F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.0502F, 0F, 0F));
        PartDefinition p_blade_s4 = p_blade_s_root.addOrReplaceChild("blade_s4", CubeListBuilder.create()
                .texOffs(45, 110).addBox(-0.5F, -0.5F, -4.4971F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1338F, -0.1029F))
                .texOffs(21, 115).addBox(-0.5F, -1F, -6.2409F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.4386F, -0.0534F))
                .texOffs(472, 124).addBox(-0.5F, -1F, -7.0975F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.3409F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.1942F, 0F, 0F));
        PartDefinition p_blade_s5 = p_blade_s_root.addOrReplaceChild("blade_s5", CubeListBuilder.create()
                .texOffs(54, 110).addBox(-0.5F, -0.5F, -4.5514F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1263F, -0.0486F))
                .texOffs(28, 115).addBox(-0.5F, -1F, -6.3826F, 1F, 2F, 2F, new CubeDeformation(-0.302F, -0.427F, -0.0201F))
                .texOffs(477, 124).addBox(-0.5F, -1F, -7.2725F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.3273F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.3382F, 0F, 0F));
        PartDefinition p_blade_s6 = p_blade_s_root.addOrReplaceChild("blade_s6", CubeListBuilder.create()
                .texOffs(11, 99).addBox(-0.5F, -0.5F, -5.1056F, 1F, 1F, 4F, new CubeDeformation(-0.2F, -0.1187F, -0.4944F))
                .texOffs(185, 99).addBox(-0.5F, -1F, -7.0244F, 1F, 2F, 3F, new CubeDeformation(-0.31F, -0.4154F, -0.4869F))
                .texOffs(482, 124).addBox(-0.5F, -1F, -7.4475F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.3137F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.4821F, 0F, 0F));
        PartDefinition p_blade_s7 = p_blade_s_root.addOrReplaceChild("blade_s7", CubeListBuilder.create()
                .texOffs(22, 99).addBox(-0.5F, -0.5F, -5.1599F, 1F, 1F, 4F, new CubeDeformation(-0.2F, -0.1112F, -0.4401F))
                .texOffs(194, 99).addBox(-0.5F, -1F, -7.1661F, 1F, 2F, 3F, new CubeDeformation(-0.306F, -0.4038F, -0.4536F))
                .texOffs(487, 124).addBox(-0.5F, -1F, -7.6225F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.3001F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.6261F, 0F, 0F));
        PartDefinition p_blade_s_beard0 = p_blade_s_root.addOrReplaceChild("blade_s_beard0", CubeListBuilder.create()
                .texOffs(260, 99).addBox(-0.5F, -1.22F, -0.7F, 1F, 3F, 2F, new CubeDeformation(-0.32F, -0.22F, 0F))
                .texOffs(312, 99).addBox(-0.5F, -1.625F, -1.475F, 1F, 4F, 1F, new CubeDeformation(-0.425F, -0.425F, -0.125F)),
                PartPose.offsetAndRotation(0F, 3.2F, -4.4F, 0.1396F, 0F, 0F));
        PartDefinition p_blade_s_beard1 = p_blade_s_root.addOrReplaceChild("blade_s_beard1", CubeListBuilder.create()
                .texOffs(267, 99).addBox(-0.5F, -1.34F, -0.7F, 1F, 3F, 2F, new CubeDeformation(-0.32F, -0.34F, 0F))
                .texOffs(199, 115).addBox(-0.5F, -1.275F, -1.475F, 1F, 3F, 1F, new CubeDeformation(-0.425F, -0.075F, -0.125F)),
                PartPose.offsetAndRotation(0F, 4.9F, -5F, 0.1396F, 0F, 0F));
        PartDefinition p_blade_s_beard2 = p_blade_s_root.addOrReplaceChild("blade_s_beard2", CubeListBuilder.create()
                .texOffs(35, 115).addBox(-0.5F, -1.05F, -0.7F, 1F, 2F, 2F, new CubeDeformation(-0.32F, -0.05F, 0F))
                .texOffs(204, 115).addBox(-0.5F, -1.5375F, -1.475F, 1F, 3F, 1F, new CubeDeformation(-0.425F, -0.3375F, -0.125F)),
                PartPose.offsetAndRotation(0F, 6.2F, -5.5F, 0.1396F, 0F, 0F));
        PartDefinition p_axe_poll = p_axe_single.addOrReplaceChild("axe_poll", CubeListBuilder.create()
                .texOffs(274, 99).addBox(-0.5F, -0.4F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.1479F, -0.4F, -0.15F))
                .texOffs(42, 115).addBox(-1F, -0.4F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.15F, -0.412F, -0.1479F))
                .texOffs(203, 99).addBox(-0.5F, 1.65F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.0331F, -0.35F, -0.3729F))
                .texOffs(226, 120).addBox(-1.5F, 1.65F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.3729F, -0.362F, -0.0331F))
                .texOffs(238, 124).addBox(-0.5F, 2.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1097F, -0.3F, -0.0576F))
                .texOffs(333, 132).addBox(-1F, 2.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0576F, -0.312F, -0.1097F)),
                PartPose.offsetAndRotation(0F, -19.6F, 0.8F, 1.5708F, 0F, 0F));
        PartDefinition p_axe_poll_o = p_axe_poll.addOrReplaceChild("axe_poll_o", CubeListBuilder.create()
                .texOffs(281, 99).addBox(-0.5F, -0.4F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.1479F, -0.424F, -0.15F))
                .texOffs(49, 115).addBox(-1F, -0.4F, -0.5F, 2F, 3F, 1F, new CubeDeformation(-0.15F, -0.436F, -0.1479F))
                .texOffs(212, 99).addBox(-0.5F, 1.65F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.0331F, -0.374F, -0.3729F))
                .texOffs(235, 120).addBox(-1.5F, 1.65F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.3729F, -0.386F, -0.0331F))
                .texOffs(245, 124).addBox(-0.5F, 2.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.1097F, -0.324F, -0.0576F))
                .texOffs(340, 132).addBox(-1F, 2.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.0576F, -0.336F, -0.1097F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_axe_double = p_axe.addOrReplaceChild("axe_double", CubeListBuilder.create()
                .texOffs(56, 115).addBox(-1.65F, -20.6F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(63, 115).addBox(0.65F, -20.6F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_f_root = p_axe_double.addOrReplaceChild("blade_f_root", CubeListBuilder.create()
                .texOffs(294, 92).addBox(-1F, -2F, -1.75F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.25F))
                .texOffs(288, 99).addBox(-0.5F, -1.5F, -3.05F, 1F, 3F, 2F, new CubeDeformation(-0.08F, -0.2F, -0.25F)),
                PartPose.offset(0F, -19.6F, -0.4F));
        PartDefinition p_blade_f0 = p_blade_f_root.addOrReplaceChild("blade_f0", CubeListBuilder.create()
                .texOffs(63, 110).addBox(-0.5F, -0.5F, -4.5954F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0609F, -0.0046F))
                .texOffs(221, 99).addBox(-0.5F, -1F, -6.9976F, 1F, 2F, 3F, new CubeDeformation(-0.31F, -0.3267F, -0.4932F))
                .texOffs(492, 124).addBox(-0.5F, -1F, -7.4144F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.2097F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.6826F, 0F, 0F));
        PartDefinition p_blade_f1 = p_blade_f_root.addOrReplaceChild("blade_f1", CubeListBuilder.create()
                .texOffs(72, 110).addBox(-0.5F, -0.5F, -4.5485F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0687F, -0.0515F))
                .texOffs(70, 115).addBox(-0.5F, -1F, -6.3752F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.3386F, -0.0219F))
                .texOffs(497, 124).addBox(-0.5F, -1F, -7.2633F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.2236F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.512F, 0F, 0F));
        PartDefinition p_blade_f2 = p_blade_f_root.addOrReplaceChild("blade_f2", CubeListBuilder.create()
                .texOffs(81, 110).addBox(-0.5F, -0.5F, -4.5017F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0764F, -0.0983F))
                .texOffs(77, 115).addBox(-0.5F, -1F, -6.2528F, 1F, 2F, 2F, new CubeDeformation(-0.302F, -0.3505F, -0.0506F))
                .texOffs(502, 124).addBox(-0.5F, -1F, -7.1122F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.2375F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.3413F, 0F, 0F));
        PartDefinition p_blade_f3 = p_blade_f_root.addOrReplaceChild("blade_f3", CubeListBuilder.create()
                .texOffs(90, 110).addBox(-0.5F, -0.5F, -4.4548F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0841F, -0.1452F))
                .texOffs(84, 115).addBox(-0.5F, -1F, -6.1304F, 1F, 2F, 2F, new CubeDeformation(-0.31F, -0.3623F, -0.0793F))
                .texOffs(507, 124).addBox(-0.5F, -1F, -6.9611F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.2514F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.1707F, 0F, 0F));
        PartDefinition p_blade_f4 = p_blade_f_root.addOrReplaceChild("blade_f4", CubeListBuilder.create()
                .texOffs(99, 110).addBox(-0.5F, -0.5F, -4.408F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0919F, -0.192F))
                .texOffs(91, 115).addBox(-0.5F, -1F, -6.008F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.3742F, -0.108F))
                .texOffs(0, 128).addBox(-0.5F, -1F, -6.81F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.2654F, -0.01F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_blade_f5 = p_blade_f_root.addOrReplaceChild("blade_f5", CubeListBuilder.create()
                .texOffs(108, 110).addBox(-0.5F, -0.5F, -4.4548F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0841F, -0.1452F))
                .texOffs(98, 115).addBox(-0.5F, -1F, -6.1304F, 1F, 2F, 2F, new CubeDeformation(-0.302F, -0.3623F, -0.0793F))
                .texOffs(5, 128).addBox(-0.5F, -1F, -6.9611F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.2514F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.1707F, 0F, 0F));
        PartDefinition p_blade_f6 = p_blade_f_root.addOrReplaceChild("blade_f6", CubeListBuilder.create()
                .texOffs(117, 110).addBox(-0.5F, -0.5F, -4.5017F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0764F, -0.0983F))
                .texOffs(105, 115).addBox(-0.5F, -1F, -6.2528F, 1F, 2F, 2F, new CubeDeformation(-0.31F, -0.3505F, -0.0506F))
                .texOffs(10, 128).addBox(-0.5F, -1F, -7.1122F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.2375F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.3413F, 0F, 0F));
        PartDefinition p_blade_f7 = p_blade_f_root.addOrReplaceChild("blade_f7", CubeListBuilder.create()
                .texOffs(126, 110).addBox(-0.5F, -0.5F, -4.5485F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0687F, -0.0515F))
                .texOffs(112, 115).addBox(-0.5F, -1F, -6.3752F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.3386F, -0.0219F))
                .texOffs(15, 128).addBox(-0.5F, -1F, -7.2633F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.2236F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.512F, 0F, 0F));
        PartDefinition p_blade_f8 = p_blade_f_root.addOrReplaceChild("blade_f8", CubeListBuilder.create()
                .texOffs(135, 110).addBox(-0.5F, -0.5F, -4.5954F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.0609F, -0.0046F))
                .texOffs(230, 99).addBox(-0.5F, -1F, -6.9976F, 1F, 2F, 3F, new CubeDeformation(-0.302F, -0.3267F, -0.4932F))
                .texOffs(20, 128).addBox(-0.5F, -1F, -7.4144F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.2097F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.6826F, 0F, 0F));
        PartDefinition p_blade_b_root = p_axe_double.addOrReplaceChild("blade_b_root", CubeListBuilder.create()
                .texOffs(303, 92).addBox(-1F, -2F, -0.25F, 2F, 4F, 2F, new CubeDeformation(-0.38F, -0.3F, -0.25F))
                .texOffs(295, 99).addBox(-0.5F, -1.5F, 1.05F, 1F, 3F, 2F, new CubeDeformation(-0.08F, -0.2F, -0.25F)),
                PartPose.offset(0F, -19.6F, 0.4F));
        PartDefinition p_blade_b0 = p_blade_b_root.addOrReplaceChild("blade_b0", CubeListBuilder.create()
                .texOffs(144, 110).addBox(-0.5F, -0.5F, 1.3227F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1154F, -0.2773F))
                .texOffs(119, 115).addBox(-0.5F, -1F, 3.7852F, 1F, 2F, 2F, new CubeDeformation(-0.31F, -0.4103F, -0.1603F))
                .texOffs(25, 128).addBox(-0.5F, -1F, 5.535F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.3078F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.5803F, 0F, 0F));
        PartDefinition p_blade_b1 = p_blade_b_root.addOrReplaceChild("blade_b1", CubeListBuilder.create()
                .texOffs(153, 110).addBox(-0.5F, -0.5F, 1.2763F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1229F, -0.3237F))
                .texOffs(126, 115).addBox(-0.5F, -1F, 3.6637F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.4218F, -0.1888F))
                .texOffs(30, 128).addBox(-0.5F, -1F, 5.385F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.3212F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.4145F, 0F, 0F));
        PartDefinition p_blade_b2 = p_blade_b_root.addOrReplaceChild("blade_b2", CubeListBuilder.create()
                .texOffs(162, 110).addBox(-0.5F, -0.5F, 1.2298F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1304F, -0.3702F))
                .texOffs(133, 115).addBox(-0.5F, -1F, 3.5423F, 1F, 2F, 2F, new CubeDeformation(-0.302F, -0.4332F, -0.2172F))
                .texOffs(35, 128).addBox(-0.5F, -1F, 5.235F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.3346F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.2487F, 0F, 0F));
        PartDefinition p_blade_b3 = p_blade_b_root.addOrReplaceChild("blade_b3", CubeListBuilder.create()
                .texOffs(171, 110).addBox(-0.5F, -0.5F, 1.1832F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1378F, -0.4168F))
                .texOffs(140, 115).addBox(-0.5F, -1F, 3.4207F, 1F, 2F, 2F, new CubeDeformation(-0.31F, -0.4447F, -0.2458F))
                .texOffs(40, 128).addBox(-0.5F, -1F, 5.085F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.3481F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0.0829F, 0F, 0F));
        PartDefinition p_blade_b4 = p_blade_b_root.addOrReplaceChild("blade_b4", CubeListBuilder.create()
                .texOffs(180, 110).addBox(-0.5F, -0.5F, 1.1832F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1378F, -0.4168F))
                .texOffs(147, 115).addBox(-0.5F, -1F, 3.4207F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.4447F, -0.2458F))
                .texOffs(45, 128).addBox(-0.5F, -1F, 5.085F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.3481F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.0829F, 0F, 0F));
        PartDefinition p_blade_b5 = p_blade_b_root.addOrReplaceChild("blade_b5", CubeListBuilder.create()
                .texOffs(189, 110).addBox(-0.5F, -0.5F, 1.2298F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1304F, -0.3702F))
                .texOffs(154, 115).addBox(-0.5F, -1F, 3.5423F, 1F, 2F, 2F, new CubeDeformation(-0.302F, -0.4332F, -0.2172F))
                .texOffs(50, 128).addBox(-0.5F, -1F, 5.235F, 1F, 2F, 1F, new CubeDeformation(-0.414F, -0.3346F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.2487F, 0F, 0F));
        PartDefinition p_blade_b6 = p_blade_b_root.addOrReplaceChild("blade_b6", CubeListBuilder.create()
                .texOffs(198, 110).addBox(-0.5F, -0.5F, 1.2763F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1229F, -0.3237F))
                .texOffs(161, 115).addBox(-0.5F, -1F, 3.6637F, 1F, 2F, 2F, new CubeDeformation(-0.31F, -0.4218F, -0.1888F))
                .texOffs(55, 128).addBox(-0.5F, -1F, 5.385F, 1F, 2F, 1F, new CubeDeformation(-0.42F, -0.3212F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.4145F, 0F, 0F));
        PartDefinition p_blade_b7 = p_blade_b_root.addOrReplaceChild("blade_b7", CubeListBuilder.create()
                .texOffs(207, 110).addBox(-0.5F, -0.5F, 1.3227F, 1F, 1F, 3F, new CubeDeformation(-0.2F, -0.1154F, -0.2773F))
                .texOffs(168, 115).addBox(-0.5F, -1F, 3.7852F, 1F, 2F, 2F, new CubeDeformation(-0.306F, -0.4103F, -0.1603F))
                .texOffs(60, 128).addBox(-0.5F, -1F, 5.535F, 1F, 2F, 1F, new CubeDeformation(-0.417F, -0.3078F, -0.01F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, -0.5803F, 0F, 0F));
        PartDefinition p_ringarm_r = p_arm_r.addOrReplaceChild("ringarm_r", CubeListBuilder.create()
                .texOffs(193, 75).addBox(-3F, 1.55F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.38F, -0.05F, -0.42F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_mailarm_r = p_arm_r.addOrReplaceChild("mailarm_r", CubeListBuilder.create()
                .texOffs(31, 32).addBox(-3F, -2F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(244, 32).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.12F))
                .texOffs(247, 66).addBox(-2.5F, 0.6F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.05F, 0F, -0.1F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(186, 45).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F)
                .texOffs(476, 45).addBox(-2.5F, 1.2F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(479, 84).addBox(-2.5F, 1F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(0, 92).addBox(-2.5F, 4.35F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(456, 75).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.14F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_ringarm_l = p_arm_l.addOrReplaceChild("ringarm_l", CubeListBuilder.create()
                .texOffs(218, 75).addBox(-3F, 1.55F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.38F, -0.05F, -0.42F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_mailarm_l = p_arm_l.addOrReplaceChild("mailarm_l", CubeListBuilder.create()
                .texOffs(56, 32).addBox(-3F, -2F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wrap_arm = p_arm_l.addOrReplaceChild("wrap_arm", CubeListBuilder.create()
                .texOffs(365, 45).addBox(-3F, 0.7F, -3F, 6F, 3F, 6F, new CubeDeformation(-0.34F, -0.2F, -0.38F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_pauld3_r = p_shoulder_r.addOrReplaceChild("pauld3_r", CubeListBuilder.create()
                .texOffs(477, 32).addBox(-3.5F, -3.35F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.1F, -0.15F, -0.1F))
                .texOffs(54, 45).addBox(-3.85F, -1.2F, -3.5F, 5F, 3F, 7F, new CubeDeformation(-0.15F, -0.4F, -0.4F))
                .texOffs(268, 66).addBox(-3.6F, 1.2F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tusk_r0 = p_pauld3_r.addOrReplaceChild("tusk_r0", CubeListBuilder.create()
                .texOffs(216, 110).addBox(-1F, -1.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.38F)),
                PartPose.offsetAndRotation(-2.2F, -3F, -2.1F, 0F, 0F, -0.5934F));
        PartDefinition p_tusk_r0b = p_tusk_r0.addOrReplaceChild("tusk_r0b", CubeListBuilder.create()
                .texOffs(65, 128).addBox(-0.5F, -1.675F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.175F, -0.08F))
                .texOffs(345, 138).addBox(-0.5F, -2.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.28F, 0F, -0.28F)),
                PartPose.offsetAndRotation(0F, -1.4F, 0F, 0F, 0F, 0.4538F));
        PartDefinition p_tusk_r1 = p_pauld3_r.addOrReplaceChild("tusk_r1", CubeListBuilder.create()
                .texOffs(225, 110).addBox(-1F, -1.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.38F)),
                PartPose.offsetAndRotation(-2.2F, -3F, 0F, 0F, 0F, -0.5934F));
        PartDefinition p_tusk_r1b = p_tusk_r1.addOrReplaceChild("tusk_r1b", CubeListBuilder.create()
                .texOffs(70, 128).addBox(-0.5F, -1.675F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.175F, -0.08F))
                .texOffs(350, 138).addBox(-0.5F, -2.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.28F, 0F, -0.28F)),
                PartPose.offsetAndRotation(0F, -1.4F, 0F, 0F, 0F, 0.4538F));
        PartDefinition p_tusk_r2 = p_pauld3_r.addOrReplaceChild("tusk_r2", CubeListBuilder.create()
                .texOffs(234, 110).addBox(-1F, -1.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.38F)),
                PartPose.offsetAndRotation(-2.2F, -3F, 2.1F, 0F, 0F, -0.5934F));
        PartDefinition p_tusk_r2b = p_tusk_r2.addOrReplaceChild("tusk_r2b", CubeListBuilder.create()
                .texOffs(75, 128).addBox(-0.5F, -1.675F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.175F, -0.08F))
                .texOffs(355, 138).addBox(-0.5F, -2.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.28F, 0F, -0.28F)),
                PartPose.offsetAndRotation(0F, -1.4F, 0F, 0F, 0F, 0.4538F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_pauld3_l = p_shoulder_l.addOrReplaceChild("pauld3_l", CubeListBuilder.create()
                .texOffs(0, 45).addBox(-2.5F, -3.35F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.1F, -0.15F, -0.1F))
                .texOffs(79, 45).addBox(-1.15F, -1.2F, -3.5F, 5F, 3F, 7F, new CubeDeformation(-0.15F, -0.4F, -0.4F))
                .texOffs(289, 66).addBox(-0.4F, 1.2F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tusk_l0 = p_pauld3_l.addOrReplaceChild("tusk_l0", CubeListBuilder.create()
                .texOffs(243, 110).addBox(-1F, -1.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.38F)),
                PartPose.offsetAndRotation(2.2F, -3F, -2.1F, 0F, 0F, 0.5934F));
        PartDefinition p_tusk_l0b = p_tusk_l0.addOrReplaceChild("tusk_l0b", CubeListBuilder.create()
                .texOffs(80, 128).addBox(-0.5F, -1.675F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.175F, -0.08F))
                .texOffs(360, 138).addBox(-0.5F, -2.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.28F, 0F, -0.28F)),
                PartPose.offsetAndRotation(0F, -1.4F, 0F, 0F, 0F, -0.4538F));
        PartDefinition p_tusk_l1 = p_pauld3_l.addOrReplaceChild("tusk_l1", CubeListBuilder.create()
                .texOffs(252, 110).addBox(-1F, -1.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.38F)),
                PartPose.offsetAndRotation(2.2F, -3F, 0F, 0F, 0F, 0.5934F));
        PartDefinition p_tusk_l1b = p_tusk_l1.addOrReplaceChild("tusk_l1b", CubeListBuilder.create()
                .texOffs(85, 128).addBox(-0.5F, -1.675F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.175F, -0.08F))
                .texOffs(365, 138).addBox(-0.5F, -2.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.28F, 0F, -0.28F)),
                PartPose.offsetAndRotation(0F, -1.4F, 0F, 0F, 0F, -0.4538F));
        PartDefinition p_tusk_l2 = p_pauld3_l.addOrReplaceChild("tusk_l2", CubeListBuilder.create()
                .texOffs(261, 110).addBox(-1F, -1.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.1F, -0.38F)),
                PartPose.offsetAndRotation(2.2F, -3F, 2.1F, 0F, 0F, 0.5934F));
        PartDefinition p_tusk_l2b = p_tusk_l2.addOrReplaceChild("tusk_l2b", CubeListBuilder.create()
                .texOffs(90, 128).addBox(-0.5F, -1.675F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.175F, -0.08F))
                .texOffs(370, 138).addBox(-0.5F, -2.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.28F, 0F, -0.28F)),
                PartPose.offsetAndRotation(0F, -1.4F, 0F, 0F, 0F, -0.4538F));
        PartDefinition p_pauld2_l = p_shoulder_l.addOrReplaceChild("pauld2_l", CubeListBuilder.create()
                .texOffs(27, 45).addBox(-2.55F, -3.3F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.15F, -0.2F, -0.2F))
                .texOffs(390, 45).addBox(-1.2F, -1.25F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.2F, -0.45F, 0F))
                .texOffs(310, 66).addBox(-0.45F, 1.05F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.25F, -0.05F, -0.3F))
                .texOffs(263, 56).addBox(-2.65F, -5.35F, -3F, 1F, 3F, 6F, new CubeDeformation(-0.05F, -0.45F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bare_chest = p_chest.addOrReplaceChild("bare_chest", CubeListBuilder.create()
                .texOffs(309, 0).addBox(-5F, -7.5F, -3F, 10F, 8F, 6F, new CubeDeformation(-0.38F, -0.4F, -0.25F))
                .texOffs(33, 99).addBox(-4.075F, -6.45F, -3.425F, 4F, 4F, 1F, new CubeDeformation(-0.175F, -0.25F, -0.175F))
                .texOffs(44, 99).addBox(0.075F, -6.45F, -3.425F, 4F, 4F, 1F, new CubeDeformation(-0.175F, -0.25F, -0.175F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_harness = p_chest.addOrReplaceChild("harness", CubeListBuilder.create(),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_harness_r = p_harness.addOrReplaceChild("harness_r", CubeListBuilder.create()
                .texOffs(296, 56).addBox(-5.5F, -1F, -3F, 11F, 2F, 6F, new CubeDeformation(-0.3F, -0.38F, -0.14F)),
                PartPose.offsetAndRotation(0F, -3.4F, 0F, 0F, 0F, -0.6632F));
        PartDefinition p_harness_l = p_harness.addOrReplaceChild("harness_l", CubeListBuilder.create()
                .texOffs(331, 56).addBox(-5.5F, -1F, -3F, 11F, 2F, 6F, new CubeDeformation(-0.3F, -0.38F, -0.08F)),
                PartPose.offsetAndRotation(0F, -3.4F, 0F, 0F, 0F, 0.6632F));
        PartDefinition p_disc = p_harness.addOrReplaceChild("disc", CubeListBuilder.create()
                .texOffs(436, 92).addBox(-1F, -0.25F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2729F, -0.25F, -0.2446F))
                .texOffs(415, 115).addBox(-2F, -0.25F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.2446F, -0.262F, -0.2729F))
                .texOffs(44, 105).addBox(-1F, 0.125F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4834F, -0.275F, -0.2528F))
                .texOffs(0, 120).addBox(-1.5F, 0.125F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2528F, -0.287F, -0.4834F))
                .texOffs(375, 138).addBox(-0.5F, 0.475F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.325F, -0.004F)),
                PartPose.offsetAndRotation(0F, -3.4F, -2.9F, 1.5708F, 0F, 0F));
        PartDefinition p_disc_o = p_disc.addOrReplaceChild("disc_o", CubeListBuilder.create()
                .texOffs(449, 92).addBox(-1F, -0.25F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.2729F, -0.274F, -0.2446F))
                .texOffs(428, 115).addBox(-2F, -0.25F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.2446F, -0.286F, -0.2729F))
                .texOffs(55, 105).addBox(-1F, 0.125F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.4834F, -0.299F, -0.2528F))
                .texOffs(11, 120).addBox(-1.5F, 0.125F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.2528F, -0.311F, -0.4834F))
                .texOffs(380, 138).addBox(-0.5F, 0.475F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.004F, -0.337F, -0.004F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_hauberk = p_chest.addOrReplaceChild("hauberk", CubeListBuilder.create()
                .texOffs(342, 0).addBox(-5F, -7.4F, -3F, 10F, 8F, 6F, new CubeDeformation(-0.25F, -0.3F, -0.1F))
                .texOffs(308, 75).addBox(-4F, -6.6F, -3.525F, 8F, 6F, 1F, new CubeDeformation(0F, -0.4F, -0.175F))
                .texOffs(327, 75).addBox(-4F, -6.6F, 2.5F, 8F, 6F, 1F, new CubeDeformation(0F, -0.4F, -0.2F))
                .texOffs(347, 132).addBox(-1F, -5.55F, -3.925F, 2F, 1F, 1F, new CubeDeformation(-0.1F, -0.15F, -0.275F))
                .texOffs(354, 132).addBox(-1F, -3.95F, -3.925F, 2F, 1F, 1F, new CubeDeformation(-0.1F, -0.15F, -0.275F))
                .texOffs(361, 132).addBox(-1F, -2.35F, -3.925F, 2F, 1F, 1F, new CubeDeformation(-0.1F, -0.15F, -0.275F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_strap2 = p_chest.addOrReplaceChild("strap2", CubeListBuilder.create()
                .texOffs(368, 32).addBox(-6F, -1F, -4.05F, 12F, 2F, 8F, new CubeDeformation(-0.4F, -0.25F, -0.45F))
                .texOffs(252, 124).addBox(-0.6F, -1F, -4.175F, 2F, 2F, 1F, new CubeDeformation(-0.2F, 0F, -0.225F)),
                PartPose.offsetAndRotation(0F, -3.6F, 0F, 0F, 0F, 0.5934F));
        PartDefinition p_scales = p_chest.addOrReplaceChild("scales", CubeListBuilder.create()
                .texOffs(274, 0).addBox(-5F, -7.4F, -3.5F, 10F, 8F, 7F, new CubeDeformation(-0.1F, -0.3F, -0.45F))
                .texOffs(266, 75).addBox(-4.5F, -6.5F, -3.8F, 9F, 6F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.1F))
                .texOffs(366, 56).addBox(-4.5F, -7.425F, -3.65F, 9F, 1F, 7F, new CubeDeformation(-0.1F, -0.075F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_boss3 = p_scales.addOrReplaceChild("boss3", CubeListBuilder.create()
                .texOffs(158, 92).addBox(-1F, -0.25F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1581F, -0.25F, -0.4675F))
                .texOffs(385, 115).addBox(-2.5F, -0.25F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4675F, -0.262F, -0.1581F))
                .texOffs(66, 105).addBox(-1F, 0.175F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.3877F, -0.225F, -0.0218F))
                .texOffs(22, 120).addBox(-1.5F, 0.175F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.0218F, -0.237F, -0.3877F))
                .texOffs(244, 120).addBox(-1F, 0.625F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.275F, -0.4F)),
                PartPose.offsetAndRotation(0F, -3.5F, -3.6F, 1.5708F, 0F, 0F));
        PartDefinition p_boss3_o = p_boss3.addOrReplaceChild("boss3_o", CubeListBuilder.create()
                .texOffs(173, 92).addBox(-1F, -0.25F, -2.5F, 2F, 1F, 5F, new CubeDeformation(-0.1581F, -0.274F, -0.4675F))
                .texOffs(400, 115).addBox(-2.5F, -0.25F, -1F, 5F, 1F, 2F, new CubeDeformation(-0.4675F, -0.286F, -0.1581F))
                .texOffs(77, 105).addBox(-1F, 0.175F, -1.5F, 2F, 1F, 3F, new CubeDeformation(-0.3877F, -0.249F, -0.0218F))
                .texOffs(33, 120).addBox(-1.5F, 0.175F, -1F, 3F, 1F, 2F, new CubeDeformation(-0.0218F, -0.261F, -0.3877F))
                .texOffs(253, 120).addBox(-1F, 0.625F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.287F, -0.4F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_pelt = p_chest.addOrReplaceChild("pelt", CubeListBuilder.create()
                .texOffs(325, 32).addBox(-7F, -2.05F, -2.25F, 14F, 3F, 7F, new CubeDeformation(-0.4F, -0.15F, -0.45F))
                .texOffs(291, 84).addBox(-5.5F, -3.15F, 0.15F, 11F, 2F, 4F, new CubeDeformation(-0.1F, -0.45F, -0.05F))
                .texOffs(350, 92).addBox(-6F, 0.3F, 2.6F, 12F, 3F, 2F, new CubeDeformation(-0.2F, -0.3F, 0F))
                .texOffs(367, 99).addBox(-5F, 2.7F, 2.7F, 10F, 2F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(124, 92).addBox(-6.7F, -1.7F, -4.3F, 5F, 3F, 3F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(88, 105).addBox(-6F, 1F, -4.45F, 3F, 2F, 2F, new CubeDeformation(0F, 0F, -0.15F))
                .texOffs(141, 92).addBox(1.7F, -1.7F, -4.3F, 5F, 3F, 3F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(99, 105).addBox(3F, 1F, -4.45F, 3F, 2F, 2F, new CubeDeformation(0F, 0F, -0.15F))
                .texOffs(241, 128).addBox(-3F, 1.7F, -4.825F, 6F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.275F))
                .texOffs(259, 124).addBox(-4.3F, 1.2F, -4.75F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F))
                .texOffs(385, 138).addBox(-3.8F, 1.7F, -5.3F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.3F))
                .texOffs(266, 124).addBox(2.3F, 1.2F, -4.75F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.05F))
                .texOffs(390, 138).addBox(2.8F, 1.7F, -5.3F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.3F)),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_tuft_r = p_pelt.addOrReplaceChild("tuft_r", CubeListBuilder.create()
                .texOffs(80, 56).addBox(-1.7F, -0.8F, -2.8F, 3F, 3F, 6F, new CubeDeformation(-0.3F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-6F, -0.4F, 0.6F, 0F, 0F, 0.384F));
        PartDefinition p_paw_r = p_pelt.addOrReplaceChild("paw_r", CubeListBuilder.create()
                .texOffs(55, 99).addBox(-1.5F, -0.1F, -1.15F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(110, 105).addBox(-1.5F, 2.05F, -1.275F, 3F, 2F, 2F, new CubeDeformation(-0.15F, -0.25F, -0.225F))
                .texOffs(45, 132).addBox(-1.5F, 3.45F, -1.35F, 3F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-4.1F, 2.6F, -3.7F, -0.0524F, 0F, -0.2094F));
        PartDefinition p_tuft_l = p_pelt.addOrReplaceChild("tuft_l", CubeListBuilder.create()
                .texOffs(99, 56).addBox(-1.3F, -0.8F, -2.8F, 3F, 3F, 6F, new CubeDeformation(-0.3F, 0F, -0.4F)),
                PartPose.offsetAndRotation(6F, -0.4F, 0.6F, 0F, 0F, -0.384F));
        PartDefinition p_paw_l = p_pelt.addOrReplaceChild("paw_l", CubeListBuilder.create()
                .texOffs(66, 99).addBox(-1.5F, -0.1F, -1.15F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(121, 105).addBox(-1.5F, 2.05F, -1.275F, 3F, 2F, 2F, new CubeDeformation(-0.15F, -0.25F, -0.225F))
                .texOffs(54, 132).addBox(-1.5F, 3.45F, -1.35F, 3F, 1F, 1F, new CubeDeformation(-0.35F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(4.1F, 2.6F, -3.7F, -0.0524F, 0F, 0.2094F));
        PartDefinition p_beast = p_pelt.addOrReplaceChild("beast", CubeListBuilder.create()
                .texOffs(104, 45).addBox(-2.5F, -2.7F, -3F, 5F, 4F, 6F, new CubeDeformation(0F, -0.1F, -0.4F))
                .texOffs(287, 75).addBox(-3F, -1.35F, -1.6F, 6F, 3F, 4F, new CubeDeformation(-0.1F, -0.15F, -0.2F))
                .texOffs(462, 92).addBox(-1.5F, -1.2F, -5.2F, 3F, 2F, 3F, new CubeDeformation(-0.1F, 0F, -0.2F))
                .texOffs(368, 132).addBox(-1F, -1.55F, -5.5F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.1F))
                .texOffs(44, 120).addBox(-1.5F, 0.525F, -4.8F, 3F, 1F, 2F, new CubeDeformation(-0.3F, -0.175F, 0F)),
                PartPose.offsetAndRotation(-5.6F, -2.2F, -0.4F, 0.1745F, 0.3142F, -0.1396F));
        PartDefinition p_beast_ear_r = p_beast.addOrReplaceChild("beast_ear_r", CubeListBuilder.create()
                .texOffs(273, 124).addBox(-1F, -1.6F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(-1.7F, -2.4F, 0.9F, -0.1745F, 0F, -0.2793F));
        PartDefinition p_beast_ear_l = p_beast.addOrReplaceChild("beast_ear_l", CubeListBuilder.create()
                .texOffs(280, 124).addBox(-1F, -1.6F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.1F, -0.05F)),
                PartPose.offsetAndRotation(1.7F, -2.4F, 0.9F, -0.1745F, 0F, 0.2793F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(180, 66).addBox(-5F, 0F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, -5.4F, 3.6F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(203, 66).addBox(-5F, 0.1F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.17F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(243, 75).addBox(-5F, 0.2F, -0.15F, 10F, 6F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_fauld3 = p_belly.addOrReplaceChild("fauld3", CubeListBuilder.create()
                .texOffs(399, 56).addBox(-5F, -4.05F, -3F, 10F, 2F, 6F, new CubeDeformation(-0.45F, -0.15F, -0.2F))
                .texOffs(93, 66).addBox(-4.5F, -2.55F, -3F, 9F, 2F, 6F, new CubeDeformation(0F, -0.15F, -0.08F))
                .texOffs(237, 45).addBox(-5F, -1.05F, -3.5F, 10F, 2F, 7F, new CubeDeformation(-0.35F, -0.15F, -0.46F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(261, 32).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.15F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(203, 45).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(0, 56).addBox(-2.5F, 1.5F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.25F, -0.1F, -0.25F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(445, 66).addBox(-2F, -1.15F, -2.45F, 4F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, -0.35F))
                .texOffs(469, 99).addBox(-2F, -0.25F, -3.9F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.21F, 0F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_wraps_r = p_shin_r.addOrReplaceChild("wraps_r", CubeListBuilder.create()
                .texOffs(21, 92).addBox(-2.5F, 2F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(42, 92).addBox(-2.5F, 3.6F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_greave2_r = p_shin_r.addOrReplaceChild("greave2_r", CubeListBuilder.create()
                .texOffs(218, 92).addBox(-2F, 0.3F, -2.875F, 4F, 5F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.125F))
                .texOffs(346, 75).addBox(-2.5F, -1.7F, -3F, 5F, 3F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_greave3_r = p_shin_r.addOrReplaceChild("greave3_r", CubeListBuilder.create()
                .texOffs(127, 45).addBox(-2.5F, 0.4F, -3.325F, 5F, 5F, 5F, new CubeDeformation(-0.05F, -0.4F, -0.475F))
                .texOffs(365, 75).addBox(-2.5F, -1.8F, -3.05F, 5F, 3F, 4F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(175, 115).addBox(-0.5F, -1.4F, -4.4F, 1F, 2F, 2F, new CubeDeformation(-0.05F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(278, 32).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(0.15F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(220, 45).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(0F, 0.04F, 0F))
                .texOffs(21, 56).addBox(-2.5F, 1.5F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.25F, -0.1F, -0.25F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(464, 66).addBox(-2F, -1.15F, -2.45F, 4F, 3F, 5F, new CubeDeformation(-0.05F, -0.35F, -0.35F))
                .texOffs(482, 99).addBox(-2F, -0.25F, -3.9F, 4F, 2F, 2F, new CubeDeformation(-0.15F, -0.21F, 0F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_wraps_l = p_shin_l.addOrReplaceChild("wraps_l", CubeListBuilder.create()
                .texOffs(63, 92).addBox(-2.5F, 2F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(84, 92).addBox(-2.5F, 3.6F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_greave2_l = p_shin_l.addOrReplaceChild("greave2_l", CubeListBuilder.create()
                .texOffs(229, 92).addBox(-2F, 0.3F, -2.875F, 4F, 5F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.125F))
                .texOffs(384, 75).addBox(-2.5F, -1.7F, -3F, 5F, 3F, 4F, new CubeDeformation(-0.3F, -0.3F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_greave3_l = p_shin_l.addOrReplaceChild("greave3_l", CubeListBuilder.create()
                .texOffs(148, 45).addBox(-2.5F, 0.4F, -3.325F, 5F, 5F, 5F, new CubeDeformation(-0.05F, -0.4F, -0.475F))
                .texOffs(403, 75).addBox(-2.5F, -1.8F, -3.05F, 5F, 3F, 4F, new CubeDeformation(-0.15F, -0.1F, -0.15F))
                .texOffs(182, 115).addBox(-0.5F, -1.4F, -4.4F, 1F, 2F, 2F, new CubeDeformation(-0.05F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(15, 84).addBox(-2.5F, -0.3F, -0.5F, 5F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.14F))
                .texOffs(235, 84).addBox(-4.275F, -0.6F, -0.5F, 2F, 6F, 1F, new CubeDeformation(-0.275F, -0.4F, -0.2F))
                .texOffs(242, 84).addBox(2.275F, -0.6F, -0.5F, 2F, 6F, 1F, new CubeDeformation(-0.275F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(188, 92).addBox(-3F, -0.1F, -0.5F, 6F, 5F, 1F, new CubeDeformation(-0.45F, -0.1F, -0.13F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(28, 84).addBox(-2.5F, -0.3F, -0.5F, 5F, 6F, 1F, new CubeDeformation(0F, -0.3F, -0.14F))
                .texOffs(249, 84).addBox(-4.275F, -0.6F, -0.5F, 2F, 6F, 1F, new CubeDeformation(-0.275F, -0.4F, -0.2F))
                .texOffs(256, 84).addBox(2.275F, -0.6F, -0.5F, 2F, 6F, 1F, new CubeDeformation(-0.275F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(203, 92).addBox(-3F, -0.1F, -0.5F, 6F, 5F, 1F, new CubeDeformation(-0.45F, -0.1F, -0.13F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(263, 84).addBox(-0.5F, -0.5F, -3F, 1F, 5F, 2F, new CubeDeformation(0F, -0.1F, -0.1F))
                .texOffs(129, 75).addBox(-0.5F, -0.8F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.04F, -0.4F, -0.05F))
                .texOffs(270, 84).addBox(-0.5F, -0.5F, 1F, 1F, 5F, 2F, new CubeDeformation(0F, -0.1F, -0.1F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(277, 84).addBox(-0.5F, -0.5F, -3F, 1F, 5F, 2F, new CubeDeformation(0F, -0.1F, -0.1F))
                .texOffs(136, 75).addBox(-0.5F, -0.8F, -1F, 1F, 6F, 2F, new CubeDeformation(-0.04F, -0.4F, -0.05F))
                .texOffs(284, 84).addBox(-0.5F, -0.5F, 1F, 1F, 5F, 2F, new CubeDeformation(0F, -0.1F, -0.1F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_torn_belt = p_hips.addOrReplaceChild("torn_belt", CubeListBuilder.create()
                .texOffs(124, 66).addBox(-4.5F, -2.9F, -3F, 9F, 2F, 6F, new CubeDeformation(0F, -0.3F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_buckle = p_hips.addOrReplaceChild("buckle", CubeListBuilder.create()
                .texOffs(475, 92).addBox(-1F, -0.275F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.3303F, -0.275F, -0.3832F))
                .texOffs(441, 115).addBox(-2F, -0.275F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.3832F, -0.287F, -0.3303F))
                .texOffs(270, 110).addBox(-0.5F, 0.075F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0599F, -0.275F, -0.4375F))
                .texOffs(63, 132).addBox(-1.5F, 0.075F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4375F, -0.287F, -0.0599F))
                .texOffs(395, 138).addBox(-0.5F, 0.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.05F, -0.3F, -0.05F)),
                PartPose.offsetAndRotation(0F, -0.7F, -3.1F, 1.5708F, 0F, 0F));
        PartDefinition p_buckle_o = p_buckle.addOrReplaceChild("buckle_o", CubeListBuilder.create()
                .texOffs(488, 92).addBox(-1F, -0.275F, -2F, 2F, 1F, 4F, new CubeDeformation(-0.3303F, -0.299F, -0.3832F))
                .texOffs(454, 115).addBox(-2F, -0.275F, -1F, 4F, 1F, 2F, new CubeDeformation(-0.3832F, -0.311F, -0.3303F))
                .texOffs(279, 110).addBox(-0.5F, 0.075F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0599F, -0.299F, -0.4375F))
                .texOffs(72, 132).addBox(-1.5F, 0.075F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4375F, -0.311F, -0.0599F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_tooth_r = p_hips.addOrReplaceChild("tooth_r", CubeListBuilder.create()
                .texOffs(95, 128).addBox(-0.5F, -0.35F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.16F, -0.35F, -0.2F))
                .texOffs(100, 128).addBox(-0.5F, 0.7F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.5F, -0.32F)),
                PartPose.offsetAndRotation(-3.4F, 0.4F, -3.1F, 0F, 0F, 0.1047F));
        PartDefinition p_tooth_l = p_hips.addOrReplaceChild("tooth_l", CubeListBuilder.create()
                .texOffs(105, 128).addBox(-0.5F, -0.35F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.16F, -0.35F, -0.2F))
                .texOffs(110, 128).addBox(-0.5F, 0.7F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.5F, -0.32F)),
                PartPose.offsetAndRotation(3.2F, 0.4F, -3.1F, 0F, 0F, -0.1396F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
