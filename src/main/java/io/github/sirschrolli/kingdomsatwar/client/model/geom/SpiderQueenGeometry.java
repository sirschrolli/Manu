package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Spinnenkönigin (3.3.4): Vorderleib (body), Kopf (head) mit Krone (crown_0..4), Kieferklauen (<seite>_fang) und Tastern (<seite>_palp), Hinterleib (abdomen), acht Beine (<seite>_<paar>_leg, <seite>_<paar>_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderQueenGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private SpiderQueenGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-5F, -3F, -5.1F, 10F, 6F, 10F, new CubeDeformation(-0.4F, -0.2F, -0.1F))
                .texOffs(25, 46).addBox(-4F, -3.8F, -4.1F, 8F, 1F, 8F, new CubeDeformation(-0.4F, 0F, -0.1F)),
                PartPose.offset(0F, 15.6F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 46).addBox(-3.5F, -2.8F, -4.7F, 7F, 5F, 5F, new CubeDeformation(-0.1F, 0F, -0.1F)),
                PartPose.offset(0F, -0.6F, -5F));
        PartDefinition p_crown_0 = p_head.addOrReplaceChild("crown_0", CubeListBuilder.create()
                .texOffs(58, 46).addBox(-1F, -4.6F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.45F, -0.4F, -0.45F)),
                PartPose.offsetAndRotation(0F, -2.8F, -1.8F, -0.1396F, 0F, 0F));
        PartDefinition p_crown_1 = p_head.addOrReplaceChild("crown_1", CubeListBuilder.create()
                .texOffs(67, 46).addBox(-1F, -3.7F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.3F, -0.45F)),
                PartPose.offsetAndRotation(-1.9F, -2.8F, -1.2F, -0.2094F, 0F, -0.384F));
        PartDefinition p_crown_2 = p_head.addOrReplaceChild("crown_2", CubeListBuilder.create()
                .texOffs(76, 46).addBox(-1F, -3.7F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.45F, -0.3F, -0.45F)),
                PartPose.offsetAndRotation(1.9F, -2.8F, -1.2F, -0.2094F, 0F, 0.384F));
        PartDefinition p_crown_3 = p_head.addOrReplaceChild("crown_3", CubeListBuilder.create()
                .texOffs(103, 46).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offsetAndRotation(-3F, -2.8F, 0F, -0.3142F, 0F, -0.6283F));
        PartDefinition p_crown_4 = p_head.addOrReplaceChild("crown_4", CubeListBuilder.create()
                .texOffs(112, 46).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.45F, -0.2F, -0.45F)),
                PartPose.offsetAndRotation(3F, -2.8F, 0F, -0.3142F, 0F, 0.6283F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(85, 46).addBox(-1F, -0.3F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(54, 78).addBox(-1F, 2.6F, -2.3F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(-1.5F, 1.6F, -4.2F, -0.4538F, 0F, -0.1396F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(121, 46).addBox(-0.5F, 0F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(-3F, 1F, -3.8F, -0.6981F, -0.3142F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(94, 46).addBox(-1F, -0.3F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(63, 78).addBox(-1F, 2.6F, -2.3F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.4F, -0.1F)),
                PartPose.offsetAndRotation(1.5F, 1.6F, -4.2F, -0.4538F, 0F, 0.1396F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(0, 57).addBox(-0.5F, 0F, -0.5F, 1F, 4F, 1F),
                PartPose.offsetAndRotation(3F, 1F, -3.8F, -0.6981F, 0.3142F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, -6.4F, 0.1F, 14F, 12F, 16F, new CubeDeformation(0F, -0.2F, -0.3F))
                .texOffs(41, 29).addBox(-6F, -7.9F, 1.3F, 12F, 2F, 13F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(92, 29).addBox(-6F, -5F, 15.6F, 12F, 9F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(61, 0).addBox(-7.9F, -4.6F, 2.2F, 1F, 8F, 11F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(86, 0).addBox(6.9F, -4.6F, 2.2F, 1F, 8F, 11F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(72, 78).addBox(-1.5F, -0.4F, 17.2F, 3F, 2F, 1F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offsetAndRotation(0F, -1.2F, 4F, -0.2443F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(66, 68).addBox(-11F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-4.2F, 0.6F, -4F, 0F, -0.7679F, 0.733F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(5, 57).addBox(-14F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-11F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(93, 68).addBox(-11F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-4.2F, 0.6F, -1.4F, 0F, -0.2793F, 0.733F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(38, 57).addBox(-14F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-11F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(0, 73).addBox(-11F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-4.2F, 0.6F, 1.2F, 0F, 0.2443F, 0.733F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(71, 57).addBox(-14F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-11F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(27, 73).addBox(-11F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(-4.2F, 0.6F, 3.6F, 0F, 0.733F, 0.733F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(0, 63).addBox(-14F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-11F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(54, 73).addBox(0F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(4.2F, 0.6F, -4F, 0F, 0.7679F, -0.733F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(33, 63).addBox(0F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(11F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(81, 73).addBox(0F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(4.2F, 0.6F, -1.4F, 0F, 0.2793F, -0.733F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(66, 63).addBox(0F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(11F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(0, 78).addBox(0F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(4.2F, 0.6F, 1.2F, 0F, -0.2443F, -0.733F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(0, 68).addBox(0F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(11F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(27, 78).addBox(0F, -1F, -1F, 11F, 2F, 2F, new CubeDeformation(0F, -0.15F, -0.15F)),
                PartPose.offsetAndRotation(4.2F, 0.6F, 3.6F, 0F, -0.733F, -0.733F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(33, 68).addBox(0F, -1F, -1F, 14F, 2F, 2F, new CubeDeformation(0F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(11F, 0F, 0F, 0F, 0F, 1.9548F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
