package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Ritters unter den kleineren Herrschern (2.0): das Gerüst der Herrscher, dazu drei Rüstungsklassen, Gesichter, Haar, Bärte und Kronen zur Auswahl (LordTraits), Langschwert (sword) und Wappenschild (shield).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class KnightGeometry {
    public static final int TEXTURE_WIDTH = 512;
    public static final int TEXTURE_HEIGHT = 256;

    private KnightGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(467, 42).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.08F, 0.02F, -0.08F))
                .texOffs(66, 42).addBox(-4.5F, -1.8F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.35F, -0.4F, -0.25F))
                .texOffs(144, 91).addBox(-1.5F, -2.25F, -3.475F, 3F, 3F, 1F, new CubeDeformation(-0.3F, -0.45F, -0.125F))
                .texOffs(117, 109).addBox(-1F, -1.25F, -3.9F, 2F, 1F, 1F, new CubeDeformation(-0.45F, -0.05F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(124, 18).addBox(-4F, -5.2F, -2.5F, 8F, 6F, 5F, new CubeDeformation(-0.3F, -0.4F, -0.4F))
                .texOffs(151, 18).addBox(-4F, -5.15F, -2.5F, 8F, 6F, 5F, new CubeDeformation(-0.05F, -0.25F, -0.15F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(480, 0).addBox(-4F, -7F, -2.5F, 8F, 7F, 5F, new CubeDeformation(0.02F, 0.02F, -0.28F))
                .texOffs(452, 78).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.1F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(311, 78).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.15F, -0.1F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_face_m1 = p_head.addOrReplaceChild("face_m1", CubeListBuilder.create()
                .texOffs(9, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(472, 101).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(342, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(349, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m1_r = p_face_m1.addOrReplaceChild("face_m1_r", CubeListBuilder.create()
                .texOffs(395, 105).addBox(-1.5F, -0.5225F, -0.55F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.2525F, -0.25F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_m1_l = p_face_m1.addOrReplaceChild("face_m1_l", CubeListBuilder.create()
                .texOffs(404, 105).addBox(-1.5F, -0.5225F, -0.55F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.2525F, -0.25F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m3 = p_head.addOrReplaceChild("face_m3", CubeListBuilder.create()
                .texOffs(42, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(45, 101).addBox(-1F, -4.4F, -4.225F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.075F))
                .texOffs(356, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(363, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m3_r = p_face_m3.addOrReplaceChild("face_m3_r", CubeListBuilder.create()
                .texOffs(413, 105).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_m3_l = p_face_m3.addOrReplaceChild("face_m3_l", CubeListBuilder.create()
                .texOffs(422, 105).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_m5 = p_head.addOrReplaceChild("face_m5", CubeListBuilder.create()
                .texOffs(75, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(370, 91).addBox(-0.5F, -4.9F, -4.825F, 1F, 2F, 2F, new CubeDeformation(-0.08F, -0.3F, -0.475F))
                .texOffs(334, 109).addBox(-0.5F, -3.5F, -4.225F, 1F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.035F))
                .texOffs(377, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(384, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m5_r = p_face_m5.addOrReplaceChild("face_m5_r", CubeListBuilder.create()
                .texOffs(431, 105).addBox(-1.5F, -0.5375F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.0875F, -0.125F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_m5_l = p_face_m5.addOrReplaceChild("face_m5_l", CubeListBuilder.create()
                .texOffs(440, 105).addBox(-1.5F, -0.5375F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.0875F, -0.125F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m6 = p_head.addOrReplaceChild("face_m6", CubeListBuilder.create()
                .texOffs(108, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(477, 101).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(391, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(398, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m6_r = p_face_m6.addOrReplaceChild("face_m6_r", CubeListBuilder.create()
                .texOffs(449, 105).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0524F));
        PartDefinition p_face_m6_l = p_face_m6.addOrReplaceChild("face_m6_l", CubeListBuilder.create()
                .texOffs(458, 105).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0524F));
        PartDefinition p_face_m8 = p_head.addOrReplaceChild("face_m8", CubeListBuilder.create()
                .texOffs(141, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(482, 101).addBox(-0.5F, -4.35F, -4.125F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.45F, -0.175F))
                .texOffs(405, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(412, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m8_r = p_face_m8.addOrReplaceChild("face_m8_r", CubeListBuilder.create()
                .texOffs(467, 105).addBox(-1.5F, -0.521F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.269F, -0.275F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m8_l = p_face_m8.addOrReplaceChild("face_m8_l", CubeListBuilder.create()
                .texOffs(476, 105).addBox(-1.5F, -0.521F, -0.525F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.269F, -0.275F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_f1 = p_head.addOrReplaceChild("face_f1", CubeListBuilder.create()
                .texOffs(174, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(487, 101).addBox(-0.5F, -4.35F, -4.125F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.45F, -0.175F))
                .texOffs(419, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(426, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f2 = p_head.addOrReplaceChild("face_f2", CubeListBuilder.create()
                .texOffs(207, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(492, 101).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(433, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(440, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f2_r = p_face_f2.addOrReplaceChild("face_f2_r", CubeListBuilder.create()
                .texOffs(485, 105).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_f2_l = p_face_f2.addOrReplaceChild("face_f2_l", CubeListBuilder.create()
                .texOffs(494, 105).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_f3 = p_head.addOrReplaceChild("face_f3", CubeListBuilder.create()
                .texOffs(240, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(497, 101).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(447, 91).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(454, 91).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f3_r = p_face_f3.addOrReplaceChild("face_f3_r", CubeListBuilder.create()
                .texOffs(503, 105).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0524F));
        PartDefinition p_face_f3_l = p_face_f3.addOrReplaceChild("face_f3_l", CubeListBuilder.create()
                .texOffs(0, 109).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0524F));
        PartDefinition p_hair_short = p_head.addOrReplaceChild("hair_short", CubeListBuilder.create()
                .texOffs(339, 52).addBox(-3.5F, -7.7F, 2.225F, 7F, 6F, 2F, new CubeDeformation(0F, -0.3F, -0.475F))
                .texOffs(455, 31).addBox(-3.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(249, 85).addBox(-3.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F))
                .texOffs(470, 31).addBox(2.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(258, 85).addBox(2.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_short_top = p_hair_short.addOrReplaceChild("hair_short_top", CubeListBuilder.create()
                .texOffs(97, 42).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(0, 78).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(52, 101).addBox(-3.55F, -7.7F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.15F))
                .texOffs(59, 101).addBox(-1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F))
                .texOffs(66, 101).addBox(-0.55F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.11F))
                .texOffs(73, 101).addBox(1.05F, -7.95F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.11F))
                .texOffs(80, 101).addBox(2.15F, -8.1F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.36F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_bald = p_head.addOrReplaceChild("hair_bald", CubeListBuilder.create()
                .texOffs(115, 78).addBox(-3.5F, -4.7F, 2.25F, 7F, 4F, 2F, new CubeDeformation(0F, -0.1F, -0.45F))
                .texOffs(380, 70).addBox(-3.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(267, 85).addBox(-3.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F))
                .texOffs(389, 70).addBox(2.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(276, 85).addBox(2.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bald_l = p_hair_bald.addOrReplaceChild("bald_l", CubeListBuilder.create()
                .texOffs(337, 96).addBox(-1.5F, -0.2F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.2F, 0F, -0.05F))
                .texOffs(87, 101).addBox(-1F, 1.325F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.325F, -0.176F)),
                PartPose.offsetAndRotation(1.6F, -1.2F, 3.3F, 0.1745F, 0F, -0.1047F));
        PartDefinition p_bald_r = p_hair_bald.addOrReplaceChild("bald_r", CubeListBuilder.create()
                .texOffs(153, 91).addBox(-1.5F, -0.58F, -0.5F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.38F, -0.05F))
                .texOffs(94, 101).addBox(-1F, 1.635F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.235F, -0.176F)),
                PartPose.offsetAndRotation(-1.6F, -1.2F, 3.3F, 0.1745F, 0F, 0.1047F));
        PartDefinition p_hair_long = p_head.addOrReplaceChild("hair_long", CubeListBuilder.create()
                .texOffs(113, 31).addBox(-4F, -7.6F, 2.2F, 8F, 7F, 2F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(454, 0).addBox(-3.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(470, 70).addBox(-3.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F))
                .texOffs(467, 0).addBox(2.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(477, 70).addBox(2.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_long_top = p_hair_long.addOrReplaceChild("hair_long_top", CubeListBuilder.create()
                .texOffs(128, 42).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(23, 78).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(101, 101).addBox(-3.65F, -7.95F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.21F, -0.15F))
                .texOffs(124, 109).addBox(-2.15F, -7.75F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.07F))
                .texOffs(131, 109).addBox(0.35F, -7.75F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.01F, -0.11F))
                .texOffs(108, 101).addBox(1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_long_lock_r = p_hair_long.addOrReplaceChild("long_lock_r", CubeListBuilder.create()
                .texOffs(453, 85).addBox(-0.5F, -0.54F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.34F, -0.05F))
                .texOffs(14, 96).addBox(-0.5F, 2.53F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.33F, -0.176F)),
                PartPose.offsetAndRotation(-3.4F, -2.8F, -2.4F, 0F, 0F, 0.0698F));
        PartDefinition p_long_lock_l = p_hair_long.addOrReplaceChild("long_lock_l", CubeListBuilder.create()
                .texOffs(458, 85).addBox(-0.5F, -0.66F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.46F, -0.05F))
                .texOffs(19, 96).addBox(-0.5F, 2.22F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.42F, -0.176F)),
                PartPose.offsetAndRotation(3.4F, -2.8F, -2.4F, 0F, 0F, -0.0698F));
        PartDefinition p_long1 = p_hair_long.addOrReplaceChild("long1", CubeListBuilder.create()
                .texOffs(398, 70).addBox(-3.7F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, -0.25F))
                .texOffs(407, 70).addBox(-1.85F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.16F, -0.25F))
                .texOffs(416, 70).addBox(-0.05F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.12F, -0.25F))
                .texOffs(425, 70).addBox(1.75F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -0.9F, 3.1F, 0.1047F, 0F, 0F));
        PartDefinition p_long2 = p_long1.addOrReplaceChild("long2", CubeListBuilder.create()
                .texOffs(335, 78).addBox(-3.6F, -0.5F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(434, 70).addBox(-1.85F, -0.4F, -0.74F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.4F))
                .texOffs(344, 78).addBox(-0.1F, -0.2F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(285, 85).addBox(1.45F, -0.2F, -0.74F, 2F, 3F, 2F, new CubeDeformation(-0.25F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 4F, 0.1F, 0.0349F, 0F, 0F));
        PartDefinition p_hair_tail = p_head.addOrReplaceChild("hair_tail", CubeListBuilder.create()
                .texOffs(358, 52).addBox(-3.5F, -7.6F, 2.2F, 7F, 6F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(246, 18).addBox(-3.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F))
                .texOffs(261, 18).addBox(2.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_tail_top = p_hair_tail.addOrReplaceChild("hair_tail_top", CubeListBuilder.create()
                .texOffs(159, 42).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(46, 78).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(138, 109).addBox(-3.65F, -7.8F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(145, 109).addBox(-1.95F, -7.9F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.16F, -0.11F))
                .texOffs(152, 109).addBox(-0.25F, -7.9F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(159, 109).addBox(1.55F, -7.8F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tail1 = p_hair_tail.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(162, 91).addBox(-1F, -1.05F, -0.85F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.35F, -0.15F))
                .texOffs(325, 70).addBox(-1.5F, 0.15F, -0.75F, 3F, 5F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, -3.4F, 3.7F, 0.384F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(294, 85).addBox(-1F, -0.25F, -0.875F, 2F, 3F, 2F, new CubeDeformation(0F, -0.15F, -0.325F))
                .texOffs(461, 91).addBox(-1F, 1.9F, -0.425F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.5F, -0.025F)),
                PartPose.offsetAndRotation(0F, 4.6F, 0.2F, -0.1047F, 0F, 0F));
        PartDefinition p_hair_curls = p_head.addOrReplaceChild("hair_curls", CubeListBuilder.create()
                .texOffs(134, 31).addBox(-4F, -8F, 2.25F, 8F, 7F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(0, 18).addBox(-3.975F, -7.95F, -2.6F, 1F, 6F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.2F))
                .texOffs(15, 18).addBox(2.975F, -7.95F, -2.6F, 1F, 6F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_curls_top = p_hair_curls.addOrReplaceChild("hair_curls_top", CubeListBuilder.create()
                .texOffs(190, 42).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(69, 78).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(115, 101).addBox(-3.75F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(122, 101).addBox(-2.15F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.07F))
                .texOffs(129, 101).addBox(-0.65F, -7.9F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(136, 101).addBox(0.95F, -8.1F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.07F))
                .texOffs(143, 101).addBox(1.95F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_curl0 = p_hair_curls.addOrReplaceChild("curl0", CubeListBuilder.create()
                .texOffs(171, 91).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.24F)),
                PartPose.offsetAndRotation(-3.7F, -2.8F, -2F, 0F, 0F, 0.6632F));
        PartDefinition p_curl1 = p_hair_curls.addOrReplaceChild("curl1", CubeListBuilder.create()
                .texOffs(73, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.16F)),
                PartPose.offsetAndRotation(-3.7F, -1.4F, -1F, 0.3491F, 0F, 0.9076F));
        PartDefinition p_curl2 = p_hair_curls.addOrReplaceChild("curl2", CubeListBuilder.create()
                .texOffs(84, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(-3.7F, -2.2F, 0.8F, 0.6981F, 0F, 1.1519F));
        PartDefinition p_curl3 = p_hair_curls.addOrReplaceChild("curl3", CubeListBuilder.create()
                .texOffs(95, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(-3.7F, -0.4F, 0.4F, 1.0472F, 0F, 1.3963F));
        PartDefinition p_curl4 = p_hair_curls.addOrReplaceChild("curl4", CubeListBuilder.create()
                .texOffs(106, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.08F)),
                PartPose.offsetAndRotation(-3.7F, -1.2F, 2.4F, 1.3963F, 0F, 1.6406F));
        PartDefinition p_curl5 = p_hair_curls.addOrReplaceChild("curl5", CubeListBuilder.create()
                .texOffs(180, 91).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, 1.8F, 1.7453F, 0F, 1.885F));
        PartDefinition p_curl6 = p_hair_curls.addOrReplaceChild("curl6", CubeListBuilder.create()
                .texOffs(189, 91).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.24F)),
                PartPose.offsetAndRotation(3.7F, -2.8F, -2F, 0F, 0F, 0.6632F));
        PartDefinition p_curl7 = p_hair_curls.addOrReplaceChild("curl7", CubeListBuilder.create()
                .texOffs(117, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.16F)),
                PartPose.offsetAndRotation(3.7F, -1.4F, -1F, 0.3491F, 0F, 0.9076F));
        PartDefinition p_curl8 = p_hair_curls.addOrReplaceChild("curl8", CubeListBuilder.create()
                .texOffs(128, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(3.7F, -2.2F, 0.8F, 0.6981F, 0F, 1.1519F));
        PartDefinition p_curl9 = p_hair_curls.addOrReplaceChild("curl9", CubeListBuilder.create()
                .texOffs(139, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(3.7F, -0.4F, 0.4F, 1.0472F, 0F, 1.3963F));
        PartDefinition p_curl10 = p_hair_curls.addOrReplaceChild("curl10", CubeListBuilder.create()
                .texOffs(150, 85).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.08F)),
                PartPose.offsetAndRotation(3.7F, -1.2F, 2.4F, 1.3963F, 0F, 1.6406F));
        PartDefinition p_curl11 = p_hair_curls.addOrReplaceChild("curl11", CubeListBuilder.create()
                .texOffs(198, 91).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, 1.8F, 1.7453F, 0F, 1.885F));
        PartDefinition p_curls1 = p_hair_curls.addOrReplaceChild("curls1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, -1.4F, 3.3F, 0.1047F, 0F, 0F));
        PartDefinition p_curl12 = p_curls1.addOrReplaceChild("curl12", CubeListBuilder.create()
                .texOffs(161, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(-2.8F, 0.4F, 0.1F, 0F, 0F, 0.5236F));
        PartDefinition p_curl13 = p_curls1.addOrReplaceChild("curl13", CubeListBuilder.create()
                .texOffs(172, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.15F)),
                PartPose.offsetAndRotation(-1F, 0.9F, 0.1F, 0F, 0F, 0.8203F));
        PartDefinition p_curl14 = p_curls1.addOrReplaceChild("curl14", CubeListBuilder.create()
                .texOffs(183, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0.9F, 0.7F, 0.1F, 0F, 0F, 1.117F));
        PartDefinition p_curl15 = p_curls1.addOrReplaceChild("curl15", CubeListBuilder.create()
                .texOffs(194, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(2.7F, 0.4F, 0.1F, 0F, 0F, 1.4137F));
        PartDefinition p_curl16 = p_curls1.addOrReplaceChild("curl16", CubeListBuilder.create()
                .texOffs(205, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(-2F, 2.4F, 0.1F, 0F, 0F, 1.7104F));
        PartDefinition p_curl17 = p_curls1.addOrReplaceChild("curl17", CubeListBuilder.create()
                .texOffs(216, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, 2.9F, 0.1F, 0F, 0F, 2.0071F));
        PartDefinition p_curl18 = p_curls1.addOrReplaceChild("curl18", CubeListBuilder.create()
                .texOffs(227, 85).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(1.9F, 2.4F, 0.1F, 0F, 0F, 2.3038F));
        PartDefinition p_hair_bun = p_head.addOrReplaceChild("hair_bun", CubeListBuilder.create()
                .texOffs(171, 52).addBox(-4F, -8F, 2.15F, 8F, 6F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.35F))
                .texOffs(276, 18).addBox(-3.925F, -7.95F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.075F, -0.45F, 0F))
                .texOffs(291, 18).addBox(2.925F, -7.95F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.075F, -0.45F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_bun_top = p_hair_bun.addOrReplaceChild("hair_bun_top", CubeListBuilder.create()
                .texOffs(221, 42).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(92, 78).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(150, 101).addBox(-3.65F, -8.05F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.15F))
                .texOffs(166, 109).addBox(-2.35F, -7.85F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.15F, -0.07F))
                .texOffs(173, 109).addBox(0.55F, -7.85F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.11F, -0.11F))
                .texOffs(157, 101).addBox(1.75F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bun = p_hair_bun.addOrReplaceChild("bun", CubeListBuilder.create()
                .texOffs(265, 70).addBox(-2F, -2F, -0.85F, 4F, 4F, 3F, new CubeDeformation(-0.3F, -0.4F, -0.25F))
                .texOffs(324, 78).addBox(-1.5F, -2F, -0.4F, 3F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.1F))
                .texOffs(34, 85).addBox(-2F, -1.5F, -0.4F, 4F, 3F, 2F, new CubeDeformation(0F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, -4.6F, 4.2F, -0.2443F, 0F, 0F));
        PartDefinition p_bun_pin = p_bun.addOrReplaceChild("bun_pin", CubeListBuilder.create()
                .texOffs(309, 105).addBox(-3.5F, -0.5F, 0.18F, 7F, 1F, 1F, new CubeDeformation(-0.3F, -0.32F, -0.32F))
                .texOffs(339, 109).addBox(2.85F, -0.5F, 0.18F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.12F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.6632F));
        PartDefinition p_bun_lock_r = p_hair_bun.addOrReplaceChild("bun_lock_r", CubeListBuilder.create()
                .texOffs(463, 85).addBox(-0.5F, -0.42F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.22F, -0.15F))
                .texOffs(24, 96).addBox(-0.5F, 2.84F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.276F, -0.24F, -0.248F)),
                PartPose.offsetAndRotation(-3.45F, -3.6F, -2.6F, -0.0698F, 0F, 0.0524F));
        PartDefinition p_bun_lock_l = p_hair_bun.addOrReplaceChild("bun_lock_l", CubeListBuilder.create()
                .texOffs(468, 85).addBox(-0.5F, -0.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(29, 96).addBox(-0.5F, 2.375F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.276F, -0.375F, -0.248F)),
                PartPose.offsetAndRotation(3.45F, -3.6F, -2.6F, -0.0698F, 0F, -0.0524F));
        PartDefinition p_beard_full = p_head.addOrReplaceChild("beard_full", CubeListBuilder.create()
                .texOffs(145, 61).addBox(-4.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(468, 91).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(156, 61).addBox(2.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(475, 91).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(25, 91).addBox(-3F, -1.425F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.075F, -0.225F))
                .texOffs(9, 109).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(59, 91).addBox(-2F, -0.25F, -4F, 4F, 2F, 2F, new CubeDeformation(-0.1F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_full_mr = p_beard_full.addOrReplaceChild("beard_full_mr", CubeListBuilder.create()
                .texOffs(18, 109).addBox(-2.311F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(344, 109).addBox(-2.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.3491F));
        PartDefinition p_beard_full_ml = p_beard_full.addOrReplaceChild("beard_full_ml", CubeListBuilder.create()
                .texOffs(27, 109).addBox(-0.689F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(349, 109).addBox(1.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.3491F));
        PartDefinition p_beard_long = p_head.addOrReplaceChild("beard_long", CubeListBuilder.create()
                .texOffs(336, 70).addBox(-4.075F, -3.6F, -3.735F, 2F, 4F, 3F, new CubeDeformation(-0.425F, 0.04F, -0.265F))
                .texOffs(482, 91).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(347, 70).addBox(2.075F, -3.6F, -3.735F, 2F, 4F, 3F, new CubeDeformation(-0.425F, 0.04F, -0.265F))
                .texOffs(489, 91).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(42, 91).addBox(-3F, -1.475F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.125F, -0.225F))
                .texOffs(36, 109).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_long_mr = p_beard_long.addOrReplaceChild("beard_long_mr", CubeListBuilder.create()
                .texOffs(45, 109).addBox(-2.455F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.295F, -0.17F, -0.075F))
                .texOffs(180, 109).addBox(-3.43F, -0.38F, -0.6F, 2F, 1F, 1F, new CubeDeformation(-0.43F, -0.17F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.4189F));
        PartDefinition p_beard_long_ml = p_beard_long.addOrReplaceChild("beard_long_ml", CubeListBuilder.create()
                .texOffs(54, 109).addBox(-0.545F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.295F, -0.17F, -0.075F))
                .texOffs(187, 109).addBox(1.43F, -0.38F, -0.6F, 2F, 1F, 1F, new CubeDeformation(-0.43F, -0.17F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.4189F));
        PartDefinition p_beard_long1 = p_beard_long.addOrReplaceChild("beard_long1", CubeListBuilder.create()
                .texOffs(471, 78).addBox(-3F, -0.5F, -1.05F, 6F, 3F, 2F, new CubeDeformation(-0.4F, -0.3F, -0.15F))
                .texOffs(72, 91).addBox(-2F, 1.75F, -1.075F, 4F, 2F, 2F, new CubeDeformation(-0.3F, -0.15F, -0.225F)),
                PartPose.offsetAndRotation(0F, 0F, -3.1F, -0.1047F, 0F, 0F));
        PartDefinition p_beard_long2 = p_beard_long1.addOrReplaceChild("beard_long2", CubeListBuilder.create()
                .texOffs(346, 96).addBox(-1F, -0.15F, -1.075F, 2F, 1F, 2F, new CubeDeformation(-0.05F, -0.15F, -0.325F))
                .texOffs(111, 91).addBox(-1.5F, 0.4F, -1.075F, 3F, 2F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.375F))
                .texOffs(164, 101).addBox(-1F, 1.65F, -0.55F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.1F)),
                PartPose.offsetAndRotation(0F, 3.4F, 0F, 0.0524F, 0F, 0F));
        PartDefinition p_beard_goat = p_head.addOrReplaceChild("beard_goat", CubeListBuilder.create()
                .texOffs(171, 101).addBox(-1F, -1.45F, -4F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.15F, -0.1F))
                .texOffs(178, 101).addBox(-1F, -0.2F, -4.075F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.125F))
                .texOffs(354, 109).addBox(-0.5F, 1.15F, -4.175F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.05F, -0.185F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_goat_mr = p_beard_goat.addOrReplaceChild("beard_goat_mr", CubeListBuilder.create()
                .texOffs(194, 109).addBox(-1.631F, -0.5F, -0.625F, 2F, 1F, 1F, new CubeDeformation(-0.119F, -0.302F, -0.075F))
                .texOffs(359, 109).addBox(-2.201F, -0.428F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.101F, -0.302F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.1396F));
        PartDefinition p_beard_goat_ml = p_beard_goat.addOrReplaceChild("beard_goat_ml", CubeListBuilder.create()
                .texOffs(201, 109).addBox(-0.369F, -0.5F, -0.625F, 2F, 1F, 1F, new CubeDeformation(-0.119F, -0.302F, -0.075F))
                .texOffs(364, 109).addBox(1.201F, -0.428F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.101F, -0.302F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.1396F));
        PartDefinition p_beard_stache = p_head.addOrReplaceChild("beard_stache", CubeListBuilder.create()
                .texOffs(369, 109).addBox(-0.5F, -1.25F, -4.025F, 1F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.175F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_stache_mr = p_beard_stache.addOrReplaceChild("beard_stache_mr", CubeListBuilder.create()
                .texOffs(63, 109).addBox(-2.475F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(-0.2F, -2.4F, -3.55F, 0F, 0F, -0.2094F));
        PartDefinition p_beard_stache_mr2 = p_beard_stache_mr.addOrReplaceChild("beard_stache_mr2", CubeListBuilder.create()
                .texOffs(208, 109).addBox(-1.675F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(-2.1F, 0.05F, -0.15F, 0F, 0F, 0.6632F));
        PartDefinition p_beard_stache_mr3 = p_beard_stache_mr2.addOrReplaceChild("beard_stache_mr3", CubeListBuilder.create()
                .texOffs(374, 109).addBox(-0.9F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(-1.4F, 0F, 0F, 0F, 0F, 0.9076F));
        PartDefinition p_beard_stache_ml = p_beard_stache.addOrReplaceChild("beard_stache_ml", CubeListBuilder.create()
                .texOffs(72, 109).addBox(-0.525F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(0.2F, -2.4F, -3.55F, 0F, 0F, 0.2094F));
        PartDefinition p_beard_stache_ml2 = p_beard_stache_ml.addOrReplaceChild("beard_stache_ml2", CubeListBuilder.create()
                .texOffs(215, 109).addBox(-0.325F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(2.1F, 0.05F, -0.15F, 0F, 0F, -0.6632F));
        PartDefinition p_beard_stache_ml3 = p_beard_stache_ml2.addOrReplaceChild("beard_stache_ml3", CubeListBuilder.create()
                .texOffs(379, 109).addBox(-0.1F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(1.4F, 0F, 0F, 0F, 0F, -0.9076F));
        PartDefinition p_crown_barony = p_head.addOrReplaceChild("crown_barony", CubeListBuilder.create()
                .texOffs(145, 105).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(166, 105).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(491, 52).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(0, 61).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(185, 101).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(384, 109).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(389, 109).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(394, 109).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(399, 109).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(404, 109).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(409, 109).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(414, 109).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(419, 109).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(424, 109).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(429, 109).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(434, 109).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(439, 109).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(444, 109).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(449, 109).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(454, 109).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(459, 109).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(464, 109).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(469, 109).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(474, 109).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(479, 109).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(484, 109).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(489, 109).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F))
                .texOffs(494, 109).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(499, 109).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(504, 109).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_crown_county = p_head.addOrReplaceChild("crown_county", CubeListBuilder.create()
                .texOffs(187, 105).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(208, 105).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(17, 61).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(34, 61).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(192, 101).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(0, 112).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cc0 = p_crown_county.addOrReplaceChild("cc0", CubeListBuilder.create()
                .texOffs(5, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(10, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(15, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(20, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(25, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-3.99F, -0.3F, -3.99F));
        PartDefinition p_cc1 = p_crown_county.addOrReplaceChild("cc1", CubeListBuilder.create()
                .texOffs(30, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(35, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(40, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(45, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(50, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-1.995F, -0.3F, -3.99F));
        PartDefinition p_cc2 = p_crown_county.addOrReplaceChild("cc2", CubeListBuilder.create()
                .texOffs(55, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(60, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(65, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(70, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(75, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(0F, -0.3F, -3.99F));
        PartDefinition p_cc3 = p_crown_county.addOrReplaceChild("cc3", CubeListBuilder.create()
                .texOffs(80, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(85, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(90, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(95, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(100, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(1.995F, -0.3F, -3.99F));
        PartDefinition p_cc4 = p_crown_county.addOrReplaceChild("cc4", CubeListBuilder.create()
                .texOffs(105, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(110, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(115, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(120, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(125, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(3.99F, -0.3F, -3.99F));
        PartDefinition p_cc5 = p_crown_county.addOrReplaceChild("cc5", CubeListBuilder.create()
                .texOffs(130, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(135, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(140, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(145, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(150, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc6 = p_crown_county.addOrReplaceChild("cc6", CubeListBuilder.create()
                .texOffs(155, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(160, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(165, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(170, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(175, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(0F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc7 = p_crown_county.addOrReplaceChild("cc7", CubeListBuilder.create()
                .texOffs(180, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(185, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(190, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(195, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(200, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc8 = p_crown_county.addOrReplaceChild("cc8", CubeListBuilder.create()
                .texOffs(205, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(210, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(215, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(220, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(225, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc9 = p_crown_county.addOrReplaceChild("cc9", CubeListBuilder.create()
                .texOffs(230, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(235, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(240, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(245, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(250, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, -1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_cc10 = p_crown_county.addOrReplaceChild("cc10", CubeListBuilder.create()
                .texOffs(255, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(260, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(265, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(270, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(275, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc11 = p_crown_county.addOrReplaceChild("cc11", CubeListBuilder.create()
                .texOffs(280, 112).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(285, 112).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(290, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(295, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(300, 112).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_march = p_head.addOrReplaceChild("crown_march", CubeListBuilder.create()
                .texOffs(229, 105).addBox(-4.5F, -0.5F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(250, 105).addBox(-4.5F, -0.5F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(51, 61).addBox(-4.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(68, 61).addBox(3.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(199, 101).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(305, 112).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(310, 112).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(315, 112).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(320, 112).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(325, 112).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(330, 112).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(335, 112).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(340, 112).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(345, 112).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(350, 112).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(355, 112).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(360, 112).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(365, 112).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(370, 112).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(375, 112).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(380, 112).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F))
                .texOffs(385, 112).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(390, 112).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(395, 112).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cm0 = p_crown_march.addOrReplaceChild("cm0", CubeListBuilder.create()
                .texOffs(400, 112).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(222, 109).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(405, 112).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(410, 112).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(-3.99F, -0.4F, -3.99F));
        PartDefinition p_cm2 = p_crown_march.addOrReplaceChild("cm2", CubeListBuilder.create()
                .texOffs(415, 112).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(229, 109).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(420, 112).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(425, 112).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(0F, -0.4F, -3.99F));
        PartDefinition p_cm4 = p_crown_march.addOrReplaceChild("cm4", CubeListBuilder.create()
                .texOffs(430, 112).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(236, 109).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(435, 112).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(440, 112).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(3.99F, -0.4F, -3.99F));
        PartDefinition p_cm6 = p_crown_march.addOrReplaceChild("cm6", CubeListBuilder.create()
                .texOffs(445, 112).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(243, 109).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(450, 112).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(455, 112).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.4F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cm8 = p_crown_march.addOrReplaceChild("cm8", CubeListBuilder.create()
                .texOffs(460, 112).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(250, 109).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(465, 112).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(470, 112).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cm10 = p_crown_march.addOrReplaceChild("cm10", CubeListBuilder.create()
                .texOffs(475, 112).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(257, 109).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(480, 112).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(485, 112).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_principality = p_head.addOrReplaceChild("crown_principality", CubeListBuilder.create()
                .texOffs(186, 96).addBox(-4.5F, -1.025F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(207, 96).addBox(-4.5F, -1.025F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(353, 31).addBox(-4.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(370, 31).addBox(3.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(206, 101).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.31F))
                .texOffs(490, 112).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(306, 18).addBox(-4F, -2.25F, -4F, 8F, 2F, 8F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(235, 61).addBox(-3F, -3F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(280, 70).addBox(-0.5F, -3.7F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.18F, -0.2F, 0F))
                .texOffs(264, 109).addBox(-1F, -4.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.0536F, -0.0136F))
                .texOffs(502, 101).addBox(-0.5F, -5F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0536F, -0.38F, -0.0536F))
                .texOffs(213, 101).addBox(-0.5F, -4.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.0136F, -0.0136F, -0.38F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cp0 = p_crown_principality.addOrReplaceChild("cp0", CubeListBuilder.create()
                .texOffs(495, 112).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(220, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(500, 112).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(505, 112).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(-3.99F, -0.5F, -3.99F));
        PartDefinition p_cp1 = p_crown_principality.addOrReplaceChild("cp1", CubeListBuilder.create()
                .texOffs(0, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(227, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(5, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(10, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(0F, -0.5F, -3.99F));
        PartDefinition p_cp2 = p_crown_principality.addOrReplaceChild("cp2", CubeListBuilder.create()
                .texOffs(15, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(234, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(20, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(25, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(3.99F, -0.5F, -3.99F));
        PartDefinition p_cp3 = p_crown_principality.addOrReplaceChild("cp3", CubeListBuilder.create()
                .texOffs(30, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(241, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(35, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(40, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp4 = p_crown_principality.addOrReplaceChild("cp4", CubeListBuilder.create()
                .texOffs(45, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(248, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(50, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(55, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp5 = p_crown_principality.addOrReplaceChild("cp5", CubeListBuilder.create()
                .texOffs(60, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(255, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(65, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(70, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp6 = p_crown_principality.addOrReplaceChild("cp6", CubeListBuilder.create()
                .texOffs(75, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(262, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(80, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(85, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cp7 = p_crown_principality.addOrReplaceChild("cp7", CubeListBuilder.create()
                .texOffs(90, 115).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(269, 101).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(95, 115).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(100, 115).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_duchy = p_head.addOrReplaceChild("crown_duchy", CubeListBuilder.create()
                .texOffs(483, 85).addBox(-5F, -1.1F, -4.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(0, 91).addBox(-5F, -1.1F, 2.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(239, 31).addBox(-4.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(258, 31).addBox(2.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(60, 18).addBox(-4F, -3F, -4F, 8F, 3F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.3F))
                .texOffs(54, 52).addBox(-3F, -3.95F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, -0.45F, -0.2F))
                .texOffs(271, 109).addBox(-1F, -4.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.068F, -0.068F))
                .texOffs(507, 101).addBox(-0.5F, -5.4F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.028F, -0.4F, -0.028F))
                .texOffs(276, 101).addBox(-0.5F, -4.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.068F, -0.028F, -0.4F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cd0 = p_crown_duchy.addOrReplaceChild("cd0", CubeListBuilder.create()
                .texOffs(0, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(283, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(105, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(110, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(-3.99F, -0.8F, -3.99F));
        PartDefinition p_cd1 = p_crown_duchy.addOrReplaceChild("cd1", CubeListBuilder.create()
                .texOffs(5, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(290, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(115, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(120, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F))
                .texOffs(125, 115).addBox(-0.5F, -2.05F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.375F)),
                PartPose.offset(0F, -0.8F, -3.99F));
        PartDefinition p_cd2 = p_crown_duchy.addOrReplaceChild("cd2", CubeListBuilder.create()
                .texOffs(10, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(297, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(130, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(135, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(3.99F, -0.8F, -3.99F));
        PartDefinition p_cd3 = p_crown_duchy.addOrReplaceChild("cd3", CubeListBuilder.create()
                .texOffs(15, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(304, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(140, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(145, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd4 = p_crown_duchy.addOrReplaceChild("cd4", CubeListBuilder.create()
                .texOffs(20, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(311, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(150, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(155, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd5 = p_crown_duchy.addOrReplaceChild("cd5", CubeListBuilder.create()
                .texOffs(25, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(318, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(160, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(165, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd6 = p_crown_duchy.addOrReplaceChild("cd6", CubeListBuilder.create()
                .texOffs(30, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(325, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(170, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(175, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cd7 = p_crown_duchy.addOrReplaceChild("cd7", CubeListBuilder.create()
                .texOffs(35, 105).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(332, 101).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(180, 115).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(185, 115).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_cd_arch0 = p_crown_duchy.addOrReplaceChild("cd_arch0", CubeListBuilder.create()
                .texOffs(295, 70).addBox(-0.5F, -4.2F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cd_arch1 = p_crown_duchy.addOrReplaceChild("cd_arch1", CubeListBuilder.create()
                .texOffs(310, 70).addBox(-0.5F, -4.19F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.19F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_kingdom = p_head.addOrReplaceChild("crown_kingdom", CubeListBuilder.create()
                .texOffs(228, 96).addBox(-4.5F, -1.25F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(249, 96).addBox(-4.5F, -1.25F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(387, 31).addBox(-4.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(404, 31).addBox(3.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(94, 96).addBox(-4.5F, -1.725F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(117, 96).addBox(-4.5F, -1.725F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(377, 52).addBox(-4.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(396, 52).addBox(2.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(140, 96).addBox(-4.5F, 0.125F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(163, 96).addBox(-4.5F, 0.125F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(415, 52).addBox(-4.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(434, 52).addBox(2.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(339, 101).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(190, 115).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(195, 115).addBox(-4.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(200, 115).addBox(3.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(38, 31).addBox(-3.5F, -2.8F, -3.5F, 7F, 2F, 7F)
                .texOffs(207, 91).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.4384F, -0.4384F))
                .texOffs(216, 91).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.3984F, -0.22F, -0.3984F))
                .texOffs(225, 91).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4384F, -0.3984F, -0.22F))
                .texOffs(205, 115).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.1976F, -0.1576F))
                .texOffs(210, 115).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1976F, -0.08F, -0.1976F))
                .texOffs(215, 115).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1576F, -0.1576F, -0.08F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_ck0 = p_crown_kingdom.addOrReplaceChild("ck0", CubeListBuilder.create()
                .texOffs(220, 115).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(346, 101).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(225, 115).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(230, 115).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(-3.99F, -1.1F, -3.99F));
        PartDefinition p_ck1 = p_crown_kingdom.addOrReplaceChild("ck1", CubeListBuilder.create()
                .texOffs(40, 105).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(353, 101).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(278, 109).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(235, 115).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(240, 115).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offset(0F, -1.1F, -3.99F));
        PartDefinition p_ck2 = p_crown_kingdom.addOrReplaceChild("ck2", CubeListBuilder.create()
                .texOffs(245, 115).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(360, 101).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(250, 115).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(255, 115).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(3.99F, -1.1F, -3.99F));
        PartDefinition p_ck3 = p_crown_kingdom.addOrReplaceChild("ck3", CubeListBuilder.create()
                .texOffs(260, 115).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(367, 101).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(265, 115).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(270, 115).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck4 = p_crown_kingdom.addOrReplaceChild("ck4", CubeListBuilder.create()
                .texOffs(45, 105).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(374, 101).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(285, 109).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(275, 115).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(280, 115).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(0F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck5 = p_crown_kingdom.addOrReplaceChild("ck5", CubeListBuilder.create()
                .texOffs(285, 115).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(381, 101).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(290, 115).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(295, 115).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck6 = p_crown_kingdom.addOrReplaceChild("ck6", CubeListBuilder.create()
                .texOffs(50, 105).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(388, 101).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(292, 109).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(300, 115).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(305, 115).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck7 = p_crown_kingdom.addOrReplaceChild("ck7", CubeListBuilder.create()
                .texOffs(55, 105).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(395, 101).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(299, 109).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(310, 115).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(315, 115).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_ck_arch0a = p_crown_kingdom.addOrReplaceChild("ck_arch0a", CubeListBuilder.create()
                .texOffs(234, 91).addBox(-0.5F, -0.575F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0a2 = p_ck_arch0a.addOrReplaceChild("ck_arch0a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0a1 = p_ck_arch0a.addOrReplaceChild("ck_arch0a1", CubeListBuilder.create()
                .texOffs(243, 91).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch0b = p_crown_kingdom.addOrReplaceChild("ck_arch0b", CubeListBuilder.create()
                .texOffs(252, 91).addBox(-0.5F, -0.575F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0b2 = p_ck_arch0b.addOrReplaceChild("ck_arch0b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0b1 = p_ck_arch0b.addOrReplaceChild("ck_arch0b1", CubeListBuilder.create()
                .texOffs(261, 91).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1a = p_crown_kingdom.addOrReplaceChild("ck_arch1a", CubeListBuilder.create()
                .texOffs(270, 91).addBox(-0.5F, -0.565F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1a2 = p_ck_arch1a.addOrReplaceChild("ck_arch1a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1a1 = p_ck_arch1a.addOrReplaceChild("ck_arch1a1", CubeListBuilder.create()
                .texOffs(279, 91).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1b = p_crown_kingdom.addOrReplaceChild("ck_arch1b", CubeListBuilder.create()
                .texOffs(288, 91).addBox(-0.5F, -0.565F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1b2 = p_ck_arch1b.addOrReplaceChild("ck_arch1b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1b1 = p_ck_arch1b.addOrReplaceChild("ck_arch1b1", CubeListBuilder.create()
                .texOffs(297, 91).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_helm = p_head.addOrReplaceChild("helm", CubeListBuilder.create()
                .texOffs(93, 18).addBox(-4F, -8.45F, -3.15F, 8F, 4F, 7F, new CubeDeformation(-0.18F, -0.25F, -0.05F))
                .texOffs(260, 61).addBox(-3F, -9F, -2.65F, 6F, 1F, 6F, new CubeDeformation(0F, -0.1F, -0.35F))
                .texOffs(488, 78).addBox(-2F, -9.55F, -1.6F, 4F, 1F, 4F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(420, 0).addBox(-3.93F, -5.25F, -3F, 1F, 6F, 7F, new CubeDeformation(-0.07F, -0.41F, -0.4F))
                .texOffs(484, 70).addBox(-3.475F, -4.9F, -4.125F, 1F, 5F, 2F, new CubeDeformation(-0.075F, 0F, -0.375F))
                .texOffs(437, 0).addBox(2.93F, -5.25F, -3F, 1F, 6F, 7F, new CubeDeformation(-0.07F, -0.41F, -0.4F))
                .texOffs(491, 70).addBox(2.475F, -4.9F, -4.125F, 1F, 5F, 2F, new CubeDeformation(-0.075F, 0F, -0.375F))
                .texOffs(392, 61).addBox(-4F, -5.1F, 2.9F, 8F, 6F, 1F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(326, 105).addBox(-3.5F, -6F, -3.9F, 7F, 1F, 1F, new CubeDeformation(0F, 0F, -0.1F))
                .texOffs(60, 105).addBox(-0.5F, -5.4F, -4.475F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, -0.025F))
                .texOffs(339, 18).addBox(-4F, -0.15F, -3.65F, 8F, 2F, 8F, new CubeDeformation(-0.05F, -0.25F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plume1 = p_helm.addOrReplaceChild("plume1", CubeListBuilder.create()
                .texOffs(348, 85).addBox(-0.5F, -2.35F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.05F, -0.45F, -0.3F)),
                PartPose.offsetAndRotation(0F, -9.1F, 1.2F, -0.2793F, 0F, 0F));
        PartDefinition p_plume2_0 = p_plume1.addOrReplaceChild("plume2_0", CubeListBuilder.create()
                .texOffs(353, 78).addBox(-1F, -3.4F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.4F, -0.3F))
                .texOffs(65, 105).addBox(-0.5F, -4.4F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.4F, -0.024F)),
                PartPose.offsetAndRotation(-0.12F, -1.7F, 0.1F, -0.0349F, 0F, 0F));
        PartDefinition p_plume2_1 = p_plume1.addOrReplaceChild("plume2_1", CubeListBuilder.create()
                .texOffs(443, 70).addBox(-1F, -4.35F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.2F))
                .texOffs(496, 91).addBox(-0.5F, -5.42F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.12F, -0.22F, -0.456F)),
                PartPose.offsetAndRotation(0.12F, -1.54F, 0.22F, -0.4189F, 0F, 0F));
        PartDefinition p_plume2_2 = p_plume1.addOrReplaceChild("plume2_2", CubeListBuilder.create()
                .texOffs(452, 70).addBox(-1F, -4.575F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.45F, -0.225F, -0.15F))
                .texOffs(503, 91).addBox(-0.5F, -5.93F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.12F, -0.13F, -0.422F)),
                PartPose.offsetAndRotation(-0.12F, -1.38F, 0.34F, -0.8378F, 0F, 0F));
        PartDefinition p_plume2_3 = p_plume1.addOrReplaceChild("plume2_3", CubeListBuilder.create()
                .texOffs(461, 70).addBox(-1F, -4.5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.45F, -0.3F, -0.2F))
                .texOffs(0, 96).addBox(-0.5F, -5.76F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.12F, -0.16F, -0.456F)),
                PartPose.offsetAndRotation(0.12F, -1.22F, 0.46F, -1.2915F, 0F, 0F));
        PartDefinition p_plume2_4 = p_plume1.addOrReplaceChild("plume2_4", CubeListBuilder.create()
                .texOffs(362, 78).addBox(-1F, -3.55F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.25F, -0.3F))
                .texOffs(70, 105).addBox(-0.5F, -4.74F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.34F, -0.024F)),
                PartPose.offsetAndRotation(-0.12F, -1.06F, 0.58F, -1.7453F, 0F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(178, 18).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(426, 18).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.28F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(95, 70).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.3F))
                .texOffs(134, 78).addBox(-2F, -0.15F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.15F, -0.25F, -0.15F))
                .texOffs(0, 85).addBox(-2F, -0.7F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, 0F, -0.05F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_sword = p_weapon_r.addOrReplaceChild("sword", CubeListBuilder.create()
                .texOffs(494, 18).addBox(-0.5F, -2.6F, -0.5F, 1F, 9F, 1F, new CubeDeformation(-0.132F, 0F, -0.132F))
                .texOffs(407, 78).addBox(-0.5F, -2.6F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.0597F, -0.4F, -0.0597F))
                .texOffs(355, 96).addBox(-1F, 1.7F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.376F, -0.3F, -0.376F))
                .texOffs(473, 85).addBox(-0.5F, 2.05F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.0872F, -0.45F, -0.0872F))
                .texOffs(364, 96).addBox(-1F, 5.35F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.424F, -0.35F, -0.424F))
                .texOffs(373, 96).addBox(-1F, -3.4F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.45F, -0.05F, 0F))
                .texOffs(7, 96).addBox(-0.5F, -4.85F, -1F, 1F, 2F, 2F, new CubeDeformation(-0.18F, -0.45F, -0.28F))
                .texOffs(371, 78).addBox(-0.5F, -6.56F, -1.5F, 1F, 3F, 3F, new CubeDeformation(-0.445F, -0.3F, -0.32F))
                .texOffs(355, 85).addBox(-0.5F, -6.56F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.35F, -0.34F, -0.174F))
                .texOffs(34, 96).addBox(-0.5F, -6.56F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.31F, -0.3F, -0.3F))
                .texOffs(380, 78).addBox(-0.5F, -8.88F, -1.5F, 1F, 3F, 3F, new CubeDeformation(-0.405F, -0.3F, -0.3667F))
                .texOffs(362, 85).addBox(-0.5F, -8.88F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3533F, -0.34F, -0.2067F))
                .texOffs(39, 96).addBox(-0.5F, -8.88F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3133F, -0.26F, -0.3F))
                .texOffs(389, 78).addBox(-0.5F, -11.2F, -1.5F, 1F, 3F, 3F, new CubeDeformation(-0.445F, -0.3F, -0.4133F))
                .texOffs(369, 85).addBox(-0.5F, -11.2F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3567F, -0.34F, -0.2393F))
                .texOffs(44, 96).addBox(-0.5F, -11.2F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3167F, -0.3F, -0.3F))
                .texOffs(398, 78).addBox(-0.5F, -13.52F, -1.5F, 1F, 3F, 3F, new CubeDeformation(-0.405F, -0.3F, -0.46F))
                .texOffs(376, 85).addBox(-0.5F, -13.52F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.36F, -0.34F, -0.272F))
                .texOffs(49, 96).addBox(-0.5F, -13.52F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.32F, -0.26F, -0.3F))
                .texOffs(383, 85).addBox(-0.5F, -15.84F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.445F, -0.3F, -0.0067F))
                .texOffs(390, 85).addBox(-0.5F, -15.84F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3633F, -0.34F, -0.3047F))
                .texOffs(54, 96).addBox(-0.5F, -15.84F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3233F, -0.3F, -0.3F))
                .texOffs(397, 85).addBox(-0.5F, -18.16F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.405F, -0.3F, -0.0533F))
                .texOffs(404, 85).addBox(-0.5F, -18.16F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3667F, -0.34F, -0.3373F))
                .texOffs(59, 96).addBox(-0.5F, -18.16F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3267F, -0.26F, -0.3F))
                .texOffs(411, 85).addBox(-0.5F, -20.48F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.445F, -0.3F, -0.1F))
                .texOffs(418, 85).addBox(-0.5F, -20.48F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.37F, -0.34F, -0.37F))
                .texOffs(64, 96).addBox(-0.5F, -20.48F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.33F, -0.3F, -0.3F))
                .texOffs(425, 85).addBox(-0.5F, -22.8F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.405F, -0.3F, -0.1467F))
                .texOffs(432, 85).addBox(-0.5F, -22.8F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3733F, -0.34F, -0.4027F))
                .texOffs(69, 96).addBox(-0.5F, -22.8F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3544F, -0.26F, -0.2611F))
                .texOffs(439, 85).addBox(-0.5F, -25.12F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.445F, -0.3F, -0.1933F))
                .texOffs(446, 85).addBox(-0.5F, -25.12F, -1F, 1F, 3F, 2F, new CubeDeformation(-0.3767F, -0.34F, -0.4353F))
                .texOffs(74, 96).addBox(-0.5F, -25.12F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.3622F, -0.3F, -0.2741F))
                .texOffs(79, 96).addBox(-0.5F, -27.44F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.405F, -0.3F, -0.06F))
                .texOffs(84, 96).addBox(-0.5F, -27.44F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.38F, -0.34F, -0.192F))
                .texOffs(89, 96).addBox(-0.5F, -27.44F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.37F, -0.3F, -0.3768F))
                .texOffs(320, 115).addBox(-0.5F, -27.975F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.45F, -0.125F, -0.28F))
                .texOffs(325, 115).addBox(-0.5F, -28.6F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.46F, -0.2F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_sword_o = p_sword.addOrReplaceChild("sword_o", CubeListBuilder.create()
                .texOffs(499, 18).addBox(-0.5F, -2.6F, -0.5F, 1F, 9F, 1F, new CubeDeformation(-0.132F, -0.012F, -0.132F))
                .texOffs(412, 78).addBox(-0.5F, -2.6F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.0597F, -0.412F, -0.0597F))
                .texOffs(382, 96).addBox(-1F, 1.7F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.376F, -0.312F, -0.376F))
                .texOffs(478, 85).addBox(-0.5F, 2.05F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.0872F, -0.462F, -0.0872F))
                .texOffs(391, 96).addBox(-1F, 5.35F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.424F, -0.362F, -0.424F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_sword_w217 = p_sword.addOrReplaceChild("sword_w217", CubeListBuilder.create()
                .texOffs(400, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, -1.9F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_w218 = p_sword.addOrReplaceChild("sword_w218", CubeListBuilder.create()
                .texOffs(409, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, -1.3F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_w219 = p_sword.addOrReplaceChild("sword_w219", CubeListBuilder.create()
                .texOffs(418, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, -0.7F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_w220 = p_sword.addOrReplaceChild("sword_w220", CubeListBuilder.create()
                .texOffs(427, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, -0.1F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_w221 = p_sword.addOrReplaceChild("sword_w221", CubeListBuilder.create()
                .texOffs(436, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, 0.5F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_w222 = p_sword.addOrReplaceChild("sword_w222", CubeListBuilder.create()
                .texOffs(445, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, 1.1F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_w223 = p_sword.addOrReplaceChild("sword_w223", CubeListBuilder.create()
                .texOffs(454, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4368F, -0.2768F, -0.4368F)),
                PartPose.offsetAndRotation(0F, 1.7F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_w224 = p_sword.addOrReplaceChild("sword_w224", CubeListBuilder.create()
                .texOffs(463, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.2768F, -0.472F)),
                PartPose.offsetAndRotation(0F, 2.81F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_w225 = p_sword.addOrReplaceChild("sword_w225", CubeListBuilder.create()
                .texOffs(472, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.2768F, -0.472F)),
                PartPose.offsetAndRotation(0F, 3.43F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_w226 = p_sword.addOrReplaceChild("sword_w226", CubeListBuilder.create()
                .texOffs(481, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.2768F, -0.472F)),
                PartPose.offsetAndRotation(0F, 4.05F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_sword_w227 = p_sword.addOrReplaceChild("sword_w227", CubeListBuilder.create()
                .texOffs(490, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.2768F, -0.472F)),
                PartPose.offsetAndRotation(0F, 4.67F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_sword_w228 = p_sword.addOrReplaceChild("sword_w228", CubeListBuilder.create()
                .texOffs(499, 96).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.2768F, -0.472F)),
                PartPose.offsetAndRotation(0F, 5.29F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_pommel = p_sword.addOrReplaceChild("pommel", CubeListBuilder.create()
                .texOffs(303, 85).addBox(-0.5F, -1F, -1.5F, 1F, 2F, 3F, new CubeDeformation(-0.0714F, -0.48F, -0.4653F))
                .texOffs(0, 101).addBox(-1.5F, -1F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.4653F, -0.492F, -0.0714F))
                .texOffs(75, 105).addBox(-0.5F, -1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.004F, -0.34F, -0.004F)),
                PartPose.offsetAndRotation(0F, 7F, 0F, 0F, 0F, 1.5708F));
        PartDefinition p_pommel_o = p_pommel.addOrReplaceChild("pommel_o", CubeListBuilder.create()
                .texOffs(306, 91).addBox(-0.5F, -0.5F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.0714F, -0.004F, -0.4653F))
                .texOffs(81, 109).addBox(-1.5F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4653F, -0.016F, -0.0714F))
                .texOffs(80, 105).addBox(-0.5F, -1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.004F, -0.352F, -0.004F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_quillon_a = p_sword.addOrReplaceChild("quillon_a", CubeListBuilder.create()
                .texOffs(402, 101).addBox(-0.5F, -0.5F, -1.85F, 1F, 1F, 2F, new CubeDeformation(-0.14F, -0.16F, -0.15F)),
                PartPose.offsetAndRotation(0F, -2.9F, -0.9F, -0.1571F, 0F, 0F));
        PartDefinition p_quillon2_a = p_quillon_a.addOrReplaceChild("quillon2_a", CubeListBuilder.create()
                .texOffs(409, 101).addBox(-0.5F, -0.5F, -1.75F, 1F, 1F, 2F, new CubeDeformation(-0.21F, -0.22F, -0.25F))
                .texOffs(330, 115).addBox(-0.5F, -0.5F, -2.2F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.08F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -1.6F, -0.2269F, 0F, 0F));
        PartDefinition p_quillon_b = p_sword.addOrReplaceChild("quillon_b", CubeListBuilder.create()
                .texOffs(416, 101).addBox(-0.5F, -0.5F, -0.15F, 1F, 1F, 2F, new CubeDeformation(-0.14F, -0.16F, -0.15F)),
                PartPose.offsetAndRotation(0F, -2.9F, 0.9F, 0.1571F, 0F, 0F));
        PartDefinition p_quillon2_b = p_quillon_b.addOrReplaceChild("quillon2_b", CubeListBuilder.create()
                .texOffs(423, 101).addBox(-0.5F, -0.5F, -0.25F, 1F, 1F, 2F, new CubeDeformation(-0.21F, -0.22F, -0.25F))
                .texOffs(335, 115).addBox(-0.5F, -0.5F, 1.2F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.08F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0F, 1.6F, 0.2269F, 0F, 0F));
        PartDefinition p_vamb1_r = p_forearm_r.addOrReplaceChild("vamb1_r", CubeListBuilder.create()
                .texOffs(85, 61).addBox(-2F, 0.75F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.05F, -0.05F, -0.05F))
                .texOffs(411, 61).addBox(-2F, -1.2F, -2.35F, 4F, 2F, 5F, new CubeDeformation(-0.05F, -0.1F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_vamb2_r = p_forearm_r.addOrReplaceChild("vamb2_r", CubeListBuilder.create()
                .texOffs(155, 31).addBox(-2.5F, 0.85F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.45F, -0.05F, -0.45F))
                .texOffs(308, 61).addBox(-2.5F, -1.1F, -2.25F, 5F, 2F, 5F, new CubeDeformation(-0.35F, 0F, -0.25F))
                .texOffs(312, 85).addBox(-2.725F, -1F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, 0F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_vamb3_r = p_forearm_r.addOrReplaceChild("vamb3_r", CubeListBuilder.create()
                .texOffs(176, 31).addBox(-2.5F, 0.65F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(329, 61).addBox(-2.5F, 3.5F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(192, 52).addBox(-2.5F, -1.65F, -2.25F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.45F, -0.15F))
                .texOffs(358, 70).addBox(-2.9F, -1.55F, -1.8F, 1F, 3F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(195, 18).addBox(-2F, -1.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(443, 18).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.28F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(112, 70).addBox(-2F, 0F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.3F))
                .texOffs(151, 78).addBox(-2F, -0.15F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.15F, -0.25F, -0.15F))
                .texOffs(17, 85).addBox(-2F, -0.7F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, 0F, -0.05F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_shield = p_weapon_l.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(384, 105).addBox(-2F, -0.5F, -0.5F, 4F, 1F, 1F, new CubeDeformation(0F, -0.16F, -0.16F))
                .texOffs(321, 85).addBox(-2.5F, -1F, -2.7F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.4F, 0F))
                .texOffs(330, 85).addBox(1.5F, -1F, -2.7F, 1F, 2F, 3F, new CubeDeformation(-0.2F, -0.4F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shield_c = p_shield.addOrReplaceChild("shield_c", CubeListBuilder.create()
                .texOffs(485, 31).addBox(-3F, -6.7F, -0.675F, 6F, 8F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.275F))
                .texOffs(270, 96).addBox(-3F, 0.95F, -0.675F, 6F, 2F, 1F, new CubeDeformation(-0.4F, -0.25F, -0.275F))
                .texOffs(285, 96).addBox(-3F, 2.35F, -0.675F, 6F, 2F, 1F, new CubeDeformation(-0.4F, -0.35F, -0.275F))
                .texOffs(300, 96).addBox(-3F, 3.55F, -0.675F, 6F, 2F, 1F, new CubeDeformation(-0.4F, -0.45F, -0.275F))
                .texOffs(340, 115).addBox(-3F, 4.73F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.31F, -0.18F))
                .texOffs(345, 115).addBox(2F, 4.73F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.4F, -0.31F, -0.18F))
                .texOffs(358, 105).addBox(-2.5F, 5.1F, -0.675F, 5F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.275F))
                .texOffs(85, 105).addBox(-3.02F, 4.76F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.17F))
                .texOffs(306, 109).addBox(-2.91F, 5.73F, -0.71F, 2F, 1F, 1F, new CubeDeformation(-0.49F, -0.31F, -0.18F))
                .texOffs(90, 105).addBox(2.02F, 4.76F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.17F))
                .texOffs(313, 109).addBox(0.91F, 5.73F, -0.71F, 2F, 1F, 1F, new CubeDeformation(-0.49F, -0.31F, -0.18F))
                .texOffs(90, 109).addBox(-1.5F, 6.05F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.1F, -0.05F, -0.275F))
                .texOffs(95, 105).addBox(-2.02F, 5.71F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.35F, -0.17F))
                .texOffs(320, 109).addBox(-1.71F, 6.63F, -0.71F, 2F, 1F, 1F, new CubeDeformation(-0.29F, -0.31F, -0.18F))
                .texOffs(100, 105).addBox(1.02F, 5.71F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.35F, -0.17F))
                .texOffs(327, 109).addBox(-0.29F, 6.63F, -0.71F, 2F, 1F, 1F, new CubeDeformation(-0.29F, -0.31F, -0.18F))
                .texOffs(343, 105).addBox(-3F, -7.26F, -0.71F, 6F, 1F, 1F, new CubeDeformation(-0.35F, -0.28F, -0.16F)),
                PartPose.offset(0F, 0F, -2.8F));
        PartDefinition p_shield_r = p_shield_c.addOrReplaceChild("shield_r", CubeListBuilder.create()
                .texOffs(13, 42).addBox(-2.7F, -6.7F, -0.675F, 3F, 8F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.275F))
                .texOffs(504, 18).addBox(-3.02F, -7.23F, -0.71F, 1F, 9F, 1F, new CubeDeformation(-0.3F, -0.21F, -0.17F))
                .texOffs(350, 115).addBox(-2.74F, 0.83F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.36F, -0.31F, -0.18F))
                .texOffs(9, 101).addBox(-2.55F, 0.95F, -0.675F, 3F, 2F, 1F, new CubeDeformation(-0.45F, -0.25F, -0.275F))
                .texOffs(105, 105).addBox(-2.72F, 1.11F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.09F, -0.17F))
                .texOffs(355, 115).addBox(-2.29F, 2.33F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.21F, -0.31F, -0.18F))
                .texOffs(430, 101).addBox(-1.75F, 2.35F, -0.675F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.275F))
                .texOffs(110, 105).addBox(-2.12F, 2.51F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.19F, -0.17F))
                .texOffs(360, 115).addBox(-1.59F, 3.63F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.11F, -0.31F, -0.18F))
                .texOffs(115, 105).addBox(-0.85F, 3.55F, -0.675F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.45F, -0.275F))
                .texOffs(120, 105).addBox(-1.32F, 3.71F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.29F, -0.17F))
                .texOffs(365, 115).addBox(-0.84F, 4.73F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.31F, -0.18F))
                .texOffs(99, 109).addBox(-2.7F, -7.26F, -0.71F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.28F, -0.16F))
                .texOffs(370, 115).addBox(-2.275F, -6.4F, -0.96F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.28F, -0.34F))
                .texOffs(375, 115).addBox(-2.275F, -3.1F, -0.96F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.28F, -0.34F))
                .texOffs(380, 115).addBox(-2.275F, 0.1F, -0.96F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-2.6F, 0F, 0F, 0F, 0.2618F, 0F));
        PartDefinition p_shield_l = p_shield_c.addOrReplaceChild("shield_l", CubeListBuilder.create()
                .texOffs(22, 42).addBox(-0.3F, -6.7F, -0.675F, 3F, 8F, 1F, new CubeDeformation(-0.3F, -0.1F, -0.275F))
                .texOffs(0, 31).addBox(2.02F, -7.23F, -0.71F, 1F, 9F, 1F, new CubeDeformation(-0.3F, -0.21F, -0.17F))
                .texOffs(385, 115).addBox(1.74F, 0.83F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.36F, -0.31F, -0.18F))
                .texOffs(18, 101).addBox(-0.45F, 0.95F, -0.675F, 3F, 2F, 1F, new CubeDeformation(-0.45F, -0.25F, -0.275F))
                .texOffs(125, 105).addBox(1.72F, 1.11F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.09F, -0.17F))
                .texOffs(390, 115).addBox(1.29F, 2.33F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.21F, -0.31F, -0.18F))
                .texOffs(437, 101).addBox(-0.25F, 2.35F, -0.675F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.275F))
                .texOffs(130, 105).addBox(1.12F, 2.51F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.19F, -0.17F))
                .texOffs(395, 115).addBox(0.59F, 3.63F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.11F, -0.31F, -0.18F))
                .texOffs(135, 105).addBox(-0.15F, 3.55F, -0.675F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.45F, -0.275F))
                .texOffs(140, 105).addBox(0.32F, 3.71F, -0.71F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.29F, -0.17F))
                .texOffs(400, 115).addBox(-0.16F, 4.73F, -0.71F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.31F, -0.18F))
                .texOffs(108, 109).addBox(-0.3F, -7.26F, -0.71F, 3F, 1F, 1F, new CubeDeformation(-0.3F, -0.28F, -0.16F))
                .texOffs(405, 115).addBox(1.275F, -6.4F, -0.96F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.28F, -0.34F))
                .texOffs(410, 115).addBox(1.275F, -3.1F, -0.96F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.28F, -0.34F))
                .texOffs(415, 115).addBox(1.275F, 0.1F, -0.96F, 1F, 1F, 1F, new CubeDeformation(-0.275F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(2.6F, 0F, 0F, 0F, -0.2618F, 0F));
        PartDefinition p_vamb1_l = p_forearm_l.addOrReplaceChild("vamb1_l", CubeListBuilder.create()
                .texOffs(102, 61).addBox(-2F, 0.75F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.05F, -0.05F, -0.05F))
                .texOffs(430, 61).addBox(-2F, -1.2F, -2.35F, 4F, 2F, 5F, new CubeDeformation(-0.05F, -0.1F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_vamb2_l = p_forearm_l.addOrReplaceChild("vamb2_l", CubeListBuilder.create()
                .texOffs(197, 31).addBox(-2.5F, 0.85F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.45F, -0.05F, -0.45F))
                .texOffs(350, 61).addBox(-2.5F, -1.1F, -2.25F, 5F, 2F, 5F, new CubeDeformation(-0.35F, 0F, -0.25F))
                .texOffs(339, 85).addBox(1.725F, -1F, -1.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, 0F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_vamb3_l = p_forearm_l.addOrReplaceChild("vamb3_l", CubeListBuilder.create()
                .texOffs(218, 31).addBox(-2.5F, 0.65F, -2.5F, 5F, 4F, 5F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(371, 61).addBox(-2.5F, 3.5F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(213, 52).addBox(-2.5F, -1.65F, -2.25F, 5F, 3F, 5F, new CubeDeformation(-0.25F, -0.45F, -0.15F))
                .texOffs(369, 70).addBox(1.9F, -1.55F, -1.8F, 1F, 3F, 4F, new CubeDeformation(-0.1F, -0.05F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wrap_arm = p_arm_l.addOrReplaceChild("wrap_arm", CubeListBuilder.create()
                .texOffs(234, 52).addBox(-2.5F, 0.8F, -2.5F, 5F, 3F, 5F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_spaulder_r = p_shoulder_r.addOrReplaceChild("spaulder_r", CubeListBuilder.create()
                .texOffs(453, 52).addBox(-2.3F, -2.65F, -2.5F, 4F, 3F, 5F, new CubeDeformation(0F, -0.45F, -0.1F))
                .texOffs(449, 61).addBox(-2.95F, -0.4F, -2.5F, 4F, 2F, 5F, new CubeDeformation(-0.45F, -0.1F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cap_r = p_shoulder_r.addOrReplaceChild("cap_r", CubeListBuilder.create()
                .texOffs(129, 70).addBox(-2.675F, 1.1F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.325F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_pauld2_r = p_shoulder_r.addOrReplaceChild("pauld2_r", CubeListBuilder.create()
                .texOffs(67, 31).addBox(-2.8F, -3.05F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.1F, -0.35F, -0.2F))
                .texOffs(255, 52).addBox(-2.975F, -0.7F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.025F, -0.1F, -0.4F))
                .texOffs(146, 70).addBox(-2.75F, 0.85F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.05F, -0.15F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_pauld3_r = p_shoulder_r.addOrReplaceChild("pauld3_r", CubeListBuilder.create()
                .texOffs(372, 18).addBox(-3.4F, -3.3F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(79, 52).addBox(-3.65F, -0.95F, -3F, 5F, 2F, 6F, new CubeDeformation(-0.15F, -0.05F, 0F))
                .texOffs(276, 52).addBox(-3.4F, 0.7F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.2F, -0.1F, -0.3F))
                .texOffs(119, 61).addBox(1.625F, -5.25F, -2.5F, 1F, 3F, 5F, new CubeDeformation(-0.075F, -0.35F, 0F))
                .texOffs(27, 101).addBox(-1.65F, -2.2F, -3.875F, 3F, 2F, 1F, new CubeDeformation(-0.35F, 0F, -0.125F))
                .texOffs(444, 101).addBox(-1.15F, -2.2F, -4.325F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.45F, -0.275F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_spaulder_l = p_shoulder_l.addOrReplaceChild("spaulder_l", CubeListBuilder.create()
                .texOffs(472, 52).addBox(-1.7F, -2.65F, -2.5F, 4F, 3F, 5F, new CubeDeformation(0F, -0.45F, -0.1F))
                .texOffs(468, 61).addBox(-1.05F, -0.4F, -2.5F, 4F, 2F, 5F, new CubeDeformation(-0.45F, -0.1F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cap_l = p_shoulder_l.addOrReplaceChild("cap_l", CubeListBuilder.create()
                .texOffs(163, 70).addBox(-0.325F, 1.1F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.325F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_pauld2_l = p_shoulder_l.addOrReplaceChild("pauld2_l", CubeListBuilder.create()
                .texOffs(90, 31).addBox(-2.2F, -3.05F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.1F, -0.35F, -0.2F))
                .texOffs(297, 52).addBox(-1.025F, -0.7F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.025F, -0.1F, -0.4F))
                .texOffs(180, 70).addBox(-0.25F, 0.85F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.05F, -0.15F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_pauld3_l = p_shoulder_l.addOrReplaceChild("pauld3_l", CubeListBuilder.create()
                .texOffs(399, 18).addBox(-2.6F, -3.3F, -3.5F, 6F, 3F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(102, 52).addBox(-1.35F, -0.95F, -3F, 5F, 2F, 6F, new CubeDeformation(-0.15F, -0.05F, 0F))
                .texOffs(318, 52).addBox(-0.6F, 0.7F, -3F, 4F, 2F, 6F, new CubeDeformation(-0.2F, -0.1F, -0.3F))
                .texOffs(132, 61).addBox(-2.625F, -5.25F, -2.5F, 1F, 3F, 5F, new CubeDeformation(-0.075F, -0.35F, 0F))
                .texOffs(36, 101).addBox(-1.35F, -2.2F, -3.875F, 3F, 2F, 1F, new CubeDeformation(-0.35F, 0F, -0.125F))
                .texOffs(451, 101).addBox(-0.85F, -2.2F, -4.325F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.45F, -0.275F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_surcoat = p_chest.addOrReplaceChild("surcoat", CubeListBuilder.create()
                .texOffs(337, 0).addBox(-4.5F, -7.25F, -2.5F, 9F, 8F, 5F, new CubeDeformation(-0.25F, -0.45F, 0F))
                .texOffs(366, 0).addBox(-5F, -8.3F, -4.12F, 10F, 10F, 3F, new CubeDeformation(-1.42F))
                .texOffs(168, 78).addBox(-4.4F, -7.55F, -2.5F, 3F, 1F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(185, 78).addBox(1.4F, -7.55F, -2.5F, 3F, 1F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_breast2 = p_chest.addOrReplaceChild("breast2", CubeListBuilder.create()
                .texOffs(306, 0).addBox(-4.5F, -6.75F, -3.05F, 9F, 7F, 6F, new CubeDeformation(-0.07F, -0.02F, -0.22F))
                .texOffs(487, 61).addBox(-4F, -6.2F, -3.7F, 8F, 6F, 1F, new CubeDeformation(-0.4F, -0.2F, 0F))
                .texOffs(236, 78).addBox(-3F, -5.7F, -4.25F, 6F, 5F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.15F))
                .texOffs(371, 105).addBox(-2.5F, -7.2F, -3.1F, 5F, 1F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget2 = p_chest.addOrReplaceChild("gorget2", CubeListBuilder.create()
                .texOffs(0, 52).addBox(-3.5F, -8.55F, -3.05F, 7F, 2F, 6F, new CubeDeformation(-0.4F, -0.25F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_breast3 = p_chest.addOrReplaceChild("breast3", CubeListBuilder.create()
                .texOffs(273, 0).addBox(-5F, -7.35F, -3F, 10F, 8F, 6F, new CubeDeformation(-0.36F, -0.41F, -0.06F))
                .texOffs(0, 70).addBox(-4F, -6.3F, -3.8F, 8F, 6F, 1F, new CubeDeformation(-0.1F, 0F, 0F))
                .texOffs(393, 0).addBox(-5F, -8.4F, -5.72F, 10F, 10F, 3F, new CubeDeformation(-1.62F))
                .texOffs(271, 105).addBox(-4F, -7.385F, -4.35F, 8F, 1F, 1F, new CubeDeformation(-0.38F, -0.335F, -0.01F))
                .texOffs(290, 105).addBox(-4F, -0.415F, -4.35F, 8F, 1F, 1F, new CubeDeformation(-0.38F, -0.335F, -0.01F))
                .texOffs(167, 61).addBox(-4F, -6.9F, -4.35F, 1F, 7F, 1F, new CubeDeformation(-0.32F, 0F, -0.05F))
                .texOffs(172, 61).addBox(3F, -6.9F, -4.35F, 1F, 7F, 1F, new CubeDeformation(-0.32F, 0F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_gorget3 = p_chest.addOrReplaceChild("gorget3", CubeListBuilder.create()
                .texOffs(27, 52).addBox(-3.5F, -8.75F, -3.05F, 7F, 2F, 6F, new CubeDeformation(-0.2F, -0.15F, -0.15F))
                .texOffs(208, 61).addBox(-3.5F, -9.125F, -3.05F, 7F, 1F, 6F, new CubeDeformation(-0.05F, -0.325F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_mantle = p_chest.addOrReplaceChild("mantle", CubeListBuilder.create()
                .texOffs(31, 42).addBox(-6F, -2.1F, -1.05F, 12F, 3F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(427, 78).addBox(-5F, -0.2F, 2.15F, 10F, 3F, 2F, new CubeDeformation(0F, -0.4F, -0.15F))
                .texOffs(251, 78).addBox(-5.55F, -1.8F, -3.5F, 4F, 3F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.1F))
                .texOffs(122, 91).addBox(-5.4F, 0.45F, -4.2F, 3F, 2F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(315, 91).addBox(-4.15F, 1.35F, -5.175F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.425F))
                .texOffs(420, 115).addBox(-3.65F, 1.85F, -5.325F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.275F))
                .texOffs(266, 78).addBox(1.55F, -1.8F, -3.5F, 4F, 3F, 3F, new CubeDeformation(-0.15F, -0.3F, -0.1F))
                .texOffs(133, 91).addBox(2.4F, 0.45F, -4.2F, 3F, 2F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(324, 91).addBox(2.15F, 1.35F, -5.175F, 2F, 2F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.425F))
                .texOffs(425, 115).addBox(2.65F, 1.85F, -5.325F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.1F, -0.275F))
                .texOffs(430, 115).addBox(-2.5F, 1.8F, -5.05F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.2F, -0.26F))
                .texOffs(435, 115).addBox(-1.5F, 1.975F, -5.05F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.2F, -0.3F))
                .texOffs(440, 115).addBox(-0.5F, 2.15F, -5.05F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.2F, -0.3F))
                .texOffs(445, 115).addBox(0.5F, 1.975F, -5.05F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.2F, -0.3F))
                .texOffs(450, 115).addBox(1.5F, 1.8F, -5.05F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.2F, -0.26F)),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_wrap_chest = p_chest.addOrReplaceChild("wrap_chest", CubeListBuilder.create()
                .texOffs(438, 42).addBox(-4.5F, -4.3F, -2.5F, 9F, 3F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_strap = p_chest.addOrReplaceChild("strap", CubeListBuilder.create()
                .texOffs(177, 61).addBox(-5F, -1F, -2.5F, 10F, 2F, 5F, new CubeDeformation(0F, -0.45F, 0F)),
                PartPose.offsetAndRotation(0F, -3.4F, 0F, 0F, 0F, 0.6283F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(125, 52).addBox(-5F, 0F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, -6F, 2.9F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(148, 52).addBox(-5F, 0.1F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.17F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(285, 61).addBox(-5F, 0.2F, -0.15F, 10F, 6F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_fauld2 = p_belly.addOrReplaceChild("fauld2", CubeListBuilder.create()
                .texOffs(252, 42).addBox(-4.5F, -4.1F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.45F))
                .texOffs(283, 42).addBox(-4.5F, -2.7F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.35F))
                .texOffs(314, 42).addBox(-4.5F, -1.3F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_fauld3 = p_belly.addOrReplaceChild("fauld3", CubeListBuilder.create()
                .texOffs(345, 42).addBox(-4.5F, -4.5F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(376, 42).addBox(-4.5F, -3.3F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.3F, -0.3F, -0.18F))
                .texOffs(407, 42).addBox(-4.5F, -2.1F, -3F, 9F, 2F, 6F, new CubeDeformation(-0.2F, -0.3F, -0.06F))
                .texOffs(5, 31).addBox(-4.5F, -0.9F, -3.5F, 9F, 2F, 7F, new CubeDeformation(0F, -0.3F, -0.44F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(212, 18).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(460, 18).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.25F))
                .texOffs(281, 78).addBox(-2F, -1.6F, -2.375F, 4F, 3F, 3F, new CubeDeformation(-0.05F, -0.3F, -0.025F))
                .texOffs(421, 31).addBox(-2F, 0.75F, -2.025F, 4F, 5F, 4F, new CubeDeformation(-0.1F, -0.45F, -0.025F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(197, 70).addBox(-2F, -1.15F, -1.975F, 4F, 3F, 4F, new CubeDeformation(-0.15F, -0.35F, -0.025F))
                .texOffs(85, 91).addBox(-2F, -0.25F, -3.7F, 4F, 2F, 2F, new CubeDeformation(-0.25F, -0.21F, -0.1F))
                .texOffs(315, 96).addBox(-1.5F, 0.515F, -4.95F, 3F, 1F, 2F, new CubeDeformation(-0.2F, -0.035F, -0.45F))
                .texOffs(458, 101).addBox(-0.5F, -0.75F, 1.5F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_tass3_r = p_thigh_r.addOrReplaceChild("tass3_r", CubeListBuilder.create()
                .texOffs(19, 70).addBox(-2.5F, -0.85F, -2.775F, 5F, 3F, 4F, new CubeDeformation(-0.15F, -0.25F, -0.025F))
                .texOffs(38, 70).addBox(-2.5F, 1.25F, -2.85F, 5F, 3F, 4F, new CubeDeformation(-0.35F, -0.35F, -0.25F))
                .texOffs(47, 85).addBox(-1.5F, 3.25F, -2.6F, 3F, 2F, 3F, new CubeDeformation(0F, -0.45F, -0.1F)),
                PartPose.offset(-0.3F, 0.2F, 0F));
        PartDefinition p_leg2_r = p_thigh_r.addOrReplaceChild("leg2_r", CubeListBuilder.create()
                .texOffs(277, 31).addBox(-2.5F, 1F, -2.7F, 5F, 5F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_leg3_r = p_thigh_r.addOrReplaceChild("leg3_r", CubeListBuilder.create()
                .texOffs(296, 31).addBox(-2.5F, 0.9F, -2.475F, 5F, 5F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.125F))
                .texOffs(417, 78).addBox(-0.5F, 0.7F, -2.975F, 1F, 5F, 1F, new CubeDeformation(-0.15F, -0.3F, -0.225F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(229, 18).addBox(-2F, -0.6F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.12F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(477, 18).addBox(-2F, -0.6F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.25F))
                .texOffs(296, 78).addBox(-2F, -1.6F, -2.375F, 4F, 3F, 3F, new CubeDeformation(-0.05F, -0.3F, -0.025F))
                .texOffs(438, 31).addBox(-2F, 0.75F, -2.025F, 4F, 5F, 4F, new CubeDeformation(-0.1F, -0.45F, -0.025F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(214, 70).addBox(-2F, -1.15F, -1.975F, 4F, 3F, 4F, new CubeDeformation(-0.15F, -0.35F, -0.025F))
                .texOffs(98, 91).addBox(-2F, -0.25F, -3.7F, 4F, 2F, 2F, new CubeDeformation(-0.25F, -0.21F, -0.1F))
                .texOffs(326, 96).addBox(-1.5F, 0.515F, -4.95F, 3F, 1F, 2F, new CubeDeformation(-0.2F, -0.035F, -0.45F))
                .texOffs(465, 101).addBox(-0.5F, -0.75F, 1.5F, 1F, 1F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.4F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_tass3_l = p_thigh_l.addOrReplaceChild("tass3_l", CubeListBuilder.create()
                .texOffs(57, 70).addBox(-2.5F, -0.85F, -2.775F, 5F, 3F, 4F, new CubeDeformation(-0.15F, -0.25F, -0.025F))
                .texOffs(76, 70).addBox(-2.5F, 1.25F, -2.85F, 5F, 3F, 4F, new CubeDeformation(-0.35F, -0.35F, -0.25F))
                .texOffs(60, 85).addBox(-1.5F, 3.25F, -2.6F, 3F, 2F, 3F, new CubeDeformation(0F, -0.45F, -0.1F)),
                PartPose.offset(0.3F, 0.2F, 0F));
        PartDefinition p_leg2_l = p_thigh_l.addOrReplaceChild("leg2_l", CubeListBuilder.create()
                .texOffs(315, 31).addBox(-2.5F, 1F, -2.7F, 5F, 5F, 4F, new CubeDeformation(-0.45F, -0.4F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_leg3_l = p_thigh_l.addOrReplaceChild("leg3_l", CubeListBuilder.create()
                .texOffs(334, 31).addBox(-2.5F, 0.9F, -2.475F, 5F, 5F, 4F, new CubeDeformation(-0.4F, -0.3F, -0.125F))
                .texOffs(422, 78).addBox(-0.5F, 0.7F, -2.975F, 1F, 5F, 1F, new CubeDeformation(-0.15F, -0.3F, -0.225F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(231, 70).addBox(-3.5F, -0.3F, -0.5F, 7F, 6F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.16F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(202, 78).addBox(-3.5F, -0.3F, -0.5F, 7F, 5F, 1F, new CubeDeformation(-0.35F, -0.3F, -0.15F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(248, 70).addBox(-3.5F, -0.3F, -0.5F, 7F, 6F, 1F, new CubeDeformation(-0.4F, -0.3F, -0.16F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(219, 78).addBox(-3.5F, -0.3F, -0.5F, 7F, 5F, 1F, new CubeDeformation(-0.35F, -0.3F, -0.15F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(30, 18).addBox(-0.5F, -0.95F, -3F, 1F, 6F, 6F, new CubeDeformation(-0.1F, -0.45F, -0.3F))
                .texOffs(500, 31).addBox(-0.5F, -0.5F, -2.5F, 1F, 4F, 5F, new CubeDeformation(0F, -0.1F, -0.2F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(45, 18).addBox(-0.5F, -0.95F, -3F, 1F, 6F, 6F, new CubeDeformation(-0.1F, -0.45F, -0.3F))
                .texOffs(0, 42).addBox(-0.5F, -0.5F, -2.5F, 1F, 4F, 5F, new CubeDeformation(0F, -0.1F, -0.2F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_scabbard = p_hips.addOrReplaceChild("scabbard", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -1.1F, -1.5F, 1F, 14F, 3F, new CubeDeformation(0F, -0.3F, -0.35F))
                .texOffs(238, 85).addBox(-1F, -1.3F, -1.5F, 2F, 2F, 3F, new CubeDeformation(-0.38F, -0.1F, -0.2F))
                .texOffs(333, 91).addBox(-1F, 11.6F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.42F, 0F, -0.05F)),
                PartPose.offsetAndRotation(4.6F, 0.2F, 0.2F, 0.6283F, 0.0698F, -0.0873F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
