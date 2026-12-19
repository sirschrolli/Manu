package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Korallengolems (3.2.11): gebeugter Riese aus Korallenstein mit Riff auf dem Buckel (coral_*), Hirnkorallen-Höcker, Seestern, langen Armen mit Seepockenfäusten.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class CoralGolemGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private CoralGolemGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(25, 39).addBox(-5F, -3F, -3.5F, 10F, 4F, 7F),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, -12F, -4.5F, 14F, 12F, 9F)
                .texOffs(53, 52).addBox(-2F, -9F, -5.2F, 4F, 4F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(60, 39).addBox(-5F, -14.7F, -1F, 10F, 4F, 7F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(0F, -3F, 1F, 0.3491F, 0F, 0F));
        PartDefinition p_coral_tube_a = p_chest.addOrReplaceChild("coral_tube_a", CubeListBuilder.create()
                .texOffs(104, 39).addBox(-1F, -6F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(-4.6F, -13F, 2F, -0.4189F, 0F, -0.3142F));
        PartDefinition p_coral_tube_b = p_chest.addOrReplaceChild("coral_tube_b", CubeListBuilder.create()
                .texOffs(17, 52).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-3F, -13.4F, 4.2F, -0.6283F, 0F, -0.1047F));
        PartDefinition p_coral_stag = p_chest.addOrReplaceChild("coral_stag", CubeListBuilder.create()
                .texOffs(95, 39).addBox(-1F, -6.7F, -1F, 2F, 7F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(64, 52).addBox(-0.9F, -5F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.3F, -0.4F, -0.4F))
                .texOffs(35, 52).addBox(1.6F, -8F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.36F)),
                PartPose.offsetAndRotation(4F, -13.6F, 1.4F, -0.2443F, 0F, 0.384F));
        PartDefinition p_coral_fan = p_chest.addOrReplaceChild("coral_fan", CubeListBuilder.create()
                .texOffs(0, 52).addBox(-3.5F, -6F, -0.5F, 7F, 6F, 1F, new CubeDeformation(-0.1F, 0F, -0.3F)),
                PartPose.offsetAndRotation(1F, -14F, 4F, -0.5236F, 0.1745F, 0F));
        PartDefinition p_coral_blue = p_chest.addOrReplaceChild("coral_blue", CubeListBuilder.create()
                .texOffs(26, 52).addBox(-1F, -5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F))
                .texOffs(77, 52).addBox(-0.8F, -4F, -1F, 3F, 2F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-6.4F, -11F, -1.4F, 0F, 0F, -0.6981F));
        PartDefinition p_coral_pink_shoulder = p_chest.addOrReplaceChild("coral_pink_shoulder", CubeListBuilder.create()
                .texOffs(44, 52).addBox(-1F, -4F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offsetAndRotation(6.6F, -11.4F, -0.8F, 0.1745F, 0F, 0.6632F));
        PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 39).addBox(-3F, -4.7F, -4.6F, 6F, 6F, 6F, new CubeDeformation(0F, -0.3F, -0.4F)),
                PartPose.offsetAndRotation(0F, -10F, -4F, -0.3491F, 0F, 0F));
        PartDefinition p_right_arm = p_chest.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(97, 0).addBox(-3F, -1.8F, -3F, 6F, 10F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(-8.4F, -10F, 0F, -0.2793F, 0F, 0.1396F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(25, 22).addBox(-2.5F, -0.3F, -2.5F, 5F, 9F, 5F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 8.4F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_right_fist = p_right_forearm.addOrReplaceChild("right_fist", CubeListBuilder.create()
                .texOffs(67, 22).addBox(-3.5F, -0.3F, -3.5F, 7F, 6F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offset(0F, 8.2F, 0F));
        PartDefinition p_left_arm = p_chest.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 22).addBox(-3F, -1.8F, -3F, 6F, 10F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(8.4F, -10F, 0F, -0.2793F, 0F, -0.1396F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(46, 22).addBox(-2.5F, -0.3F, -2.5F, 5F, 9F, 5F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(0F, 8.4F, 0F, -0.2443F, 0F, 0F));
        PartDefinition p_left_fist = p_left_forearm.addOrReplaceChild("left_fist", CubeListBuilder.create()
                .texOffs(96, 22).addBox(-3.5F, -0.3F, -3.5F, 7F, 6F, 7F, new CubeDeformation(-0.3F, -0.3F, -0.3F)),
                PartPose.offset(0F, 8.2F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(47, 0).addBox(-3F, 0F, -3F, 6F, 13F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offset(-3.4F, 1F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-3F, 0F, -3F, 6F, 13F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offset(3.4F, 1F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
