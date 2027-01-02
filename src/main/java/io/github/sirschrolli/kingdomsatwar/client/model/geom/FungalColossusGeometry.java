package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Pilzkolosses (3.3.5): Hüfte (body), vorgebeugter Leib mit Moosmantel, Pilzlichtern und kleinen Pilzen (chest, shroom_a..c), Kopf mit großem Hut (head, cap), lange Arme mit knolligen Fäusten (<seite>_arm, <seite>_forearm, <seite>_fist), Stielbeine auf Wurzelballen (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class FungalColossusGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private FungalColossusGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(210, 25).addBox(-6F, -2.75F, -4F, 12F, 5F, 8F, new CubeDeformation(0F, -0.25F, 0F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(85, 0).addBox(-8F, -12F, -5F, 16F, 12F, 10F)
                .texOffs(157, 25).addBox(-9F, -13.1F, -2.2F, 18F, 5F, 8F, new CubeDeformation(-0.4F, -0.3F, -0.2F))
                .texOffs(0, 57).addBox(-6.5F, -9.3F, 5F, 13F, 8F, 1F, new CubeDeformation(-0.1F, -0.3F, 0F))
                .texOffs(97, 57).addBox(1.2F, -7.6F, 5.2F, 3F, 3F, 2F, new CubeDeformation(-0.2F, -0.2F, -0.4F))
                .texOffs(188, 57).addBox(-4.4F, -4.6F, 5.6F, 2F, 2F, 1F),
                PartPose.offsetAndRotation(0F, -2.5F, 0.5F, 0.2094F, 0F, 0F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 43).addBox(-5F, -5F, -4F, 10F, 5F, 8F),
                PartPose.offsetAndRotation(0F, -12F, -1F, -0.2094F, 0F, 0F));
        PartDefinition p_cap = p_head.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-10.5F, -2.7F, -10.5F, 21F, 3F, 21F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(138, 0).addBox(-9F, -5.2F, -9F, 18F, 3F, 18F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(0, 25).addBox(-7F, -7.6F, -7F, 14F, 3F, 14F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(203, 43).addBox(-4F, -8.8F, -4F, 8F, 2F, 8F, new CubeDeformation(-0.2F, -0.4F, -0.2F)),
                PartPose.offset(0F, -5F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(57, 25).addBox(-3F, -2.2F, -3F, 6F, 10F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-9.4F, -10F, 0F, -0.2094F, 0F, 0.0873F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(95, 43).addBox(-2.5F, 0F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_right_fist = p_right_forearm.addOrReplaceChild("right_fist", CubeListBuilder.create()
                .texOffs(37, 43).addBox(-3.5F, 0F, -3.5F, 7F, 5F, 7F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offset(0F, 6.8F, 0F));
        PartDefinition p_shroom_a = p_right_arm.addOrReplaceChild("shroom_a", CubeListBuilder.create()
                .texOffs(108, 57).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.2F, -0.3F))
                .texOffs(50, 57).addBox(-2F, -4.2F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(135, 57).addBox(-1.5F, -4.65F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.4F, -0.15F, -0.4F)),
                PartPose.offsetAndRotation(-2.6F, 1.6F, 0.4F, 0F, 0F, -1.117F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(82, 25).addBox(-3F, -2.2F, -3F, 6F, 10F, 6F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(9.4F, -10F, 0F, -0.2094F, 0F, -0.0873F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(116, 43).addBox(-2.5F, 0F, -2.5F, 5F, 7F, 5F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 7.4F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_left_fist = p_left_forearm.addOrReplaceChild("left_fist", CubeListBuilder.create()
                .texOffs(66, 43).addBox(-3.5F, 0F, -3.5F, 7F, 5F, 7F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offset(0F, 6.8F, 0F));
        PartDefinition p_shroom_d = p_left_forearm.addOrReplaceChild("shroom_d", CubeListBuilder.create()
                .texOffs(161, 57).addBox(-1F, -1.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(84, 57).addBox(-1.5F, -3.4F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(170, 57).addBox(-1F, -3.85F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.4F, -0.15F, -0.4F)),
                PartPose.offsetAndRotation(2.3F, 1.6F, -0.4F, 0F, 0F, 1.1519F));
        PartDefinition p_shroom_b = p_chest.addOrReplaceChild("shroom_b", CubeListBuilder.create()
                .texOffs(117, 57).addBox(-1F, -2.7F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(67, 57).addBox(-2F, -4F, -2F, 4F, 2F, 4F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(179, 57).addBox(-1F, -4.45F, -1F, 2F, 1F, 2F, new CubeDeformation(0F, -0.15F, 0F)),
                PartPose.offsetAndRotation(4.2F, -10.6F, 5.4F, -0.6632F, 0F, 0.3142F));
        PartDefinition p_shroom_c = p_chest.addOrReplaceChild("shroom_c", CubeListBuilder.create()
                .texOffs(126, 57).addBox(-1F, -2.9F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.1F, -0.3F))
                .texOffs(29, 57).addBox(-2.5F, -4.4F, -2.5F, 5F, 2F, 5F, new CubeDeformation(-0.4F, -0.4F, -0.4F))
                .texOffs(148, 57).addBox(-1.5F, -4.85F, -1.5F, 3F, 1F, 3F, new CubeDeformation(-0.2F, -0.15F, -0.2F)),
                PartPose.offsetAndRotation(-2F, -8.6F, 6F, -0.9774F, 0F, -0.1745F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(107, 25).addBox(-3F, 0F, -3F, 6F, 9F, 6F)
                .texOffs(137, 43).addBox(-4F, 8.2F, -4.4F, 8F, 3F, 8F, new CubeDeformation(-0.3F, -0.2F, 0F)),
                PartPose.offset(-3.7F, 13F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(132, 25).addBox(-3F, 0F, -3F, 6F, 9F, 6F)
                .texOffs(170, 43).addBox(-4F, 8.2F, -4.4F, 8F, 3F, 8F, new CubeDeformation(-0.3F, -0.2F, 0F)),
                PartPose.offset(3.7F, 13F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
