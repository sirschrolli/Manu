package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Eisspinne (3.2.11): Vorderleib, Kopf mit acht Augen und Klauen (right_fang, left_fang), Hinterleib mit Eiskristallen (abdomen), acht zweigliedrige Beine (<seite>_<paar>_leg, <seite>_<paar>_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class IceSpiderGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private IceSpiderGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(41, 0).addBox(-3.5F, -2.5F, -4F, 7F, 5F, 7F),
                PartPose.offset(0F, 17F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(103, 0).addBox(-3F, -2.6F, -3.7F, 6F, 5F, 4F, new CubeDeformation(-0.4F, -0.4F, -0.1F)),
                PartPose.offset(0F, -0.2F, -4F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(57, 19).addBox(-1F, -0.3F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(46, 33).addBox(-0.5F, 1.95F, -1.9F, 1F, 1F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.3F)),
                PartPose.offsetAndRotation(-1.1F, 1.4F, -3.3F, -0.4189F, 0F, -0.1047F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(66, 19).addBox(-1F, -0.3F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(53, 33).addBox(-0.5F, 1.95F, -1.9F, 1F, 1F, 2F, new CubeDeformation(-0.05F, -0.05F, -0.3F)),
                PartPose.offsetAndRotation(1.1F, 1.4F, -3.3F, -0.4189F, 0F, 0.1047F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5F, -4.25F, 0.5F, 10F, 8F, 10F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(70, 0).addBox(-4F, -5.5F, 1.5F, 8F, 2F, 8F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(0, 19).addBox(-4F, -3.2F, 10F, 8F, 6F, 2F, new CubeDeformation(0F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(0F, -0.6F, 3F, -0.2443F, 0F, 0F));
        PartDefinition p_crystal_0 = p_abdomen.addOrReplaceChild("crystal_0", CubeListBuilder.create()
                .texOffs(21, 19).addBox(-1F, -6F, -1F, 2F, 6F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(0F, -5F, 4F, -0.3491F, 0F, 0F));
        PartDefinition p_crystal_1 = p_abdomen.addOrReplaceChild("crystal_1", CubeListBuilder.create()
                .texOffs(30, 19).addBox(-1F, -4.7F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(-2.6F, -5F, 6.5F, -0.4887F, 0F, -0.384F));
        PartDefinition p_crystal_2 = p_abdomen.addOrReplaceChild("crystal_2", CubeListBuilder.create()
                .texOffs(39, 19).addBox(-1F, -4.9F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F)),
                PartPose.offsetAndRotation(2.6F, -5F, 6F, -0.4189F, 0F, 0.3491F));
        PartDefinition p_crystal_3 = p_abdomen.addOrReplaceChild("crystal_3", CubeListBuilder.create()
                .texOffs(48, 19).addBox(-1F, -3.7F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offsetAndRotation(-1.2F, -5F, 8.8F, -0.6981F, 0F, -0.1745F));
        PartDefinition p_crystal_4 = p_abdomen.addOrReplaceChild("crystal_4", CubeListBuilder.create()
                .texOffs(75, 19).addBox(-1F, -3F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offsetAndRotation(1.6F, -5F, 2F, -0.1396F, 0F, 0.2443F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(84, 19).addBox(-8.75F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3.2F, 0.6F, -2.6F, 0F, -0.6632F, 0.6981F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(60, 33).addBox(-11.75F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-8.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-8.75F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3.2F, 0.6F, -0.9F, 0F, -0.2443F, 0.6981F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(87, 33).addBox(-11.75F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-8.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(23, 28).addBox(-8.75F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3.2F, 0.6F, 0.8F, 0F, 0.2094F, 0.6981F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-11.75F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-8.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(46, 28).addBox(-8.75F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-3.2F, 0.6F, 2.4F, 0F, 0.6632F, 0.6981F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(27, 38).addBox(-11.75F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(-8.5F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(69, 28).addBox(-0.25F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3.2F, 0.6F, -2.6F, 0F, 0.6632F, -0.6981F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(54, 38).addBox(-0.25F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(8.5F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(92, 28).addBox(-0.25F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3.2F, 0.6F, -0.9F, 0F, 0.2443F, -0.6981F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(81, 38).addBox(-0.25F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(8.5F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(0, 33).addBox(-0.25F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3.2F, 0.6F, 0.8F, 0F, -0.2094F, -0.6981F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(0, 41).addBox(-0.25F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(8.5F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(23, 33).addBox(-0.25F, -1F, -1F, 9F, 2F, 2F, new CubeDeformation(-0.25F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(3.2F, 0.6F, 2.4F, 0F, -0.6632F, -0.6981F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(27, 41).addBox(-0.25F, -0.5F, -0.5F, 12F, 1F, 1F, new CubeDeformation(-0.25F, -0.05F, -0.05F)),
                PartPose.offsetAndRotation(8.5F, 0F, 0F, 0F, 0F, 1.9548F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
