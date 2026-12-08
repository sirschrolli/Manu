package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Spinnenritters (3.3.4): Vorderleib einer Spinne (body) mit Kieferklauen (<seite>_fang), Hinterleib (abdomen), acht Beinen (<seite>_<paar>_leg, <seite>_<paar>_shin) und dem Oberkörper eines Ritters (torso) mit Helm (head, <seite>_horn), Lanze (lance) rechts und Schild (shield) links.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderKnightGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 128;

    private SpiderKnightGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(75, 0).addBox(-4F, -3F, -4.9F, 8F, 6F, 9F, new CubeDeformation(0F, -0.4F, -0.1F))
                .texOffs(59, 39).addBox(-3.5F, -3.5F, -3.8F, 7F, 1F, 7F, new CubeDeformation(-0.3F, -0.1F, -0.2F)),
                PartPose.offset(0F, 15.2F, 0F));
        PartDefinition p_right_fang = p_body.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(67, 51).addBox(-1F, -0.2F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(-1.4F, 1.4F, -4.6F, -0.3491F, 0F, -0.1047F));
        PartDefinition p_left_fang = p_body.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(76, 51).addBox(-1F, -0.2F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(1.4F, 1.4F, -4.6F, -0.3491F, 0F, 0.1047F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(5, 0).addBox(-6F, -5.3F, 0F, 12F, 10F, 13F, new CubeDeformation(-0.2F, -0.4F, -0.4F))
                .texOffs(0, 26).addBox(-5F, -6.5F, 1.2F, 10F, 2F, 10F, new CubeDeformation(-0.2F, -0.3F, -0.2F))
                .texOffs(34, 39).addBox(-5F, -3.9F, 12.1F, 10F, 7F, 2F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(68, 74).addBox(-1F, -0.6F, 13.5F, 2F, 2F, 1F, new CubeDeformation(0F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(0F, -1F, 3.8F, -0.2094F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(93, 64).addBox(-10F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, -3.6F, 0F, -0.733F, 0.6981F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(95, 51).addBox(-13F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-10F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(0, 69).addBox(-10F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, -1.3F, 0F, -0.2793F, 0.6981F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(0, 59).addBox(-13F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-10F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(25, 69).addBox(-10F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, 1F, 0F, 0.2443F, 0.6981F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(31, 59).addBox(-13F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-10F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(50, 69).addBox(-10F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(-3.7F, 0.6F, 3.2F, 0F, 0.6981F, 0.6981F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(62, 59).addBox(-13F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(-10F, 0F, 0F, 0F, 0F, -1.9548F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(75, 69).addBox(0F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, -3.6F, 0F, 0.733F, -0.6981F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(93, 59).addBox(0F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(10F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(100, 69).addBox(0F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, -1.3F, 0F, 0.2793F, -0.6981F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(0, 64).addBox(0F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(10F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(0, 74).addBox(0F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, 1F, 0F, -0.2443F, -0.6981F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(31, 64).addBox(0F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(10F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(25, 74).addBox(0F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0F, -0.25F, -0.25F)),
                PartPose.offsetAndRotation(3.7F, 0.6F, 3.2F, 0F, -0.6981F, -0.6981F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(62, 64).addBox(0F, -1F, -1F, 13F, 2F, 2F, new CubeDeformation(0F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(10F, 0F, 0F, 0F, 0F, 1.9548F));
        PartDefinition p_torso = p_body.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(88, 39).addBox(-3F, -2F, -2.5F, 6F, 3F, 5F, new CubeDeformation(-0.2F, -0.4F, -0.3F))
                .texOffs(41, 26).addBox(-3.5F, -8.2F, -2F, 7F, 7F, 4F, new CubeDeformation(-0.1F, -0.2F, 0F))
                .texOffs(30, 51).addBox(-3F, -7.9F, -2.7F, 6F, 5F, 1F, new CubeDeformation(0F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(0F, -2.6F, -2.8F, -0.1047F, 0F, 0F));
        PartDefinition p_head = p_torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(13, 39).addBox(-2.5F, -5F, -2.5F, 5F, 5F, 5F, new CubeDeformation(-0.1F, 0F, 0F))
                .texOffs(17, 51).addBox(-0.5F, -6.5F, -2.6F, 1F, 2F, 5F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offset(0F, -8F, 0F));
        PartDefinition p_right_horn = p_head.addOrReplaceChild("right_horn", CubeListBuilder.create()
                .texOffs(85, 51).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.3F, -0.05F))
                .texOffs(75, 74).addBox(-0.5F, -4.9F, 0.1F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-1.9F, -4.4F, 0.2F, 0.4189F, 0F, -0.5934F));
        PartDefinition p_left_horn = p_head.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(90, 51).addBox(-0.5F, -3.7F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.05F, -0.3F, -0.05F))
                .texOffs(80, 74).addBox(-0.5F, -4.9F, 0.1F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(1.9F, -4.4F, 0.2F, 0.4189F, 0F, 0.5934F));
        PartDefinition p_right_arm = p_torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(110, 26).addBox(-1.5F, -0.9F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(111, 39).addBox(-2F, -1.7F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.4F))
                .texOffs(50, 74).addBox(-1F, 6.4F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(-4.4F, -7F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_lance = p_right_arm.addOrReplaceChild("lance", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -16F, -0.5F, 1F, 24F, 1F, new CubeDeformation(-0.05F, 0F, -0.05F))
                .texOffs(45, 51).addBox(-1F, -19.8F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.1F))
                .texOffs(85, 74).addBox(-2F, -17.5F, -0.5F, 4F, 1F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.2F))
                .texOffs(54, 51).addBox(-1.5F, -3.4F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.4F, -0.4F, -0.4F)),
                PartPose.offsetAndRotation(0F, 7.2F, -0.2F, 1.2217F, 0F, 0F));
        PartDefinition p_left_arm = p_torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 39).addBox(-1.5F, -0.9F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.3F, -0.3F, -0.3F))
                .texOffs(0, 51).addBox(-2F, -1.7F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.4F))
                .texOffs(59, 74).addBox(-1F, 6.4F, -1F, 2F, 2F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(4.4F, -7F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_shield = p_left_arm.addOrReplaceChild("shield", CubeListBuilder.create()
                .texOffs(56, 0).addBox(0F, -4.5F, -4F, 1F, 9F, 8F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(64, 26).addBox(-0.3F, -5F, -5F, 1F, 1F, 10F, new CubeDeformation(0F, -0.2F, -0.4F))
                .texOffs(87, 26).addBox(-0.3F, 4F, -5F, 1F, 1F, 10F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offset(1.4F, 3.6F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
