package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Fuchses unter den kleineren Herrschern (2.0): Kapuze, langer Mantel, Fuchspelz mit Schwanz, Falchion (falchion), kleine Armbrust (crossbow) und Messer (knife).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class FoxGeometry {
    public static final int TEXTURE_WIDTH = 512;
    public static final int TEXTURE_HEIGHT = 256;

    private FoxGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(466, 31).addBox(-4F, -1.2F, -2.5F, 8F, 3F, 5F, new CubeDeformation(-0.28F, 0.02F, -0.28F))
                .texOffs(437, 31).addBox(-4F, -1.85F, -3F, 8F, 2F, 6F, new CubeDeformation(0F, -0.35F, -0.3F))
                .texOffs(325, 79).addBox(-1F, -1.85F, -3.4F, 2F, 2F, 1F, new CubeDeformation(0F, -0.05F, -0.2F))
                .texOffs(357, 74).addBox(1.5F, -0.9F, -3.5F, 2F, 3F, 1F, new CubeDeformation(-0.1F, -0.3F, 0F))
                .texOffs(244, 79).addBox(1.5F, -0.8F, -4.075F, 2F, 1F, 2F, new CubeDeformation(0F, 0F, -0.385F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_belly = p_hips.addOrReplaceChild("belly", CubeListBuilder.create()
                .texOffs(284, 18).addBox(-3.5F, -5.2F, -2F, 7F, 6F, 4F, new CubeDeformation(-0.2F, -0.4F, -0.1F))
                .texOffs(85, 18).addBox(-4F, -5.15F, -2.5F, 8F, 6F, 5F, new CubeDeformation(-0.3F, -0.25F, -0.25F)),
                PartPose.offset(0F, -1F, 0F));
        PartDefinition p_chest = p_belly.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(112, 18).addBox(-4F, -7F, -2F, 8F, 7F, 4F, new CubeDeformation(-0.18F, 0.02F, 0.02F))
                .texOffs(34, 67).addBox(-2.5F, -7.95F, -2F, 5F, 1F, 4F, new CubeDeformation(-0.3F, -0.05F, -0.2F)),
                PartPose.offset(0F, -4.4F, 0F));
        PartDefinition p_neck = p_chest.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(410, 59).addBox(-1.5F, -1.85F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.1F, -0.15F, -0.1F)),
                PartPose.offset(0F, -7F, 0.1F));
        PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offset(0F, -1.1F, -0.2F));
        PartDefinition p_face_m4 = p_head.addOrReplaceChild("face_m4", CubeListBuilder.create()
                .texOffs(38, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(364, 74).addBox(-0.5F, -4.9F, -4.825F, 1F, 2F, 2F, new CubeDeformation(-0.08F, -0.3F, -0.475F))
                .texOffs(276, 92).addBox(-0.5F, -3.5F, -4.225F, 1F, 1F, 1F, new CubeDeformation(-0.1F, 0F, -0.035F))
                .texOffs(371, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(378, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m4_r = p_face_m4.addOrReplaceChild("face_m4_r", CubeListBuilder.create()
                .texOffs(332, 88).addBox(-1.5F, -0.52F, -0.54F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.28F, -0.26F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1745F));
        PartDefinition p_face_m4_l = p_face_m4.addOrReplaceChild("face_m4_l", CubeListBuilder.create()
                .texOffs(341, 88).addBox(-1.5F, -0.52F, -0.54F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.28F, -0.26F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1745F));
        PartDefinition p_face_m7 = p_head.addOrReplaceChild("face_m7", CubeListBuilder.create()
                .texOffs(71, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(259, 84).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(385, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(392, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m7_r = p_face_m7.addOrReplaceChild("face_m7_r", CubeListBuilder.create()
                .texOffs(350, 88).addBox(-1.5F, -0.525F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.225F, -0.225F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0873F));
        PartDefinition p_face_m7_l = p_face_m7.addOrReplaceChild("face_m7_l", CubeListBuilder.create()
                .texOffs(359, 88).addBox(-1.5F, -0.525F, -0.575F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.225F, -0.225F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0873F));
        PartDefinition p_face_m6 = p_head.addOrReplaceChild("face_m6", CubeListBuilder.create()
                .texOffs(104, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(264, 84).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(399, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(406, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m6_r = p_face_m6.addOrReplaceChild("face_m6_r", CubeListBuilder.create()
                .texOffs(368, 88).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0524F));
        PartDefinition p_face_m6_l = p_face_m6.addOrReplaceChild("face_m6_l", CubeListBuilder.create()
                .texOffs(377, 88).addBox(-1.5F, -0.53F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.175F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0524F));
        PartDefinition p_face_m1 = p_head.addOrReplaceChild("face_m1", CubeListBuilder.create()
                .texOffs(137, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(269, 84).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(413, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(420, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m1_r = p_face_m1.addOrReplaceChild("face_m1_r", CubeListBuilder.create()
                .texOffs(386, 88).addBox(-1.5F, -0.5225F, -0.55F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.2525F, -0.25F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0698F));
        PartDefinition p_face_m1_l = p_face_m1.addOrReplaceChild("face_m1_l", CubeListBuilder.create()
                .texOffs(395, 88).addBox(-1.5F, -0.5225F, -0.55F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.2525F, -0.25F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0698F));
        PartDefinition p_face_m3 = p_head.addOrReplaceChild("face_m3", CubeListBuilder.create()
                .texOffs(170, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(332, 79).addBox(-1F, -4.4F, -4.225F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.075F))
                .texOffs(427, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(434, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_m3_r = p_face_m3.addOrReplaceChild("face_m3_r", CubeListBuilder.create()
                .texOffs(404, 88).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_m3_l = p_face_m3.addOrReplaceChild("face_m3_l", CubeListBuilder.create()
                .texOffs(413, 88).addBox(-1.5F, -0.53F, -0.6F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.17F, -0.2F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_f2 = p_head.addOrReplaceChild("face_f2", CubeListBuilder.create()
                .texOffs(203, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(274, 84).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(441, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(448, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f2_r = p_face_f2.addOrReplaceChild("face_f2_r", CubeListBuilder.create()
                .texOffs(422, 88).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.1571F));
        PartDefinition p_face_f2_l = p_face_f2.addOrReplaceChild("face_f2_l", CubeListBuilder.create()
                .texOffs(431, 88).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.1571F));
        PartDefinition p_face_f5 = p_head.addOrReplaceChild("face_f5", CubeListBuilder.create()
                .texOffs(236, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(279, 84).addBox(-0.5F, -4.35F, -4.125F, 1F, 2F, 1F, new CubeDeformation(-0.12F, -0.45F, -0.175F))
                .texOffs(455, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(462, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f3 = p_head.addOrReplaceChild("face_f3", CubeListBuilder.create()
                .texOffs(269, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(-0.6F))
                .texOffs(284, 84).addBox(-0.5F, -4.45F, -4.2F, 1F, 2F, 1F, new CubeDeformation(0F, -0.15F, -0.1F))
                .texOffs(469, 74).addBox(-4.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F))
                .texOffs(476, 74).addBox(3.1F, -4.7F, -1.15F, 1F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_face_f3_r = p_face_f3.addOrReplaceChild("face_f3_r", CubeListBuilder.create()
                .texOffs(440, 88).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(-1.9F, -4.9F, -3.4F, 0F, 0F, 0.0524F));
        PartDefinition p_face_f3_l = p_face_f3.addOrReplaceChild("face_f3_l", CubeListBuilder.create()
                .texOffs(449, 88).addBox(-1.5F, -0.516F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.25F, -0.324F, -0.3F)),
                PartPose.offsetAndRotation(1.9F, -4.9F, -3.4F, 0F, 0F, -0.0524F));
        PartDefinition p_hair_short = p_head.addOrReplaceChild("hair_short", CubeListBuilder.create()
                .texOffs(117, 41).addBox(-3.5F, -7.7F, 2.225F, 7F, 6F, 2F, new CubeDeformation(0F, -0.3F, -0.475F))
                .texOffs(148, 31).addBox(-3.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(386, 67).addBox(-3.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F))
                .texOffs(163, 31).addBox(2.875F, -7.5F, -2.7F, 1F, 3F, 6F, new CubeDeformation(-0.125F, -0.06F, -0.1F))
                .texOffs(395, 67).addBox(2.875F, -4.9F, 0.3F, 1F, 2F, 3F, new CubeDeformation(-0.175F, -0.1F, -0.06F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_short_top = p_hair_short.addOrReplaceChild("hair_short_top", CubeListBuilder.create()
                .texOffs(282, 31).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(101, 59).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(339, 79).addBox(-3.55F, -7.7F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, 0F, -0.15F))
                .texOffs(346, 79).addBox(-1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F))
                .texOffs(353, 79).addBox(-0.55F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.11F))
                .texOffs(360, 79).addBox(1.05F, -7.95F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.25F, -0.11F))
                .texOffs(367, 79).addBox(2.15F, -8.1F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.36F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_tail = p_head.addOrReplaceChild("hair_tail", CubeListBuilder.create()
                .texOffs(136, 41).addBox(-3.5F, -7.6F, 2.2F, 7F, 6F, 2F, new CubeDeformation(0F, 0F, -0.4F))
                .texOffs(158, 18).addBox(-3.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F))
                .texOffs(173, 18).addBox(2.875F, -7.85F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.125F, -0.35F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_tail_top = p_hair_tail.addOrReplaceChild("hair_tail_top", CubeListBuilder.create()
                .texOffs(313, 31).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(124, 59).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(45, 92).addBox(-3.65F, -7.8F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(52, 92).addBox(-1.95F, -7.9F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.16F, -0.11F))
                .texOffs(59, 92).addBox(-0.25F, -7.9F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(66, 92).addBox(1.55F, -7.8F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_tail1 = p_hair_tail.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(123, 74).addBox(-1F, -1.05F, -0.85F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.35F, -0.15F))
                .texOffs(455, 50).addBox(-1.5F, 0.15F, -0.75F, 3F, 5F, 2F, new CubeDeformation(-0.25F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, -3.4F, 3.7F, 0.384F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(404, 67).addBox(-1F, -0.25F, -0.875F, 2F, 3F, 2F, new CubeDeformation(0F, -0.15F, -0.325F))
                .texOffs(483, 74).addBox(-1F, 1.9F, -0.425F, 2F, 3F, 1F, new CubeDeformation(-0.4F, -0.5F, -0.025F)),
                PartPose.offsetAndRotation(0F, 4.6F, 0.2F, -0.1047F, 0F, 0F));
        PartDefinition p_hair_long = p_head.addOrReplaceChild("hair_long", CubeListBuilder.create()
                .texOffs(0, 31).addBox(-4F, -7.6F, 2.2F, 8F, 7F, 2F, new CubeDeformation(-0.4F, 0F, -0.3F))
                .texOffs(421, 0).addBox(-3.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(63, 59).addBox(-3.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F))
                .texOffs(434, 0).addBox(2.975F, -7.95F, -1.5F, 1F, 8F, 5F, new CubeDeformation(-0.025F, -0.45F, -0.3F))
                .texOffs(70, 59).addBox(2.85F, -7.55F, -3F, 1F, 5F, 2F, new CubeDeformation(-0.05F, -0.01F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_long_top = p_hair_long.addOrReplaceChild("hair_long_top", CubeListBuilder.create()
                .texOffs(344, 31).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(147, 59).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(374, 79).addBox(-3.65F, -7.95F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.21F, -0.15F))
                .texOffs(73, 92).addBox(-2.15F, -7.75F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.05F, -0.07F))
                .texOffs(80, 92).addBox(0.35F, -7.75F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.01F, -0.11F))
                .texOffs(381, 79).addBox(1.75F, -7.9F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.2F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_long_lock_r = p_hair_long.addOrReplaceChild("long_lock_r", CubeListBuilder.create()
                .texOffs(449, 67).addBox(-0.5F, -0.54F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.34F, -0.05F))
                .texOffs(28, 79).addBox(-0.5F, 2.53F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.33F, -0.176F)),
                PartPose.offsetAndRotation(-3.4F, -2.8F, -2.4F, 0F, 0F, 0.0698F));
        PartDefinition p_long_lock_l = p_hair_long.addOrReplaceChild("long_lock_l", CubeListBuilder.create()
                .texOffs(454, 67).addBox(-0.5F, -0.66F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.46F, -0.05F))
                .texOffs(33, 79).addBox(-0.5F, 2.22F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.212F, -0.42F, -0.176F)),
                PartPose.offsetAndRotation(3.4F, -2.8F, -2.4F, 0F, 0F, -0.0698F));
        PartDefinition p_long1 = p_hair_long.addOrReplaceChild("long1", CubeListBuilder.create()
                .texOffs(0, 59).addBox(-3.7F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(0F, -0.2F, -0.25F))
                .texOffs(9, 59).addBox(-1.85F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.16F, -0.25F))
                .texOffs(18, 59).addBox(-0.05F, -0.6F, -0.85F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.12F, -0.25F))
                .texOffs(27, 59).addBox(1.75F, -0.6F, -0.69F, 2F, 5F, 2F, new CubeDeformation(-0.05F, -0.2F, -0.25F)),
                PartPose.offsetAndRotation(0F, -0.9F, 3.1F, 0.1047F, 0F, 0F));
        PartDefinition p_long2 = p_long1.addOrReplaceChild("long2", CubeListBuilder.create()
                .texOffs(484, 59).addBox(-3.6F, -0.5F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.4F))
                .texOffs(36, 59).addBox(-1.85F, -0.4F, -0.74F, 2F, 5F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.4F))
                .texOffs(493, 59).addBox(-0.1F, -0.2F, -0.9F, 2F, 4F, 2F, new CubeDeformation(-0.2F, 0F, -0.4F))
                .texOffs(413, 67).addBox(1.45F, -0.2F, -0.74F, 2F, 3F, 2F, new CubeDeformation(-0.25F, 0F, -0.4F)),
                PartPose.offsetAndRotation(0F, 4F, 0.1F, 0.0349F, 0F, 0F));
        PartDefinition p_hair_curls = p_head.addOrReplaceChild("hair_curls", CubeListBuilder.create()
                .texOffs(21, 31).addBox(-4F, -8F, 2.25F, 8F, 7F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(496, 0).addBox(-3.975F, -7.95F, -2.6F, 1F, 6F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.2F))
                .texOffs(0, 18).addBox(2.975F, -7.95F, -2.6F, 1F, 6F, 6F, new CubeDeformation(-0.025F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_curls_top = p_hair_curls.addOrReplaceChild("hair_curls_top", CubeListBuilder.create()
                .texOffs(375, 31).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(170, 59).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(388, 79).addBox(-3.75F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.1F, -0.15F))
                .texOffs(395, 79).addBox(-2.15F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.07F))
                .texOffs(402, 79).addBox(-0.65F, -7.9F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.16F, -0.15F))
                .texOffs(409, 79).addBox(0.95F, -8.1F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.07F))
                .texOffs(416, 79).addBox(1.95F, -7.8F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.06F, -0.15F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_curl0 = p_hair_curls.addOrReplaceChild("curl0", CubeListBuilder.create()
                .texOffs(132, 74).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.24F)),
                PartPose.offsetAndRotation(-3.7F, -2.8F, -2F, 0F, 0F, 0.6632F));
        PartDefinition p_curl1 = p_hair_curls.addOrReplaceChild("curl1", CubeListBuilder.create()
                .texOffs(177, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.16F)),
                PartPose.offsetAndRotation(-3.7F, -1.4F, -1F, 0.3491F, 0F, 0.9076F));
        PartDefinition p_curl2 = p_hair_curls.addOrReplaceChild("curl2", CubeListBuilder.create()
                .texOffs(188, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(-3.7F, -2.2F, 0.8F, 0.6981F, 0F, 1.1519F));
        PartDefinition p_curl3 = p_hair_curls.addOrReplaceChild("curl3", CubeListBuilder.create()
                .texOffs(199, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(-3.7F, -0.4F, 0.4F, 1.0472F, 0F, 1.3963F));
        PartDefinition p_curl4 = p_hair_curls.addOrReplaceChild("curl4", CubeListBuilder.create()
                .texOffs(210, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.08F)),
                PartPose.offsetAndRotation(-3.7F, -1.2F, 2.4F, 1.3963F, 0F, 1.6406F));
        PartDefinition p_curl5 = p_hair_curls.addOrReplaceChild("curl5", CubeListBuilder.create()
                .texOffs(141, 74).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, 1.8F, 1.7453F, 0F, 1.885F));
        PartDefinition p_curl6 = p_hair_curls.addOrReplaceChild("curl6", CubeListBuilder.create()
                .texOffs(150, 74).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.24F)),
                PartPose.offsetAndRotation(3.7F, -2.8F, -2F, 0F, 0F, 0.6632F));
        PartDefinition p_curl7 = p_hair_curls.addOrReplaceChild("curl7", CubeListBuilder.create()
                .texOffs(221, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.45F, -0.45F, -0.16F)),
                PartPose.offsetAndRotation(3.7F, -1.4F, -1F, 0.3491F, 0F, 0.9076F));
        PartDefinition p_curl8 = p_hair_curls.addOrReplaceChild("curl8", CubeListBuilder.create()
                .texOffs(232, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(3.7F, -2.2F, 0.8F, 0.6981F, 0F, 1.1519F));
        PartDefinition p_curl9 = p_hair_curls.addOrReplaceChild("curl9", CubeListBuilder.create()
                .texOffs(243, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.12F)),
                PartPose.offsetAndRotation(3.7F, -0.4F, 0.4F, 1.0472F, 0F, 1.3963F));
        PartDefinition p_curl10 = p_hair_curls.addOrReplaceChild("curl10", CubeListBuilder.create()
                .texOffs(254, 67).addBox(-1.5F, -1.5F, -1F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.08F)),
                PartPose.offsetAndRotation(3.7F, -1.2F, 2.4F, 1.3963F, 0F, 1.6406F));
        PartDefinition p_curl11 = p_hair_curls.addOrReplaceChild("curl11", CubeListBuilder.create()
                .texOffs(159, 74).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, 1.8F, 1.7453F, 0F, 1.885F));
        PartDefinition p_curls1 = p_hair_curls.addOrReplaceChild("curls1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, -1.4F, 3.3F, 0.1047F, 0F, 0F));
        PartDefinition p_curl12 = p_curls1.addOrReplaceChild("curl12", CubeListBuilder.create()
                .texOffs(265, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(-2.8F, 0.4F, 0.1F, 0F, 0F, 0.5236F));
        PartDefinition p_curl13 = p_curls1.addOrReplaceChild("curl13", CubeListBuilder.create()
                .texOffs(276, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.15F)),
                PartPose.offsetAndRotation(-1F, 0.9F, 0.1F, 0F, 0F, 0.8203F));
        PartDefinition p_curl14 = p_curls1.addOrReplaceChild("curl14", CubeListBuilder.create()
                .texOffs(287, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0.9F, 0.7F, 0.1F, 0F, 0F, 1.117F));
        PartDefinition p_curl15 = p_curls1.addOrReplaceChild("curl15", CubeListBuilder.create()
                .texOffs(298, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(2.7F, 0.4F, 0.1F, 0F, 0F, 1.4137F));
        PartDefinition p_curl16 = p_curls1.addOrReplaceChild("curl16", CubeListBuilder.create()
                .texOffs(309, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(-2F, 2.4F, 0.1F, 0F, 0F, 1.7104F));
        PartDefinition p_curl17 = p_curls1.addOrReplaceChild("curl17", CubeListBuilder.create()
                .texOffs(320, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.35F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(0F, 2.9F, 0.1F, 0F, 0F, 2.0071F));
        PartDefinition p_curl18 = p_curls1.addOrReplaceChild("curl18", CubeListBuilder.create()
                .texOffs(331, 67).addBox(-1.5F, -1.5F, -0.95F, 3F, 3F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.15F)),
                PartPose.offsetAndRotation(1.9F, 2.4F, 0.1F, 0F, 0F, 2.3038F));
        PartDefinition p_hair_bald = p_head.addOrReplaceChild("hair_bald", CubeListBuilder.create()
                .texOffs(342, 59).addBox(-3.5F, -4.7F, 2.25F, 7F, 4F, 2F, new CubeDeformation(0F, -0.1F, -0.45F))
                .texOffs(45, 59).addBox(-3.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(422, 67).addBox(-3.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F))
                .texOffs(54, 59).addBox(2.925F, -5.05F, 0.25F, 1F, 4F, 3F, new CubeDeformation(-0.075F, -0.15F, -0.05F))
                .texOffs(431, 67).addBox(2.85F, -5.6F, -1.6F, 1F, 2F, 3F, new CubeDeformation(-0.11F, -0.4F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bald_l = p_hair_bald.addOrReplaceChild("bald_l", CubeListBuilder.create()
                .texOffs(253, 79).addBox(-1.5F, -0.2F, -0.5F, 3F, 2F, 1F, new CubeDeformation(-0.2F, 0F, -0.05F))
                .texOffs(423, 79).addBox(-1F, 1.325F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.325F, -0.176F)),
                PartPose.offsetAndRotation(1.6F, -1.2F, 3.3F, 0.1745F, 0F, -0.1047F));
        PartDefinition p_bald_r = p_hair_bald.addOrReplaceChild("bald_r", CubeListBuilder.create()
                .texOffs(168, 74).addBox(-1.5F, -0.58F, -0.5F, 3F, 3F, 1F, new CubeDeformation(-0.2F, -0.38F, -0.05F))
                .texOffs(430, 79).addBox(-1F, 1.635F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.168F, -0.235F, -0.176F)),
                PartPose.offsetAndRotation(-1.6F, -1.2F, 3.3F, 0.1745F, 0F, 0.1047F));
        PartDefinition p_hair_bun = p_head.addOrReplaceChild("hair_bun", CubeListBuilder.create()
                .texOffs(96, 41).addBox(-4F, -8F, 2.15F, 8F, 6F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.35F))
                .texOffs(188, 18).addBox(-3.925F, -7.95F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.075F, -0.45F, 0F))
                .texOffs(203, 18).addBox(2.925F, -7.95F, -2.8F, 1F, 5F, 6F, new CubeDeformation(-0.075F, -0.45F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hair_bun_top = p_hair_bun.addOrReplaceChild("hair_bun_top", CubeListBuilder.create()
                .texOffs(406, 31).addBox(-4F, -8.025F, -3.45F, 8F, 1F, 7F, new CubeDeformation(-0.45F, -0.075F, -0.15F))
                .texOffs(193, 59).addBox(-3F, -8.5F, -2.4F, 6F, 1F, 5F, new CubeDeformation(-0.3F, -0.3F, 0F))
                .texOffs(437, 79).addBox(-3.65F, -8.05F, -3.95F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.15F))
                .texOffs(87, 92).addBox(-2.35F, -7.85F, -3.99F, 2F, 1F, 1F, new CubeDeformation(-0.15F, -0.15F, -0.07F))
                .texOffs(94, 92).addBox(0.55F, -7.85F, -3.95F, 2F, 1F, 1F, new CubeDeformation(-0.25F, -0.11F, -0.11F))
                .texOffs(444, 79).addBox(1.75F, -8.05F, -3.99F, 2F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.11F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_bun = p_hair_bun.addOrReplaceChild("bun", CubeListBuilder.create()
                .texOffs(367, 50).addBox(-2F, -2F, -0.85F, 4F, 4F, 3F, new CubeDeformation(-0.3F, -0.4F, -0.25F))
                .texOffs(462, 59).addBox(-1.5F, -2F, -0.4F, 3F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.1F))
                .texOffs(138, 67).addBox(-2F, -1.5F, -0.4F, 4F, 3F, 2F, new CubeDeformation(0F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(0F, -4.6F, 4.2F, -0.2443F, 0F, 0F));
        PartDefinition p_bun_pin = p_bun.addOrReplaceChild("bun_pin", CubeListBuilder.create()
                .texOffs(281, 88).addBox(-3.5F, -0.5F, 0.18F, 7F, 1F, 1F, new CubeDeformation(-0.3F, -0.32F, -0.32F))
                .texOffs(281, 92).addBox(2.85F, -0.5F, 0.18F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.1F, -0.12F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0.6632F));
        PartDefinition p_bun_lock_r = p_hair_bun.addOrReplaceChild("bun_lock_r", CubeListBuilder.create()
                .texOffs(459, 67).addBox(-0.5F, -0.42F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.22F, -0.15F))
                .texOffs(38, 79).addBox(-0.5F, 2.84F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.276F, -0.24F, -0.248F)),
                PartPose.offsetAndRotation(-3.45F, -3.6F, -2.6F, -0.0698F, 0F, 0.0524F));
        PartDefinition p_bun_lock_l = p_hair_bun.addOrReplaceChild("bun_lock_l", CubeListBuilder.create()
                .texOffs(464, 67).addBox(-0.5F, -0.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.15F, -0.4F, -0.15F))
                .texOffs(43, 79).addBox(-0.5F, 2.375F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.276F, -0.375F, -0.248F)),
                PartPose.offsetAndRotation(3.45F, -3.6F, -2.6F, -0.0698F, 0F, -0.0524F));
        PartDefinition p_beard_goat = p_head.addOrReplaceChild("beard_goat", CubeListBuilder.create()
                .texOffs(451, 79).addBox(-1F, -1.45F, -4F, 2F, 2F, 1F, new CubeDeformation(-0.05F, -0.15F, -0.1F))
                .texOffs(458, 79).addBox(-1F, -0.2F, -4.075F, 2F, 2F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.125F))
                .texOffs(286, 92).addBox(-0.5F, 1.15F, -4.175F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.05F, -0.185F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_goat_mr = p_beard_goat.addOrReplaceChild("beard_goat_mr", CubeListBuilder.create()
                .texOffs(101, 92).addBox(-1.631F, -0.5F, -0.625F, 2F, 1F, 1F, new CubeDeformation(-0.119F, -0.302F, -0.075F))
                .texOffs(291, 92).addBox(-2.201F, -0.428F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.101F, -0.302F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.1396F));
        PartDefinition p_beard_goat_ml = p_beard_goat.addOrReplaceChild("beard_goat_ml", CubeListBuilder.create()
                .texOffs(108, 92).addBox(-0.369F, -0.5F, -0.625F, 2F, 1F, 1F, new CubeDeformation(-0.119F, -0.302F, -0.075F))
                .texOffs(296, 92).addBox(1.201F, -0.428F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.101F, -0.302F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.1396F));
        PartDefinition p_beard_stache = p_head.addOrReplaceChild("beard_stache", CubeListBuilder.create()
                .texOffs(301, 92).addBox(-0.5F, -1.25F, -4.025F, 1F, 1F, 1F, new CubeDeformation(0F, -0.05F, -0.175F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_stache_mr = p_beard_stache.addOrReplaceChild("beard_stache_mr", CubeListBuilder.create()
                .texOffs(458, 88).addBox(-2.475F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(-0.2F, -2.4F, -3.55F, 0F, 0F, -0.2094F));
        PartDefinition p_beard_stache_mr2 = p_beard_stache_mr.addOrReplaceChild("beard_stache_mr2", CubeListBuilder.create()
                .texOffs(115, 92).addBox(-1.675F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(-2.1F, 0.05F, -0.15F, 0F, 0F, 0.6632F));
        PartDefinition p_beard_stache_mr3 = p_beard_stache_mr2.addOrReplaceChild("beard_stache_mr3", CubeListBuilder.create()
                .texOffs(306, 92).addBox(-0.9F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(-1.4F, 0F, 0F, 0F, 0F, 0.9076F));
        PartDefinition p_beard_stache_ml = p_beard_stache.addOrReplaceChild("beard_stache_ml", CubeListBuilder.create()
                .texOffs(467, 88).addBox(-0.525F, -0.525F, -0.675F, 3F, 1F, 1F, new CubeDeformation(-0.275F, -0.075F, -0.025F)),
                PartPose.offsetAndRotation(0.2F, -2.4F, -3.55F, 0F, 0F, 0.2094F));
        PartDefinition p_beard_stache_ml2 = p_beard_stache_ml.addOrReplaceChild("beard_stache_ml2", CubeListBuilder.create()
                .texOffs(122, 92).addBox(-0.325F, -0.52F, -0.525F, 2F, 1F, 1F, new CubeDeformation(-0.175F, -0.2F, -0.175F)),
                PartPose.offsetAndRotation(2.1F, 0.05F, -0.15F, 0F, 0F, -0.6632F));
        PartDefinition p_beard_stache_ml3 = p_beard_stache_ml2.addOrReplaceChild("beard_stache_ml3", CubeListBuilder.create()
                .texOffs(311, 92).addBox(-0.1F, -0.51F, -0.515F, 1F, 1F, 1F, new CubeDeformation(0F, -0.29F, -0.265F)),
                PartPose.offsetAndRotation(1.4F, 0F, 0F, 0F, 0F, -0.9076F));
        PartDefinition p_beard_full = p_head.addOrReplaceChild("beard_full", CubeListBuilder.create()
                .texOffs(427, 41).addBox(-4.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(490, 74).addBox(-3.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(438, 41).addBox(2.075F, -4.05F, -3.735F, 2F, 5F, 3F, new CubeDeformation(-0.425F, -0.41F, -0.265F))
                .texOffs(497, 74).addBox(2.775F, -4.9F, -2.65F, 1F, 2F, 2F, new CubeDeformation(-0.175F, -0.3F, -0.25F))
                .texOffs(67, 74).addBox(-3F, -1.425F, -4.175F, 6F, 2F, 2F, new CubeDeformation(-0.3F, -0.075F, -0.225F))
                .texOffs(476, 88).addBox(-1.5F, -1.8F, -4F, 3F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(99, 74).addBox(-2F, -0.25F, -4F, 4F, 2F, 2F, new CubeDeformation(-0.1F, -0.45F, -0.2F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_beard_full_mr = p_beard_full.addOrReplaceChild("beard_full_mr", CubeListBuilder.create()
                .texOffs(485, 88).addBox(-2.311F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(316, 92).addBox(-2.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(-0.2F, -2.35F, -3.55F, 0F, 0F, -0.3491F));
        PartDefinition p_beard_full_ml = p_beard_full.addOrReplaceChild("beard_full_ml", CubeListBuilder.create()
                .texOffs(494, 88).addBox(-0.689F, -0.5F, -0.625F, 3F, 1F, 1F, new CubeDeformation(-0.439F, -0.225F, -0.075F))
                .texOffs(321, 92).addBox(1.606F, -0.4F, -0.6F, 1F, 1F, 1F, new CubeDeformation(-0.006F, -0.225F, -0.15F)),
                PartPose.offsetAndRotation(0.2F, -2.35F, -3.55F, 0F, 0F, 0.3491F));
        PartDefinition p_crown_barony = p_head.addOrReplaceChild("crown_barony", CubeListBuilder.create()
                .texOffs(155, 88).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(176, 88).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.1F, -0.055F))
                .texOffs(231, 41).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(248, 41).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.111F, -0.15F))
                .texOffs(465, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(326, 92).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(331, 92).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(336, 92).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(341, 92).addBox(-4.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(346, 92).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(351, 92).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(356, 92).addBox(-0.5F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(361, 92).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(366, 92).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(371, 92).addBox(3.47F, -1.12F, -4.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(376, 92).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(381, 92).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(386, 92).addBox(-4.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(391, 92).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.172F, -0.172F))
                .texOffs(396, 92).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.212F))
                .texOffs(401, 92).addBox(-0.5F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.212F, -0.1F))
                .texOffs(406, 92).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(411, 92).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.1F, -0.172F))
                .texOffs(416, 92).addBox(3.47F, -1.12F, 3.47F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.172F, -0.1F))
                .texOffs(421, 92).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(426, 92).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(431, 92).addBox(-4.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F))
                .texOffs(436, 92).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.212F, -0.212F))
                .texOffs(441, 92).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.212F, -0.1F, -0.172F))
                .texOffs(446, 92).addBox(3.47F, -1.12F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.172F, -0.172F, -0.1F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_crown_county = p_head.addOrReplaceChild("crown_county", CubeListBuilder.create()
                .texOffs(197, 88).addBox(-4.5F, -0.45F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(218, 88).addBox(-4.5F, -0.45F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, -0.05F, -0.055F))
                .texOffs(265, 41).addBox(-4.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(282, 41).addBox(3.295F, -0.45F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.061F, -0.15F))
                .texOffs(472, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(451, 92).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cc0 = p_crown_county.addOrReplaceChild("cc0", CubeListBuilder.create()
                .texOffs(456, 92).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(461, 92).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(466, 92).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(471, 92).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(476, 92).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-3.99F, -0.3F, -3.99F));
        PartDefinition p_cc1 = p_crown_county.addOrReplaceChild("cc1", CubeListBuilder.create()
                .texOffs(481, 92).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(486, 92).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(491, 92).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(496, 92).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(501, 92).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(-1.995F, -0.3F, -3.99F));
        PartDefinition p_cc2 = p_crown_county.addOrReplaceChild("cc2", CubeListBuilder.create()
                .texOffs(506, 92).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(0, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(5, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(10, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(15, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(0F, -0.3F, -3.99F));
        PartDefinition p_cc3 = p_crown_county.addOrReplaceChild("cc3", CubeListBuilder.create()
                .texOffs(20, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(25, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(30, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(35, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(40, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(1.995F, -0.3F, -3.99F));
        PartDefinition p_cc4 = p_crown_county.addOrReplaceChild("cc4", CubeListBuilder.create()
                .texOffs(45, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(50, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(55, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(60, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(65, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offset(3.99F, -0.3F, -3.99F));
        PartDefinition p_cc5 = p_crown_county.addOrReplaceChild("cc5", CubeListBuilder.create()
                .texOffs(70, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(75, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(80, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(85, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(90, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc6 = p_crown_county.addOrReplaceChild("cc6", CubeListBuilder.create()
                .texOffs(95, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(100, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(105, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(110, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(115, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(0F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc7 = p_crown_county.addOrReplaceChild("cc7", CubeListBuilder.create()
                .texOffs(120, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(125, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(130, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(135, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(140, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cc8 = p_crown_county.addOrReplaceChild("cc8", CubeListBuilder.create()
                .texOffs(145, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(150, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(155, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(160, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(165, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc9 = p_crown_county.addOrReplaceChild("cc9", CubeListBuilder.create()
                .texOffs(170, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(175, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(180, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(185, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(190, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, -1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_cc10 = p_crown_county.addOrReplaceChild("cc10", CubeListBuilder.create()
                .texOffs(195, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(200, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(205, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(210, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(215, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(-3.99F, -0.3F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cc11 = p_crown_county.addOrReplaceChild("cc11", CubeListBuilder.create()
                .texOffs(220, 95).addBox(-0.5F, -0.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.05F, -0.28F))
                .texOffs(225, 95).addBox(-0.5F, -1.725F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.125F, -0.32F))
                .texOffs(230, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.2408F, -0.2008F))
                .texOffs(235, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2408F, -0.14F, -0.2408F))
                .texOffs(240, 95).addBox(-0.5F, -2.35F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2008F, -0.2008F, -0.14F)),
                PartPose.offsetAndRotation(3.99F, -0.3F, 1.33F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_march = p_head.addOrReplaceChild("crown_march", CubeListBuilder.create()
                .texOffs(239, 88).addBox(-4.5F, -0.5F, -4.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(260, 88).addBox(-4.5F, -0.5F, 3.295F, 9F, 1F, 1F, new CubeDeformation(-0.26F, 0F, -0.055F))
                .texOffs(299, 41).addBox(-4.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(316, 41).addBox(3.295F, -0.5F, -3.5F, 1F, 1F, 7F, new CubeDeformation(-0.055F, -0.011F, -0.15F))
                .texOffs(479, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(245, 95).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(250, 95).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(255, 95).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(260, 95).addBox(-2.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(265, 95).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(270, 95).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(275, 95).addBox(1.495F, -1.35F, -4.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(280, 95).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(285, 95).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(290, 95).addBox(-4.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(295, 95).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.2264F, -0.1864F))
                .texOffs(300, 95).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(305, 95).addBox(3.49F, -1.35F, 3.49F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.1864F, -0.12F))
                .texOffs(310, 95).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(315, 95).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(320, 95).addBox(3.49F, -1.35F, -1.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F))
                .texOffs(325, 95).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.12F, -0.1864F, -0.1864F))
                .texOffs(330, 95).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.2264F, -0.12F, -0.2264F))
                .texOffs(335, 95).addBox(3.49F, -1.35F, 0.83F, 1F, 1F, 1F, new CubeDeformation(-0.1864F, -0.2264F, -0.12F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cm0 = p_crown_march.addOrReplaceChild("cm0", CubeListBuilder.create()
                .texOffs(340, 95).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(129, 92).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(345, 95).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(350, 95).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(-3.99F, -0.4F, -3.99F));
        PartDefinition p_cm2 = p_crown_march.addOrReplaceChild("cm2", CubeListBuilder.create()
                .texOffs(355, 95).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(136, 92).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(360, 95).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(365, 95).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(0F, -0.4F, -3.99F));
        PartDefinition p_cm4 = p_crown_march.addOrReplaceChild("cm4", CubeListBuilder.create()
                .texOffs(370, 95).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(143, 92).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(375, 95).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(380, 95).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offset(3.99F, -0.4F, -3.99F));
        PartDefinition p_cm6 = p_crown_march.addOrReplaceChild("cm6", CubeListBuilder.create()
                .texOffs(385, 95).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(150, 92).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(390, 95).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(395, 95).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.4F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cm8 = p_crown_march.addOrReplaceChild("cm8", CubeListBuilder.create()
                .texOffs(400, 95).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(157, 92).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(405, 95).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(410, 95).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, -1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_cm10 = p_crown_march.addOrReplaceChild("cm10", CubeListBuilder.create()
                .texOffs(415, 95).addBox(-0.5F, -0.802F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.221F, -0.098F, -0.3F))
                .texOffs(164, 92).addBox(-1F, -1.6F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.016F, -0.26F))
                .texOffs(420, 95).addBox(-0.5F, -2.26F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1156F, -0.28F, -0.3F))
                .texOffs(425, 95).addBox(-0.5F, -2.656F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3264F, -0.28F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.4F, 1.33F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_principality = p_head.addOrReplaceChild("crown_principality", CubeListBuilder.create()
                .texOffs(160, 79).addBox(-4.5F, -1.025F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(181, 79).addBox(-4.5F, -1.025F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.425F, -0.055F))
                .texOffs(80, 31).addBox(-4.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(97, 31).addBox(3.295F, -1.025F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.436F, -0.15F))
                .texOffs(486, 79).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.31F, -0.31F))
                .texOffs(430, 95).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(218, 18).addBox(-4F, -2.25F, -4F, 8F, 2F, 8F, new CubeDeformation(-0.3F, -0.05F, -0.3F))
                .texOffs(135, 50).addBox(-3F, -3F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(382, 50).addBox(-0.5F, -3.7F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.18F, -0.2F, 0F))
                .texOffs(171, 92).addBox(-1F, -4.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.38F, -0.0536F, -0.0136F))
                .texOffs(289, 84).addBox(-0.5F, -5F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.0536F, -0.38F, -0.0536F))
                .texOffs(493, 79).addBox(-0.5F, -4.5F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.0136F, -0.0136F, -0.38F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cp0 = p_crown_principality.addOrReplaceChild("cp0", CubeListBuilder.create()
                .texOffs(435, 95).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(500, 79).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(440, 95).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(445, 95).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(-3.99F, -0.5F, -3.99F));
        PartDefinition p_cp1 = p_crown_principality.addOrReplaceChild("cp1", CubeListBuilder.create()
                .texOffs(450, 95).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(0, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(455, 95).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(460, 95).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(0F, -0.5F, -3.99F));
        PartDefinition p_cp2 = p_crown_principality.addOrReplaceChild("cp2", CubeListBuilder.create()
                .texOffs(465, 95).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(7, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(470, 95).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(475, 95).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offset(3.99F, -0.5F, -3.99F));
        PartDefinition p_cp3 = p_crown_principality.addOrReplaceChild("cp3", CubeListBuilder.create()
                .texOffs(480, 95).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(14, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(485, 95).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(490, 95).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp4 = p_crown_principality.addOrReplaceChild("cp4", CubeListBuilder.create()
                .texOffs(495, 95).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(21, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(500, 95).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(505, 95).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp5 = p_crown_principality.addOrReplaceChild("cp5", CubeListBuilder.create()
                .texOffs(0, 98).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(28, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(5, 98).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(10, 98).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cp6 = p_crown_principality.addOrReplaceChild("cp6", CubeListBuilder.create()
                .texOffs(15, 98).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(35, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(20, 98).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(25, 98).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.5F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cp7 = p_crown_principality.addOrReplaceChild("cp7", CubeListBuilder.create()
                .texOffs(30, 98).addBox(-0.5F, -0.866F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.185F, -0.034F, -0.3F))
                .texOffs(42, 84).addBox(-1F, -2.3F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.3F, -0.428F, -0.26F))
                .texOffs(35, 98).addBox(-0.5F, -2.58F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.066F, -0.24F, -0.3F))
                .texOffs(40, 98).addBox(-0.5F, -3.048F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.304F, -0.24F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.5F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_crown_duchy = p_head.addOrReplaceChild("crown_duchy", CubeListBuilder.create()
                .texOffs(479, 67).addBox(-5F, -1.1F, -4.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(0, 74).addBox(-5F, -1.1F, 2.92F, 10F, 2F, 2F, new CubeDeformation(-0.41F, -0.2F, -0.33F))
                .texOffs(42, 31).addBox(-4.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(61, 31).addBox(2.92F, -1.1F, -3.5F, 2F, 2F, 7F, new CubeDeformation(-0.33F, -0.211F, -0.25F))
                .texOffs(52, 18).addBox(-4F, -3F, -4F, 8F, 3F, 8F, new CubeDeformation(-0.3F, -0.4F, -0.3F))
                .texOffs(0, 41).addBox(-3F, -3.95F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.2F, -0.45F, -0.2F))
                .texOffs(178, 92).addBox(-1F, -4.9F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.068F, -0.068F))
                .texOffs(294, 84).addBox(-0.5F, -5.4F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.028F, -0.4F, -0.028F))
                .texOffs(49, 84).addBox(-0.5F, -4.9F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.068F, -0.028F, -0.4F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_cd0 = p_crown_duchy.addOrReplaceChild("cd0", CubeListBuilder.create()
                .texOffs(299, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(56, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(45, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(50, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(-3.99F, -0.8F, -3.99F));
        PartDefinition p_cd1 = p_crown_duchy.addOrReplaceChild("cd1", CubeListBuilder.create()
                .texOffs(304, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(63, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(55, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(60, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F))
                .texOffs(65, 98).addBox(-0.5F, -2.05F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.16F, -0.15F, -0.375F)),
                PartPose.offset(0F, -0.8F, -3.99F));
        PartDefinition p_cd2 = p_crown_duchy.addOrReplaceChild("cd2", CubeListBuilder.create()
                .texOffs(309, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(70, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(70, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(75, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offset(3.99F, -0.8F, -3.99F));
        PartDefinition p_cd3 = p_crown_duchy.addOrReplaceChild("cd3", CubeListBuilder.create()
                .texOffs(314, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(77, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(80, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(85, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd4 = p_crown_duchy.addOrReplaceChild("cd4", CubeListBuilder.create()
                .texOffs(319, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(84, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(90, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(95, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(0F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd5 = p_crown_duchy.addOrReplaceChild("cd5", CubeListBuilder.create()
                .texOffs(324, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(91, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(100, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(105, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_cd6 = p_crown_duchy.addOrReplaceChild("cd6", CubeListBuilder.create()
                .texOffs(329, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(98, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(110, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(115, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -0.8F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_cd7 = p_crown_duchy.addOrReplaceChild("cd7", CubeListBuilder.create()
                .texOffs(334, 84).addBox(-0.5F, -1.414F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.149F, -0.486F, -0.3F))
                .texOffs(105, 84).addBox(-1F, -2.45F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.22F, -0.362F, -0.26F))
                .texOffs(120, 98).addBox(-0.5F, -2.82F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0164F, -0.21F, -0.3F))
                .texOffs(125, 98).addBox(-0.5F, -3.342F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.2816F, -0.21F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -0.8F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_cd_arch0 = p_crown_duchy.addOrReplaceChild("cd_arch0", CubeListBuilder.create()
                .texOffs(397, 50).addBox(-0.5F, -4.2F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.2F, -0.1F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_cd_arch1 = p_crown_duchy.addOrReplaceChild("cd_arch1", CubeListBuilder.create()
                .texOffs(412, 50).addBox(-0.5F, -4.19F, -3F, 1F, 1F, 6F, new CubeDeformation(-0.2F, -0.19F, -0.1F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_crown_kingdom = p_head.addOrReplaceChild("crown_kingdom", CubeListBuilder.create()
                .texOffs(202, 79).addBox(-4.5F, -1.25F, -4.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(223, 79).addBox(-4.5F, -1.25F, 3.295F, 9F, 2F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.055F))
                .texOffs(114, 31).addBox(-4.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(131, 31).addBox(3.295F, -1.25F, -3.5F, 1F, 2F, 7F, new CubeDeformation(-0.055F, -0.161F, -0.15F))
                .texOffs(68, 79).addBox(-4.5F, -1.725F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(91, 79).addBox(-4.5F, -1.725F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(155, 41).addBox(-4.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(174, 41).addBox(2.83F, -1.725F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(114, 79).addBox(-4.5F, 0.125F, -4.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(137, 79).addBox(-4.5F, 0.125F, 2.83F, 9F, 1F, 2F, new CubeDeformation(-0.14F, -0.375F, -0.47F))
                .texOffs(193, 41).addBox(-4.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(212, 41).addBox(2.83F, 0.125F, -3.5F, 2F, 1F, 7F, new CubeDeformation(-0.47F, -0.386F, -0.2F))
                .texOffs(112, 84).addBox(-1F, -1.1F, -4.83F, 2F, 2F, 1F, new CubeDeformation(-0.25F, -0.35F, -0.31F))
                .texOffs(130, 98).addBox(-0.5F, -0.6F, -5.09F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.15F, -0.35F))
                .texOffs(135, 98).addBox(-4.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(140, 98).addBox(3.815F, -0.75F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.325F, -0.15F, -0.15F))
                .texOffs(401, 18).addBox(-3.5F, -2.8F, -3.5F, 7F, 2F, 7F)
                .texOffs(177, 74).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.4384F, -0.4384F))
                .texOffs(186, 74).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.3984F, -0.22F, -0.3984F))
                .texOffs(195, 74).addBox(-1F, -6.7F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4384F, -0.3984F, -0.22F))
                .texOffs(145, 98).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.08F, -0.1976F, -0.1576F))
                .texOffs(150, 98).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1976F, -0.08F, -0.1976F))
                .texOffs(155, 98).addBox(-0.5F, -7.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.1576F, -0.1576F, -0.08F)),
                PartPose.offset(0F, -6.35F, 0F));
        PartDefinition p_ck0 = p_crown_kingdom.addOrReplaceChild("ck0", CubeListBuilder.create()
                .texOffs(160, 98).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(119, 84).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(165, 98).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(170, 98).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(-3.99F, -1.1F, -3.99F));
        PartDefinition p_ck1 = p_crown_kingdom.addOrReplaceChild("ck1", CubeListBuilder.create()
                .texOffs(339, 84).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(126, 84).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(185, 92).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(175, 98).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(180, 98).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offset(0F, -1.1F, -3.99F));
        PartDefinition p_ck2 = p_crown_kingdom.addOrReplaceChild("ck2", CubeListBuilder.create()
                .texOffs(185, 98).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(133, 84).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(190, 98).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(195, 98).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offset(3.99F, -1.1F, -3.99F));
        PartDefinition p_ck3 = p_crown_kingdom.addOrReplaceChild("ck3", CubeListBuilder.create()
                .texOffs(200, 98).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(140, 84).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(205, 98).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(210, 98).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck4 = p_crown_kingdom.addOrReplaceChild("ck4", CubeListBuilder.create()
                .texOffs(344, 84).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(147, 84).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(192, 92).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(215, 98).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(220, 98).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(0F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck5 = p_crown_kingdom.addOrReplaceChild("ck5", CubeListBuilder.create()
                .texOffs(225, 98).addBox(-0.5F, -0.85F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.203F, -0.05F, -0.3F))
                .texOffs(154, 84).addBox(-1F, -2.25F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.34F, -0.45F, -0.26F))
                .texOffs(230, 98).addBox(-0.5F, -2.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0908F, -0.25F, -0.3F))
                .texOffs(235, 98).addBox(-0.5F, -2.95F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3152F, -0.25F, -0.34F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 3.99F, 0F, 3.1416F, 0F));
        PartDefinition p_ck6 = p_crown_kingdom.addOrReplaceChild("ck6", CubeListBuilder.create()
                .texOffs(349, 84).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(161, 84).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(199, 92).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(240, 98).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(245, 98).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(-3.99F, -1.1F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck7 = p_crown_kingdom.addOrReplaceChild("ck7", CubeListBuilder.create()
                .texOffs(354, 84).addBox(-0.5F, -1.526F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.095F, -0.374F, -0.3F))
                .texOffs(168, 84).addBox(-1F, -2.8F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.1F, -0.208F, -0.26F))
                .texOffs(206, 92).addBox(-1F, -3.38F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.442F, -0.14F, -0.3F))
                .texOffs(250, 98).addBox(-0.5F, -4.028F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.248F, -0.14F, -0.34F))
                .texOffs(255, 98).addBox(-0.5F, -2.35F, -0.825F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.375F)),
                PartPose.offsetAndRotation(3.99F, -1.1F, 0F, 0F, -1.5708F, 0F));
        PartDefinition p_ck_arch0a = p_crown_kingdom.addOrReplaceChild("ck_arch0a", CubeListBuilder.create()
                .texOffs(204, 74).addBox(-0.5F, -0.575F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0a2 = p_ck_arch0a.addOrReplaceChild("ck_arch0a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0a1 = p_ck_arch0a.addOrReplaceChild("ck_arch0a1", CubeListBuilder.create()
                .texOffs(213, 74).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch0b = p_crown_kingdom.addOrReplaceChild("ck_arch0b", CubeListBuilder.create()
                .texOffs(222, 74).addBox(-0.5F, -0.575F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.225F, -0.4F)),
                PartPose.offset(0F, -4.9F, 0F));
        PartDefinition p_ck_arch0b2 = p_ck_arch0b.addOrReplaceChild("ck_arch0b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch0b1 = p_ck_arch0b.addOrReplaceChild("ck_arch0b1", CubeListBuilder.create()
                .texOffs(231, 74).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1a = p_crown_kingdom.addOrReplaceChild("ck_arch1a", CubeListBuilder.create()
                .texOffs(240, 74).addBox(-0.5F, -0.565F, -2.6F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1a2 = p_ck_arch1a.addOrReplaceChild("ck_arch1a2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, -3.9F, 0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1a1 = p_ck_arch1a.addOrReplaceChild("ck_arch1a1", CubeListBuilder.create()
                .texOffs(249, 74).addBox(-0.5F, -0.5F, -2.7F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, -2.1F, 0.5934F, 0F, 0F));
        PartDefinition p_ck_arch1b = p_crown_kingdom.addOrReplaceChild("ck_arch1b", CubeListBuilder.create()
                .texOffs(258, 74).addBox(-0.5F, -0.565F, -0.4F, 1F, 1F, 3F, new CubeDeformation(-0.18F, -0.235F, -0.4F)),
                PartPose.offsetAndRotation(0F, -4.9F, 0F, 0F, 1.5708F, 0F));
        PartDefinition p_ck_arch1b2 = p_ck_arch1b.addOrReplaceChild("ck_arch1b2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 0F, 3.9F, -0.4189F, 0F, 0F));
        PartDefinition p_ck_arch1b1 = p_ck_arch1b.addOrReplaceChild("ck_arch1b1", CubeListBuilder.create()
                .texOffs(267, 74).addBox(-0.5F, -0.5F, -0.3F, 1F, 1F, 3F, new CubeDeformation(-0.19F, -0.23F, -0.3F)),
                PartPose.offsetAndRotation(0F, -0.08F, 2.1F, -0.5934F, 0F, 0F));
        PartDefinition p_hood = p_head.addOrReplaceChild("hood", CubeListBuilder.create()
                .texOffs(251, 18).addBox(-4F, -8.65F, -3.8F, 8F, 2F, 8F, new CubeDeformation(-0.15F, -0.25F, -0.2F))
                .texOffs(160, 50).addBox(-3F, -9.1F, -2.4F, 6F, 1F, 6F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(0, 0).addBox(-4.1F, -7.95F, -3.7F, 1F, 9F, 8F, new CubeDeformation(-0.05F, -0.31F, -0.26F))
                .texOffs(276, 74).addBox(-4.3F, -7.4F, -4.75F, 2F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.45F))
                .texOffs(77, 59).addBox(-4.55F, -5.6F, -4.1F, 2F, 6F, 1F, new CubeDeformation(-0.45F, 0F, 0F))
                .texOffs(19, 0).addBox(3.1F, -7.95F, -3.7F, 1F, 9F, 8F, new CubeDeformation(-0.05F, -0.31F, -0.26F))
                .texOffs(285, 74).addBox(2.3F, -7.4F, -4.75F, 2F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.45F))
                .texOffs(84, 59).addBox(2.55F, -5.6F, -4.1F, 2F, 6F, 1F, new CubeDeformation(-0.45F, 0F, 0F))
                .texOffs(137, 18).addBox(-4F, -7.9F, 2.7F, 8F, 9F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.4F))
                .texOffs(48, 74).addBox(-3.5F, -8.5F, -4.9F, 7F, 2F, 2F, new CubeDeformation(-0.1F, -0.36F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_hood_tip = p_hood.addOrReplaceChild("hood_tip", CubeListBuilder.create()
                .texOffs(395, 59).addBox(-2.5F, -1.2F, -0.6F, 5F, 4F, 2F, new CubeDeformation(-0.3F, -0.2F, 0F))
                .texOffs(473, 59).addBox(-1.5F, 0F, 0.5F, 3F, 4F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(0F, -7.6F, 3.8F, -0.4887F, 0F, 0F));
        PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create()
                .texOffs(307, 18).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.32F)),
                PartPose.offsetAndRotation(-5.4F, -5.7F, 0F, 0F, 0F, 0.1222F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create()
                .texOffs(178, 31).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.22F))
                .texOffs(333, 41).addBox(-2F, 1.35F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.05F, -0.45F, -0.05F))
                .texOffs(216, 59).addBox(-2.5F, 2.15F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(237, 59).addBox(-2.5F, 3.65F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.25F, -0.45F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create()
                .texOffs(423, 59).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.04F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_r = p_hand_r.addOrReplaceChild("weapon_r", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_falchion = p_weapon_r.addOrReplaceChild("falchion", CubeListBuilder.create()
                .texOffs(91, 59).addBox(-0.5F, -2.95F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.148F, -0.45F, -0.148F))
                .texOffs(14, 67).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.0872F, -0.3F, -0.0872F))
                .texOffs(175, 84).addBox(-0.5F, -3.25F, -1.05F, 1F, 1F, 2F, new CubeDeformation(-0.08F, -0.15F, -0.05F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_falchion_o = p_falchion.addOrReplaceChild("falchion_o", CubeListBuilder.create()
                .texOffs(96, 59).addBox(-0.5F, -2.95F, -0.5F, 1F, 6F, 1F, new CubeDeformation(-0.148F, -0.462F, -0.148F))
                .texOffs(19, 67).addBox(-0.5F, -2.5F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.0872F, -0.312F, -0.0872F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_falchion_w209 = p_falchion.addOrReplaceChild("falchion_w209", CubeListBuilder.create()
                .texOffs(262, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, -1.8857F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_falchion_w210 = p_falchion.addOrReplaceChild("falchion_w210", CubeListBuilder.create()
                .texOffs(271, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, -1.2571F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_falchion_w211 = p_falchion.addOrReplaceChild("falchion_w211", CubeListBuilder.create()
                .texOffs(280, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, -0.6286F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_falchion_w212 = p_falchion.addOrReplaceChild("falchion_w212", CubeListBuilder.create()
                .texOffs(289, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_falchion_w213 = p_falchion.addOrReplaceChild("falchion_w213", CubeListBuilder.create()
                .texOffs(298, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, 0.6286F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_falchion_w214 = p_falchion.addOrReplaceChild("falchion_w214", CubeListBuilder.create()
                .texOffs(307, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, 1.2571F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_falchion_w215 = p_falchion.addOrReplaceChild("falchion_w215", CubeListBuilder.create()
                .texOffs(316, 79).addBox(-1F, -0.5F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.472F, -0.284F, -0.472F)),
                PartPose.offsetAndRotation(0F, 1.8857F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_fpommel = p_falchion.addOrReplaceChild("fpommel", CubeListBuilder.create()
                .texOffs(294, 74).addBox(-1F, -0.55F, -1.05F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.35F, -0.35F))
                .texOffs(260, 98).addBox(-0.5F, 0.225F, -1.55F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.225F, -0.05F))
                .texOffs(265, 98).addBox(-0.92F, 0.75F, -0.25F, 1F, 1F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.25F))
                .texOffs(270, 98).addBox(-0.08F, 0.75F, -0.25F, 1F, 1F, 1F, new CubeDeformation(-0.26F, -0.15F, -0.25F)),
                PartPose.offsetAndRotation(0F, 2.7F, 0.1F, -0.3142F, 0F, 0F));
        PartDefinition p_fquill_a = p_falchion.addOrReplaceChild("fquill_a", CubeListBuilder.create()
                .texOffs(182, 84).addBox(-0.5F, -0.5F, -1.8F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.22F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.75F, -0.8F, 0.4189F, 0F, 0F));
        PartDefinition p_fquill2_a = p_fquill_a.addOrReplaceChild("fquill2_a", CubeListBuilder.create()
                .texOffs(189, 84).addBox(-0.5F, -0.5F, -1.65F, 1F, 1F, 2F, new CubeDeformation(-0.26F, -0.26F, -0.35F))
                .texOffs(275, 98).addBox(-0.5F, -0.5F, -1.925F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.14F, -0.175F)),
                PartPose.offsetAndRotation(0F, 0F, -1.5F, 0.5236F, 0F, 0F));
        PartDefinition p_fquill_b = p_falchion.addOrReplaceChild("fquill_b", CubeListBuilder.create()
                .texOffs(196, 84).addBox(-0.5F, -0.5F, -0.2F, 1F, 1F, 2F, new CubeDeformation(-0.2F, -0.22F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.75F, 0.8F, 0.4189F, 0F, 0F));
        PartDefinition p_fquill2_b = p_fquill_b.addOrReplaceChild("fquill2_b", CubeListBuilder.create()
                .texOffs(203, 84).addBox(-0.5F, -0.5F, -0.35F, 1F, 1F, 2F, new CubeDeformation(-0.26F, -0.26F, -0.35F))
                .texOffs(280, 98).addBox(-0.5F, -0.5F, 0.925F, 1F, 1F, 1F, new CubeDeformation(-0.14F, -0.14F, -0.175F)),
                PartPose.offsetAndRotation(0F, 0F, 1.5F, 0.5236F, 0F, 0F));
        PartDefinition p_fblade0 = p_falchion.addOrReplaceChild("fblade0", CubeListBuilder.create()
                .texOffs(359, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.3F, -0.1264F, -0.32F))
                .texOffs(364, 84).addBox(-0.5F, -1.8536F, -0.6345F, 1F, 2F, 1F, new CubeDeformation(-0.37F, -0.1264F, -0.0455F))
                .texOffs(369, 84).addBox(-0.5F, -1.8536F, -1.2505F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.1264F, -0.3005F)),
                PartPose.offsetAndRotation(0F, -3F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_fblade1 = p_fblade0.addOrReplaceChild("fblade1", CubeListBuilder.create()
                .texOffs(374, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.301F, -0.1264F, -0.32F))
                .texOffs(379, 84).addBox(-0.5F, -1.8536F, -0.6345F, 1F, 2F, 1F, new CubeDeformation(-0.366F, -0.1264F, -0.0455F))
                .texOffs(384, 84).addBox(-0.5F, -1.8536F, -1.2505F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.1264F, -0.3005F))
                .texOffs(389, 84).addBox(-0.5F, -1.8536F, -0.39F, 1F, 2F, 1F, new CubeDeformation(-0.336F, -0.0864F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade2 = p_fblade1.addOrReplaceChild("fblade2", CubeListBuilder.create()
                .texOffs(394, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.31F, -0.1264F, -0.32F))
                .texOffs(399, 84).addBox(-0.5F, -1.8536F, -0.6345F, 1F, 2F, 1F, new CubeDeformation(-0.37F, -0.1264F, -0.0455F))
                .texOffs(404, 84).addBox(-0.5F, -1.8536F, -1.2505F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.1264F, -0.3005F))
                .texOffs(409, 84).addBox(-0.5F, -1.8536F, -0.39F, 1F, 2F, 1F, new CubeDeformation(-0.34F, -0.0864F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade3 = p_fblade2.addOrReplaceChild("fblade3", CubeListBuilder.create()
                .texOffs(414, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.311F, -0.1264F, -0.32F))
                .texOffs(419, 84).addBox(-0.5F, -1.8536F, -0.6734F, 1F, 2F, 1F, new CubeDeformation(-0.366F, -0.1264F, -0.0066F))
                .texOffs(424, 84).addBox(-0.5F, -1.8536F, -1.3495F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.1264F, -0.2742F))
                .texOffs(429, 84).addBox(-0.5F, -1.8536F, -0.39F, 1F, 2F, 1F, new CubeDeformation(-0.336F, -0.0864F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade4 = p_fblade3.addOrReplaceChild("fblade4", CubeListBuilder.create()
                .texOffs(434, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.32F, -0.1264F, -0.32F))
                .texOffs(504, 74).addBox(-0.5F, -1.8536F, -1.2302F, 1F, 2F, 2F, new CubeDeformation(-0.37F, -0.1264F, -0.4498F))
                .texOffs(439, 84).addBox(-0.5F, -1.8536F, -1.4944F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.1264F, -0.2357F))
                .texOffs(444, 84).addBox(-0.5F, -1.8536F, -0.39F, 1F, 2F, 1F, new CubeDeformation(-0.34F, -0.0864F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade5 = p_fblade4.addOrReplaceChild("fblade5", CubeListBuilder.create()
                .texOffs(449, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.321F, -0.1264F, -0.32F))
                .texOffs(0, 79).addBox(-0.5F, -1.8536F, -1.2966F, 1F, 2F, 2F, new CubeDeformation(-0.366F, -0.1264F, -0.3834F))
                .texOffs(454, 84).addBox(-0.5F, -1.8536F, -1.6637F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.1264F, -0.1907F))
                .texOffs(459, 84).addBox(-0.5F, -1.8536F, -0.39F, 1F, 2F, 1F, new CubeDeformation(-0.336F, -0.0864F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade6 = p_fblade5.addOrReplaceChild("fblade6", CubeListBuilder.create()
                .texOffs(464, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.33F, -0.1264F, -0.32F))
                .texOffs(7, 79).addBox(-0.5F, -1.8536F, -1.3701F, 1F, 2F, 2F, new CubeDeformation(-0.37F, -0.1264F, -0.3099F))
                .texOffs(469, 84).addBox(-0.5F, -1.8536F, -1.851F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.1264F, -0.1409F))
                .texOffs(474, 84).addBox(-0.5F, -1.8536F, -0.39F, 1F, 2F, 1F, new CubeDeformation(-0.34F, -0.0864F, -0.39F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade7 = p_fblade6.addOrReplaceChild("fblade7", CubeListBuilder.create()
                .texOffs(479, 84).addBox(-0.5F, -1.8536F, -0.06F, 1F, 2F, 1F, new CubeDeformation(-0.331F, -0.1264F, -0.32F))
                .texOffs(14, 79).addBox(-0.5F, -1.8536F, -1.4495F, 1F, 2F, 2F, new CubeDeformation(-0.366F, -0.1264F, -0.2305F))
                .texOffs(484, 84).addBox(-0.5F, -1.8536F, -2.0531F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.1264F, -0.0871F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade8 = p_fblade7.addOrReplaceChild("fblade8", CubeListBuilder.create()
                .texOffs(489, 84).addBox(-0.5F, -1.8536F, -0.5331F, 1F, 2F, 1F, new CubeDeformation(-0.34F, -0.1264F, -0.32F))
                .texOffs(21, 79).addBox(-0.5F, -1.8536F, -1.7275F, 1F, 2F, 2F, new CubeDeformation(-0.37F, -0.1264F, -0.4255F))
                .texOffs(494, 84).addBox(-0.5F, -1.8536F, -2.159F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.1264F, -0.059F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade9 = p_fblade8.addOrReplaceChild("fblade9", CubeListBuilder.create()
                .texOffs(499, 84).addBox(-0.5F, -1.8536F, -1.3215F, 1F, 2F, 1F, new CubeDeformation(-0.341F, -0.1264F, -0.32F))
                .texOffs(504, 84).addBox(-0.5F, -1.8536F, -1.6218F, 1F, 2F, 1F, new CubeDeformation(-0.366F, -0.1264F, -0.3198F))
                .texOffs(0, 88).addBox(-0.5F, -1.8536F, -2.159F, 1F, 2F, 1F, new CubeDeformation(-0.441F, -0.1264F, -0.059F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_fblade10 = p_fblade9.addOrReplaceChild("fblade10", CubeListBuilder.create()
                .texOffs(5, 88).addBox(-0.5F, -1.8536F, -2.11F, 1F, 2F, 1F, new CubeDeformation(-0.35F, -0.1264F, -0.32F))
                .texOffs(10, 88).addBox(-0.5F, -1.8536F, -1.8825F, 1F, 2F, 1F, new CubeDeformation(-0.445F, -0.1264F, -0.1325F)),
                PartPose.offsetAndRotation(0F, -1.6973F, 0F, -0.014F, 0F, 0F));
        PartDefinition p_sleeve3_r = p_arm_r.addOrReplaceChild("sleeve3_r", CubeListBuilder.create()
                .texOffs(454, 0).addBox(-2.5F, -2F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.45F, -0.4F, -0.45F))
                .texOffs(258, 59).addBox(-2.5F, 4F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_wrap_arm = p_arm_r.addOrReplaceChild("wrap_arm", CubeListBuilder.create()
                .texOffs(265, 50).addBox(-2F, 0.7F, -2F, 4F, 3F, 4F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create()
                .texOffs(320, 18).addBox(-1.5F, -1.5F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.32F)),
                PartPose.offsetAndRotation(5.4F, -5.7F, 0F, 0F, 0F, -0.1222F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create()
                .texOffs(191, 31).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.22F))
                .texOffs(350, 41).addBox(-2F, 1.35F, -2F, 4F, 4F, 4F, new CubeDeformation(-0.05F, -0.45F, -0.05F))
                .texOffs(279, 59).addBox(-2.5F, 2.15F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.25F, -0.45F))
                .texOffs(300, 59).addBox(-2.5F, 3.65F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.45F, -0.25F, -0.45F)),
                PartPose.offset(0F, 5.8F, 0F));
        PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create()
                .texOffs(436, 59).addBox(-1.5F, 0F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0.04F)),
                PartPose.offset(0F, 5.4F, 0F));
        PartDefinition p_weapon_l = p_hand_l.addOrReplaceChild("weapon_l", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 1.5F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_crossbow = p_weapon_l.addOrReplaceChild("crossbow", CubeListBuilder.create()
                .texOffs(449, 59).addBox(-1F, -1.05F, -2.05F, 2F, 2F, 4F, new CubeDeformation(-0.48F, -0.2F, -0.15F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 1.5708F, 0F, 0F));
        PartDefinition p_crossbow_top = p_crossbow.addOrReplaceChild("crossbow_top", CubeListBuilder.create()
                .texOffs(45, 18).addBox(-1F, -7.6F, 0.5F, 2F, 11F, 1F, new CubeDeformation(-0.45F, -0.4F, 0F))
                .texOffs(359, 18).addBox(-0.5F, -7.8F, 1.075F, 1F, 9F, 1F, new CubeDeformation(-0.08F, -0.2F, -0.325F))
                .texOffs(303, 74).addBox(-1F, 2F, -0.05F, 2F, 2F, 2F, new CubeDeformation(-0.38F, -0.4F, -0.25F))
                .texOffs(312, 74).addBox(-1F, -8.15F, 0.1F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.2F))
                .texOffs(210, 84).addBox(-0.5F, -2.15F, -1.1F, 1F, 1F, 2F, new CubeDeformation(-0.34F, -0.25F, -0.4F))
                .texOffs(285, 98).addBox(-0.5F, -1.05F, 1.325F, 1F, 1F, 1F, new CubeDeformation(-0.18F, -0.15F, -0.175F)),
                PartPose.offset(0F, 0F, 1.15F));
        PartDefinition p_limb_r0 = p_crossbow_top.addOrReplaceChild("limb_r0", CubeListBuilder.create()
                .texOffs(503, 88).addBox(-2.51F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.39F, -0.2F, -0.16F)),
                PartPose.offsetAndRotation(-0.5F, -7.1F, 1.2F, 0F, 0F, -0.1047F));
        PartDefinition p_limb_r1 = p_limb_r0.addOrReplaceChild("limb_r1", CubeListBuilder.create()
                .texOffs(0, 92).addBox(-2.46F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.44F, -0.25F, -0.21F)),
                PartPose.offsetAndRotation(-1.95F, 0F, 0F, 0F, 0F, -0.2793F));
        PartDefinition p_limb_r2 = p_limb_r1.addOrReplaceChild("limb_r2", CubeListBuilder.create()
                .texOffs(213, 92).addBox(-1.81F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.09F, -0.3F, -0.26F)),
                PartPose.offsetAndRotation(-1.65F, 0F, 0F, 0F, 0F, -0.3142F));
        PartDefinition p_string_r = p_crossbow_top.addOrReplaceChild("string_r", CubeListBuilder.create()
                .texOffs(298, 88).addBox(-6.7F, -0.5F, -0.5F, 7F, 1F, 1F, new CubeDeformation(-0.4F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(0F, -0.6F, 1.85F, 0F, 0F, 0.7679F));
        PartDefinition p_limb_l0 = p_crossbow_top.addOrReplaceChild("limb_l0", CubeListBuilder.create()
                .texOffs(9, 92).addBox(-0.49F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.39F, -0.2F, -0.16F)),
                PartPose.offsetAndRotation(0.5F, -7.1F, 1.2F, 0F, 0F, 0.1047F));
        PartDefinition p_limb_l1 = p_limb_l0.addOrReplaceChild("limb_l1", CubeListBuilder.create()
                .texOffs(18, 92).addBox(-0.54F, -0.5F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.44F, -0.25F, -0.21F)),
                PartPose.offsetAndRotation(1.95F, 0F, 0F, 0F, 0F, 0.2793F));
        PartDefinition p_limb_l2 = p_limb_l1.addOrReplaceChild("limb_l2", CubeListBuilder.create()
                .texOffs(220, 92).addBox(-0.19F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.09F, -0.3F, -0.26F)),
                PartPose.offsetAndRotation(1.65F, 0F, 0F, 0F, 0F, 0.3142F));
        PartDefinition p_string_l = p_crossbow_top.addOrReplaceChild("string_l", CubeListBuilder.create()
                .texOffs(315, 88).addBox(-0.3F, -0.5F, -0.5F, 7F, 1F, 1F, new CubeDeformation(-0.4F, -0.43F, -0.43F)),
                PartPose.offsetAndRotation(0F, -0.6F, 1.85F, 0F, 0F, -0.7679F));
        PartDefinition p_bolt = p_crossbow_top.addOrReplaceChild("bolt", CubeListBuilder.create()
                .texOffs(244, 31).addBox(-0.5F, -8.6F, 1.45F, 1F, 8F, 1F, new CubeDeformation(-0.33F, -0.2F, -0.33F))
                .texOffs(290, 98).addBox(-0.5F, -9.15F, 1.45F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.15F, -0.25F))
                .texOffs(295, 98).addBox(-0.5F, -9.85F, 1.45F, 1F, 1F, 1F, new CubeDeformation(-0.36F, -0.05F, -0.36F))
                .texOffs(15, 88).addBox(-0.5F, -2.9F, 1.45F, 1F, 2F, 1F, new CubeDeformation(-0.08F, -0.3F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_knife = p_weapon_l.addOrReplaceChild("knife", CubeListBuilder.create()
                .texOffs(24, 67).addBox(-0.5F, -2.45F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.164F, -0.25F, -0.164F))
                .texOffs(469, 67).addBox(-0.5F, -2F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1147F, 0F, -0.1147F))
                .texOffs(217, 84).addBox(-0.5F, 2.05F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2398F, -0.15F, -0.3718F))
                .texOffs(227, 92).addBox(-1F, 2.05F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3718F, -0.162F, -0.2398F))
                .texOffs(321, 74).addBox(-0.5F, -3F, -1.55F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.2F, -0.45F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_knife_o = p_knife.addOrReplaceChild("knife_o", CubeListBuilder.create()
                .texOffs(29, 67).addBox(-0.5F, -2.45F, -0.5F, 1F, 5F, 1F, new CubeDeformation(-0.164F, -0.262F, -0.164F))
                .texOffs(474, 67).addBox(-0.5F, -2F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.1147F, -0.012F, -0.1147F))
                .texOffs(224, 84).addBox(-0.5F, 2.05F, -1F, 1F, 1F, 2F, new CubeDeformation(-0.2398F, -0.174F, -0.3718F))
                .texOffs(234, 92).addBox(-1F, 2.05F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.3718F, -0.186F, -0.2398F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_knife_w245 = p_knife.addOrReplaceChild("knife_w245", CubeListBuilder.create()
                .texOffs(300, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, -1.7143F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_knife_w246 = p_knife.addOrReplaceChild("knife_w246", CubeListBuilder.create()
                .texOffs(305, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, -1.1429F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_knife_w247 = p_knife.addOrReplaceChild("knife_w247", CubeListBuilder.create()
                .texOffs(310, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, -0.5714F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_knife_w248 = p_knife.addOrReplaceChild("knife_w248", CubeListBuilder.create()
                .texOffs(315, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_knife_w249 = p_knife.addOrReplaceChild("knife_w249", CubeListBuilder.create()
                .texOffs(320, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, 0.5714F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_knife_w250 = p_knife.addOrReplaceChild("knife_w250", CubeListBuilder.create()
                .texOffs(325, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, 1.1429F, 0F, 0F, 0.7854F, 0.1571F));
        PartDefinition p_knife_w251 = p_knife.addOrReplaceChild("knife_w251", CubeListBuilder.create()
                .texOffs(330, 98).addBox(-0.5F, -0.5F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.0072F, -0.284F, -0.0072F)),
                PartPose.offsetAndRotation(0F, 1.7143F, 0F, 0F, 0F, -0.1571F));
        PartDefinition p_kblade0 = p_knife.addOrReplaceChild("kblade0", CubeListBuilder.create()
                .texOffs(20, 88).addBox(-0.5F, -1.7329F, -0.22F, 1F, 2F, 1F, new CubeDeformation(-0.35F, -0.2471F, -0.36F))
                .texOffs(25, 88).addBox(-0.5F, -1.7329F, -0.658F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.2471F, -0.142F))
                .texOffs(30, 88).addBox(-0.5F, -1.7329F, -1.1665F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.2471F, -0.3065F)),
                PartPose.offsetAndRotation(0F, -2.7F, 0F, 0.0087F, 0F, 0F));
        PartDefinition p_kblade1 = p_kblade0.addOrReplaceChild("kblade1", CubeListBuilder.create()
                .texOffs(35, 88).addBox(-0.5F, -1.7329F, -0.241F, 1F, 2F, 1F, new CubeDeformation(-0.346F, -0.2471F, -0.36F))
                .texOffs(40, 88).addBox(-0.5F, -1.7329F, -0.6578F, 1F, 2F, 1F, new CubeDeformation(-0.396F, -0.2471F, -0.1633F))
                .texOffs(45, 88).addBox(-0.5F, -1.7329F, -1.1387F, 1F, 2F, 1F, new CubeDeformation(-0.446F, -0.2471F, -0.3146F)),
                PartPose.offsetAndRotation(0F, -1.4557F, 0F, -0.0279F, 0F, 0F));
        PartDefinition p_kblade2 = p_kblade1.addOrReplaceChild("kblade2", CubeListBuilder.create()
                .texOffs(50, 88).addBox(-0.5F, -1.7329F, -0.262F, 1F, 2F, 1F, new CubeDeformation(-0.35F, -0.2471F, -0.36F))
                .texOffs(55, 88).addBox(-0.5F, -1.7329F, -0.6575F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.2471F, -0.1845F))
                .texOffs(60, 88).addBox(-0.5F, -1.7329F, -1.111F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.2471F, -0.3226F)),
                PartPose.offsetAndRotation(0F, -1.4557F, 0F, -0.0279F, 0F, 0F));
        PartDefinition p_kblade3 = p_kblade2.addOrReplaceChild("kblade3", CubeListBuilder.create()
                .texOffs(65, 88).addBox(-0.5F, -1.7329F, -0.283F, 1F, 2F, 1F, new CubeDeformation(-0.346F, -0.2471F, -0.36F))
                .texOffs(70, 88).addBox(-0.5F, -1.7329F, -0.6573F, 1F, 2F, 1F, new CubeDeformation(-0.396F, -0.2471F, -0.2058F))
                .texOffs(75, 88).addBox(-0.5F, -1.7329F, -1.0832F, 1F, 2F, 1F, new CubeDeformation(-0.446F, -0.2471F, -0.3307F)),
                PartPose.offsetAndRotation(0F, -1.4557F, 0F, -0.0279F, 0F, 0F));
        PartDefinition p_kblade4 = p_kblade3.addOrReplaceChild("kblade4", CubeListBuilder.create()
                .texOffs(80, 88).addBox(-0.5F, -1.7329F, -0.304F, 1F, 2F, 1F, new CubeDeformation(-0.35F, -0.2471F, -0.36F))
                .texOffs(85, 88).addBox(-0.5F, -1.7329F, -0.657F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.2471F, -0.227F))
                .texOffs(90, 88).addBox(-0.5F, -1.7329F, -1.0554F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.2471F, -0.3387F)),
                PartPose.offsetAndRotation(0F, -1.4557F, 0F, -0.0279F, 0F, 0F));
        PartDefinition p_kblade5 = p_kblade4.addOrReplaceChild("kblade5", CubeListBuilder.create()
                .texOffs(95, 88).addBox(-0.5F, -1.7329F, -0.325F, 1F, 2F, 1F, new CubeDeformation(-0.346F, -0.2471F, -0.36F))
                .texOffs(100, 88).addBox(-0.5F, -1.7329F, -0.6567F, 1F, 2F, 1F, new CubeDeformation(-0.396F, -0.2471F, -0.2483F))
                .texOffs(105, 88).addBox(-0.5F, -1.7329F, -1.0276F, 1F, 2F, 1F, new CubeDeformation(-0.446F, -0.2471F, -0.3468F)),
                PartPose.offsetAndRotation(0F, -1.4557F, 0F, -0.0279F, 0F, 0F));
        PartDefinition p_kblade6 = p_kblade5.addOrReplaceChild("kblade6", CubeListBuilder.create()
                .texOffs(110, 88).addBox(-0.5F, -1.7329F, -0.52F, 1F, 2F, 1F, new CubeDeformation(-0.35F, -0.2471F, -0.36F))
                .texOffs(115, 88).addBox(-0.5F, -1.7329F, -0.67F, 1F, 2F, 1F, new CubeDeformation(-0.4F, -0.2471F, -0.43F))
                .texOffs(120, 88).addBox(-0.5F, -1.7329F, -0.81F, 1F, 2F, 1F, new CubeDeformation(-0.45F, -0.2471F, -0.41F)),
                PartPose.offsetAndRotation(0F, -1.4557F, 0F, -0.0279F, 0F, 0F));
        PartDefinition p_sleeve3_l = p_arm_l.addOrReplaceChild("sleeve3_l", CubeListBuilder.create()
                .texOffs(475, 0).addBox(-2.5F, -2F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.45F, -0.4F, -0.45F))
                .texOffs(321, 59).addBox(-2.5F, 4F, -2.5F, 5F, 1F, 5F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_r = p_chest.addOrReplaceChild("shoulder_r", CubeListBuilder.create(),
                PartPose.offset(-5.4F, -5.7F, 0F));
        PartDefinition p_plate3_r = p_shoulder_r.addOrReplaceChild("plate3_r", CubeListBuilder.create()
                .texOffs(430, 18).addBox(-3.05F, -2.8F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(208, 50).addBox(-3.15F, -0.55F, -2.5F, 4F, 2F, 5F, new CubeDeformation(-0.25F, -0.15F, -0.1F))
                .texOffs(282, 50).addBox(-2.85F, 0.9F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_plate2_r = p_shoulder_r.addOrReplaceChild("plate2_r", CubeListBuilder.create()
                .texOffs(453, 18).addBox(-2.95F, -2.8F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(227, 50).addBox(-3.05F, -0.55F, -2.5F, 4F, 2F, 5F, new CubeDeformation(-0.25F, -0.15F, -0.1F))
                .texOffs(299, 50).addBox(-2.8F, 0.9F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.2F, -0.2F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_shoulder_l = p_chest.addOrReplaceChild("shoulder_l", CubeListBuilder.create(),
                PartPose.offset(5.4F, -5.7F, 0F));
        PartDefinition p_plate3_l = p_shoulder_l.addOrReplaceChild("plate3_l", CubeListBuilder.create()
                .texOffs(476, 18).addBox(-1.95F, -2.8F, -3F, 5F, 3F, 6F, new CubeDeformation(-0.35F, -0.4F, -0.4F))
                .texOffs(246, 50).addBox(-0.85F, -0.55F, -2.5F, 4F, 2F, 5F, new CubeDeformation(-0.25F, -0.15F, -0.1F))
                .texOffs(316, 50).addBox(-0.15F, 0.9F, -2.5F, 3F, 2F, 5F, new CubeDeformation(-0.15F, -0.2F, -0.4F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_scarf = p_chest.addOrReplaceChild("scarf", CubeListBuilder.create()
                .texOffs(25, 41).addBox(-3F, -1.45F, -3.05F, 6F, 2F, 6F, new CubeDeformation(-0.1F, -0.05F, -0.45F))
                .texOffs(84, 74).addBox(-2.5F, -0.05F, -3.35F, 5F, 2F, 2F, new CubeDeformation(-0.1F, -0.25F, -0.45F)),
                PartPose.offsetAndRotation(0F, -7.2F, -0.2F, 0.1047F, 0F, 0F));
        PartDefinition p_scarf_end = p_scarf.addOrReplaceChild("scarf_end", CubeListBuilder.create()
                .texOffs(0, 67).addBox(-1.05F, -0.4F, -0.55F, 2F, 5F, 1F, new CubeDeformation(-0.05F, -0.4F, -0.2F)),
                PartPose.offsetAndRotation(-1.8F, 1F, -2.6F, -0.0698F, 0F, 0.1396F));
        PartDefinition p_coat1 = p_chest.addOrReplaceChild("coat1", CubeListBuilder.create()
                .texOffs(333, 0).addBox(-4.5F, -7.35F, -2.5F, 9F, 8F, 5F, new CubeDeformation(-0.3F, -0.35F, -0.1F))
                .texOffs(449, 41).addBox(-4.1F, -6.7F, -3.1F, 4F, 7F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(335, 98).addBox(-1.5F, -5.8F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(340, 98).addBox(-1.5F, -4.1F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(345, 98).addBox(-1.5F, -2.4F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(350, 98).addBox(-1.5F, -0.9F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(460, 41).addBox(0.1F, -6.7F, -3.1F, 4F, 7F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(355, 98).addBox(0.5F, -5.8F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(360, 98).addBox(0.5F, -4.1F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(365, 98).addBox(0.5F, -2.4F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F))
                .texOffs(370, 98).addBox(0.5F, -0.9F, -3.475F, 1F, 1F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.325F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_brig2 = p_chest.addOrReplaceChild("brig2", CubeListBuilder.create()
                .texOffs(362, 0).addBox(-4.5F, -7.35F, -2.5F, 9F, 8F, 5F, new CubeDeformation(-0.25F, -0.35F, 0F))
                .texOffs(367, 41).addBox(-3.5F, -6.8F, -3.25F, 7F, 7F, 1F, new CubeDeformation(0F, -0.4F, -0.15F))
                .texOffs(11, 50).addBox(-4.5F, -6.025F, -3.325F, 9F, 1F, 6F, new CubeDeformation(-0.15F, -0.225F, -0.075F))
                .texOffs(241, 92).addBox(-1F, -6.025F, -3.8F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.025F, -0.3F))
                .texOffs(42, 50).addBox(-4.5F, -4.225F, -3.325F, 9F, 1F, 6F, new CubeDeformation(-0.15F, -0.225F, -0.075F))
                .texOffs(248, 92).addBox(-1F, -4.225F, -3.8F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.025F, -0.3F))
                .texOffs(73, 50).addBox(-4.5F, -2.425F, -3.325F, 9F, 1F, 6F, new CubeDeformation(-0.15F, -0.225F, -0.075F))
                .texOffs(255, 92).addBox(-1F, -2.425F, -3.8F, 2F, 1F, 1F, new CubeDeformation(-0.4F, -0.025F, -0.3F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_brig3 = p_chest.addOrReplaceChild("brig3", CubeListBuilder.create()
                .texOffs(302, 0).addBox(-4.5F, -7.35F, -3F, 9F, 8F, 6F, new CubeDeformation(-0.2F, -0.35F, -0.45F))
                .texOffs(442, 50).addBox(-2.5F, -6.2F, -3.25F, 5F, 6F, 1F, new CubeDeformation(-0.1F, 0F, -0.15F))
                .texOffs(230, 31).addBox(-4.15F, -7.3F, -3.35F, 2F, 8F, 1F, new CubeDeformation(-0.15F, -0.36F, -0.01F))
                .texOffs(237, 31).addBox(2.15F, -7.3F, -3.35F, 2F, 8F, 1F, new CubeDeformation(-0.15F, -0.36F, -0.01F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_torn = p_chest.addOrReplaceChild("torn", CubeListBuilder.create()
                .texOffs(104, 50).addBox(-5F, -1F, -2.5F, 10F, 2F, 5F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, -3.4F, 0F, 0F, 0F, 0.6981F));
        PartDefinition p_bandolier = p_chest.addOrReplaceChild("bandolier", CubeListBuilder.create()
                .texOffs(364, 18).addBox(-5.5F, -1F, -3.8F, 11F, 2F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.45F)),
                PartPose.offsetAndRotation(0F, -3.3F, 0F, 0F, 0F, 0.6981F));
        PartDefinition p_vial0 = p_bandolier.addOrReplaceChild("vial0", CubeListBuilder.create()
                .texOffs(125, 88).addBox(-0.5F, -0.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, -0.1F))
                .texOffs(375, 98).addBox(-0.5F, -1.425F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.225F, -0.24F)),
                PartPose.offsetAndRotation(-2.9F, 0.1F, -3.7F, 0F, 0F, -0.6981F));
        PartDefinition p_vial1 = p_bandolier.addOrReplaceChild("vial1", CubeListBuilder.create()
                .texOffs(48, 79).addBox(-0.85F, -1.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.35F, -0.25F, -0.3F))
                .texOffs(380, 98).addBox(-0.85F, -2.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.28F))
                .texOffs(53, 79).addBox(-0.15F, -1.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.35F, -0.25F, -0.3F))
                .texOffs(385, 98).addBox(-0.15F, -2.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(-1.15F, 0.1F, -3.7F, 0F, 0F, -0.6981F));
        PartDefinition p_vial2 = p_bandolier.addOrReplaceChild("vial2", CubeListBuilder.create()
                .texOffs(130, 88).addBox(-0.5F, -0.9F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.05F, -0.2F, -0.1F))
                .texOffs(390, 98).addBox(-0.5F, -1.425F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.24F, -0.225F, -0.24F)),
                PartPose.offsetAndRotation(0.6F, 0.1F, -3.7F, 0F, 0F, -0.6981F));
        PartDefinition p_vial3 = p_bandolier.addOrReplaceChild("vial3", CubeListBuilder.create()
                .texOffs(58, 79).addBox(-0.85F, -1.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.35F, -0.25F, -0.3F))
                .texOffs(395, 98).addBox(-0.85F, -2.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.28F))
                .texOffs(63, 79).addBox(-0.15F, -1.75F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.35F, -0.25F, -0.3F))
                .texOffs(400, 98).addBox(-0.15F, -2.2F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.3F, -0.2F, -0.28F)),
                PartPose.offsetAndRotation(2.35F, 0.1F, -3.7F, 0F, 0F, -0.6981F));
        PartDefinition p_pelt = p_chest.addOrReplaceChild("pelt", CubeListBuilder.create()
                .texOffs(249, 31).addBox(-5.5F, -1.95F, -1.35F, 11F, 3F, 5F, new CubeDeformation(-0.3F, -0.45F, -0.15F))
                .texOffs(25, 74).addBox(-4.5F, 0.3F, 1.95F, 9F, 2F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.25F))
                .texOffs(342, 67).addBox(-5F, -1.7F, -3F, 3F, 3F, 2F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(353, 67).addBox(2F, -1.7F, -3F, 3F, 3F, 2F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offset(0F, -7F, 0F));
        PartDefinition p_shag_r = p_pelt.addOrReplaceChild("shag_r", CubeListBuilder.create()
                .texOffs(384, 41).addBox(-1.15F, -0.9F, -2.3F, 2F, 3F, 5F, new CubeDeformation(-0.05F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-4.7F, -0.4F, 0.8F, 0F, 0F, 0.3491F));
        PartDefinition p_shag_l = p_pelt.addOrReplaceChild("shag_l", CubeListBuilder.create()
                .texOffs(399, 41).addBox(-0.85F, -0.9F, -2.3F, 2F, 3F, 5F, new CubeDeformation(-0.05F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(4.7F, -0.4F, 0.8F, 0F, 0F, -0.3491F));
        PartDefinition p_fox_head = p_pelt.addOrReplaceChild("fox_head", CubeListBuilder.create()
                .texOffs(427, 50).addBox(-1.5F, -1.75F, -2.2F, 3F, 3F, 4F, new CubeDeformation(0F, -0.45F, -0.4F))
                .texOffs(364, 67).addBox(-1F, -1F, -4.15F, 2F, 2F, 3F, new CubeDeformation(-0.3F, -0.4F, -0.45F))
                .texOffs(405, 98).addBox(-0.5F, -0.975F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.15F, -0.225F, -0.2F)),
                PartPose.offsetAndRotation(3.7F, 0F, -2.9F, 0.6632F, -0.1745F, 0.1745F));
        PartDefinition p_fox_ear_r = p_fox_head.addOrReplaceChild("fox_ear_r", CubeListBuilder.create()
                .texOffs(231, 84).addBox(-1F, -1.4F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.25F))
                .texOffs(410, 98).addBox(-0.5F, -1.8F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(-1F, -1.2F, 0.5F, -0.2443F, 0F, -0.2793F));
        PartDefinition p_fox_ear_l = p_fox_head.addOrReplaceChild("fox_ear_l", CubeListBuilder.create()
                .texOffs(238, 84).addBox(-1F, -1.4F, -0.5F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.25F))
                .texOffs(415, 98).addBox(-0.5F, -1.8F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.22F, -0.1F, -0.3F)),
                PartPose.offsetAndRotation(1F, -1.2F, 0.5F, -0.2443F, 0F, 0.2793F));
        PartDefinition p_brush1 = p_pelt.addOrReplaceChild("brush1", CubeListBuilder.create()
                .texOffs(502, 59).addBox(-1F, -0.45F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.2F, -0.15F, -0.3F)),
                PartPose.offsetAndRotation(-3.6F, 1.2F, 3.4F, 0.2094F, 0F, 0.1396F));
        PartDefinition p_brush2 = p_brush1.addOrReplaceChild("brush2", CubeListBuilder.create()
                .texOffs(414, 41).addBox(-1.5F, -0.6F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 3.2F, 0F, -0.0524F, 0F, -0.0349F));
        PartDefinition p_brush3 = p_brush2.addOrReplaceChild("brush3", CubeListBuilder.create()
                .texOffs(112, 74).addBox(-1.5F, -0.15F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.45F, -0.05F, -0.1F))
                .texOffs(330, 74).addBox(-1F, 1.45F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.4F))
                .texOffs(135, 88).addBox(-0.5F, 2.65F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.45F, -0.2F)),
                PartPose.offsetAndRotation(0F, 3.8F, 0F, -0.0524F, 0F, -0.0349F));
        PartDefinition p_office = p_chest.addOrReplaceChild("office", CubeListBuilder.create()
                .texOffs(420, 98).addBox(-4.3743F, -5.4058F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(425, 98).addBox(-3.8432F, -4.0843F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(430, 98).addBox(-2.9516F, -3.0233F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(435, 98).addBox(-1.7957F, -2.3372F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(440, 98).addBox(-0.5F, -2.1F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(445, 98).addBox(0.7957F, -2.3372F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(450, 98).addBox(1.9516F, -3.0233F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(455, 98).addBox(2.8432F, -4.0843F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F))
                .texOffs(460, 98).addBox(3.3743F, -5.4058F, -4.2F, 1F, 1F, 1F, new CubeDeformation(-0.04F, -0.12F, -0.25F)),
                PartPose.offset(0F, 0F, 0F));
        PartDefinition p_medal = p_office.addOrReplaceChild("medal", CubeListBuilder.create()
                .texOffs(339, 74).addBox(-0.5F, -0.3F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.079F, -0.3F, -0.4837F))
                .texOffs(27, 92).addBox(-1.5F, -0.3F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4837F, -0.312F, -0.079F))
                .texOffs(465, 98).addBox(-0.5F, 0.025F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.06F, -0.325F, -0.06F)),
                PartPose.offsetAndRotation(0F, -0.7F, -3.75F, 1.5708F, 0F, 0F));
        PartDefinition p_medal_o = p_medal.addOrReplaceChild("medal_o", CubeListBuilder.create()
                .texOffs(348, 74).addBox(-0.5F, -0.3F, -1.5F, 1F, 1F, 3F, new CubeDeformation(-0.079F, -0.324F, -0.4837F))
                .texOffs(36, 92).addBox(-1.5F, -0.3F, -0.5F, 3F, 1F, 1F, new CubeDeformation(-0.4837F, -0.336F, -0.079F))
                .texOffs(470, 98).addBox(-0.5F, 0.025F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.06F, -0.337F, -0.06F)),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0.7854F, 0F));
        PartDefinition p_cape1 = p_chest.addOrReplaceChild("cape1", CubeListBuilder.create()
                .texOffs(50, 41).addBox(-5F, 0F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, -5.2F, 3.1F, 0.1047F, 0F, 0F));
        PartDefinition p_cape2 = p_cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
                .texOffs(73, 41).addBox(-5F, 0.1F, -0.15F, 10F, 7F, 1F, new CubeDeformation(0F, 0F, -0.17F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_cape3 = p_cape2.addOrReplaceChild("cape3", CubeListBuilder.create()
                .texOffs(185, 50).addBox(-5F, 0.2F, -0.15F, 10F, 6F, 1F, new CubeDeformation(0F, 0F, -0.15F)),
                PartPose.offsetAndRotation(0F, 6.9F, 0F, 0.0175F, 0F, 0F));
        PartDefinition p_thigh_r = p_hips.addOrReplaceChild("thigh_r", CubeListBuilder.create()
                .texOffs(333, 18).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.4F))
                .texOffs(7, 67).addBox(-2.65F, 1.2F, -1F, 1F, 4F, 2F, new CubeDeformation(-0.15F, -0.2F, -0.1F))
                .texOffs(140, 88).addBox(-2.675F, -0.45F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.225F, -0.05F, -0.1F))
                .texOffs(53, 67).addBox(-2F, 1.55F, -2F, 4F, 1F, 4F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offset(-2.2F, 0F, 0F));
        PartDefinition p_shin_r = p_thigh_r.addOrReplaceChild("shin_r", CubeListBuilder.create()
                .texOffs(204, 31).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.26F))
                .texOffs(361, 59).addBox(-2F, -1.5F, -2F, 4F, 2F, 4F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(70, 67).addBox(-2F, 1.35F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.05F))
                .texOffs(87, 67).addBox(-2F, 2.95F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.05F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create()
                .texOffs(333, 50).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.35F, -0.4F, -0.2F))
                .texOffs(151, 67).addBox(-1.5F, -0.1F, -4.15F, 3F, 2F, 3F, new CubeDeformation(0F, -0.36F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_thigh_l = p_hips.addOrReplaceChild("thigh_l", CubeListBuilder.create()
                .texOffs(346, 18).addBox(-1.5F, -0.6F, -1.5F, 3F, 7F, 3F, new CubeDeformation(0.4F)),
                PartPose.offset(2.2F, 0F, 0F));
        PartDefinition p_shin_l = p_thigh_l.addOrReplaceChild("shin_l", CubeListBuilder.create()
                .texOffs(217, 31).addBox(-1.5F, -0.6F, -1.5F, 3F, 6F, 3F, new CubeDeformation(0.26F))
                .texOffs(378, 59).addBox(-2F, -1.5F, -2F, 4F, 2F, 4F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(104, 67).addBox(-2F, 1.35F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.05F))
                .texOffs(121, 67).addBox(-2F, 2.95F, -2F, 4F, 1F, 4F, new CubeDeformation(-0.05F, -0.25F, -0.05F)),
                PartPose.offset(0F, 6.6F, 0F));
        PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create()
                .texOffs(350, 50).addBox(-2F, -1.1F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.35F, -0.4F, -0.2F))
                .texOffs(164, 67).addBox(-1.5F, -0.1F, -4.15F, 3F, 2F, 3F, new CubeDeformation(0F, -0.36F, -0.45F)),
                PartPose.offset(0F, 5.9F, 0F));
        PartDefinition p_skirt_f = p_hips.addOrReplaceChild("skirt_f", CubeListBuilder.create()
                .texOffs(466, 50).addBox(-3.925F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.425F, -0.2F, -0.16F))
                .texOffs(477, 50).addBox(-0.075F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.425F, -0.2F, -0.16F)),
                PartPose.offset(0F, 0.6F, -3.3F));
        PartDefinition p_skirt_f2 = p_skirt_f.addOrReplaceChild("skirt_f2", CubeListBuilder.create()
                .texOffs(471, 41).addBox(-4.05F, -0.4F, -0.5F, 4F, 7F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.15F))
                .texOffs(482, 41).addBox(0.05F, -0.4F, -0.5F, 4F, 7F, 1F, new CubeDeformation(-0.45F, -0.4F, -0.15F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_skirt_b = p_hips.addOrReplaceChild("skirt_b", CubeListBuilder.create()
                .texOffs(488, 50).addBox(-3.75F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.16F))
                .texOffs(499, 50).addBox(-0.25F, -0.4F, -0.5F, 4F, 6F, 1F, new CubeDeformation(-0.25F, -0.2F, -0.16F)),
                PartPose.offset(0F, 0.6F, 3.3F));
        PartDefinition p_skirt_b2 = p_skirt_b.addOrReplaceChild("skirt_b2", CubeListBuilder.create()
                .texOffs(493, 41).addBox(-3.81F, -0.4F, -0.5F, 4F, 7F, 1F, new CubeDeformation(-0.21F, -0.4F, -0.15F))
                .texOffs(0, 50).addBox(-0.19F, -0.4F, -0.5F, 4F, 7F, 1F, new CubeDeformation(-0.21F, -0.4F, -0.15F)),
                PartPose.offset(0F, 5.2F, 0F));
        PartDefinition p_tasset_r = p_hips.addOrReplaceChild("tasset_r", CubeListBuilder.create()
                .texOffs(391, 0).addBox(-0.5F, -0.7F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.14F, -0.3F, -0.1F)),
                PartPose.offset(-4.6F, 1.2F, 0F));
        PartDefinition p_tasset2_r = p_tasset_r.addOrReplaceChild("tasset2_r", CubeListBuilder.create()
                .texOffs(15, 18).addBox(-0.5F, -0.4F, -3F, 1F, 6F, 6F, new CubeDeformation(-0.16F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0F, 0F, -0.0349F));
        PartDefinition p_tasset_l = p_hips.addOrReplaceChild("tasset_l", CubeListBuilder.create()
                .texOffs(406, 0).addBox(-0.5F, -0.7F, -3F, 1F, 7F, 6F, new CubeDeformation(-0.14F, -0.3F, -0.1F)),
                PartPose.offset(4.6F, 1.2F, 0F));
        PartDefinition p_tasset2_l = p_tasset_l.addOrReplaceChild("tasset2_l", CubeListBuilder.create()
                .texOffs(30, 18).addBox(-0.5F, -0.4F, -3F, 1F, 6F, 6F, new CubeDeformation(-0.16F, -0.4F, 0F)),
                PartPose.offsetAndRotation(0F, 5.8F, 0F, 0F, 0F, 0.0349F));
        PartDefinition p_bomb0 = p_hips.addOrReplaceChild("bomb0", CubeListBuilder.create()
                .texOffs(262, 92).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.28F, 0F, 0F))
                .texOffs(145, 88).addBox(-0.5F, -1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.28F, 0.04F))
                .texOffs(245, 84).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(0.04F, 0.04F, -0.28F))
                .texOffs(475, 98).addBox(-0.5F, -1.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.2F, -0.34F)),
                PartPose.offset(-2F, 0.6F, -3F));
        PartDefinition p_bomb1 = p_hips.addOrReplaceChild("bomb1", CubeListBuilder.create()
                .texOffs(269, 92).addBox(-1F, -0.5F, -0.5F, 2F, 1F, 1F, new CubeDeformation(-0.28F, 0F, 0F))
                .texOffs(150, 88).addBox(-0.5F, -1F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F, -0.28F, 0.04F))
                .texOffs(252, 84).addBox(-0.5F, -0.5F, -1F, 1F, 1F, 2F, new CubeDeformation(0.04F, 0.04F, -0.28F))
                .texOffs(480, 98).addBox(-0.5F, -1.4F, -0.5F, 1F, 1F, 1F, new CubeDeformation(-0.34F, -0.2F, -0.34F)),
                PartPose.offset(-3.4F, 0.6F, -2.6F));
        PartDefinition p_scabbard = p_hips.addOrReplaceChild("scabbard", CubeListBuilder.create()
                .texOffs(447, 0).addBox(-0.5F, -0.8F, -1F, 1F, 11F, 2F, new CubeDeformation(-0.08F, -0.2F, 0F))
                .texOffs(375, 67).addBox(-1F, -1.25F, -1.5F, 2F, 2F, 3F, new CubeDeformation(-0.45F, -0.25F, -0.35F))
                .texOffs(440, 67).addBox(-0.5F, 9.2F, -1.5F, 1F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(4.1F, 0.2F, 0.4F, 0.5934F, 0.0698F, -0.0873F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
