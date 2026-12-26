package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Messingwächters (3.3.6): Hüftrock (hips), Brustkessel (body) mit Zifferblatt (dial mit hand_hour und hand_minute), Dampfkessel und Schloten, Kuppelkopf (head), Arme mit Kugelgelenk und Hammer (<seite>_arm, <seite>_forearm), Kolbenbeine (<seite>_leg, <seite>_shin).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class BrassSentinelGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private BrassSentinelGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(188, 25).addBox(-2.5F, -0.4F, -2.5F, 5F, 7F, 5F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(102, 38).addBox(-3F, 4.4F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offset(-4.2F, 10F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(177, 38).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(0, 50).addBox(-2F, 1.3F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(49, 25).addBox(-3.5F, 4.3F, -4.5F, 7F, 4F, 8F, new CubeDeformation(-0.2F, -0.3F, -0.1F))
                .texOffs(34, 50).addBox(-3F, 5.2F, -5.8F, 6F, 3F, 2F, new CubeDeformation(-0.4F, -0.16F, -0.4F)),
                PartPose.offset(0F, 6F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(209, 25).addBox(-2.5F, -0.4F, -2.5F, 5F, 7F, 5F, new CubeDeformation(0F, -0.4F, 0F))
                .texOffs(127, 38).addBox(-3F, 4.4F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.3F, -0.4F, -0.3F)),
                PartPose.offset(4.2F, 10F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(190, 38).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(17, 50).addBox(-2F, 1.3F, -2F, 4F, 3F, 4F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(80, 25).addBox(-3.5F, 4.3F, -4.5F, 7F, 4F, 8F, new CubeDeformation(-0.2F, -0.3F, -0.1F))
                .texOffs(51, 50).addBox(-3F, 5.2F, -5.8F, 6F, 3F, 2F, new CubeDeformation(-0.4F, -0.16F, -0.4F)),
                PartPose.offset(0F, 6F, 0F));
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(55, 0).addBox(-7F, -3.3F, -4.5F, 14F, 5F, 9F, new CubeDeformation(-0.2F, -0.3F, -0.3F)),
                PartPose.offset(0F, 10F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8F, -13F, -5.5F, 16F, 13F, 11F)
                .texOffs(0, 25).addBox(-7F, -14.5F, -5F, 14F, 2F, 10F, new CubeDeformation(0F, -0.3F, -0.4F))
                .texOffs(197, 0).addBox(-8F, -1.7F, -5F, 16F, 2F, 10F, new CubeDeformation(-0.4F, -0.1F, 0F))
                .texOffs(111, 25).addBox(-5F, -11.5F, 5.2F, 10F, 9F, 3F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(76, 38).addBox(-6.8F, -19.7F, 0.8F, 3F, 7F, 3F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(68, 50).addBox(-7.3F, -20.2F, 0.3F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(89, 38).addBox(3.8F, -19.7F, 0.8F, 3F, 7F, 3F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(85, 50).addBox(3.3F, -20.2F, 0.3F, 4F, 1F, 4F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offset(0F, 8F, 0F));
        PartDefinition p_dial = p_body.addOrReplaceChild("dial", CubeListBuilder.create()
                .texOffs(55, 38).addBox(-4.5F, -4.5F, -0.5F, 9F, 9F, 1F, new CubeDeformation(-0.3F, -0.3F, -0.2F)),
                PartPose.offset(0F, -7F, -5.6F));
        PartDefinition p_hand_hour = p_dial.addOrReplaceChild("hand_hour", CubeListBuilder.create()
                .texOffs(134, 50).addBox(-0.5F, -2.65F, -0.5F, 1F, 3F, 1F, new CubeDeformation(-0.05F, -0.05F, -0.35F)),
                PartPose.offset(0F, 0F, -0.45F));
        PartDefinition p_hand_minute = p_dial.addOrReplaceChild("hand_minute", CubeListBuilder.create()
                .texOffs(102, 50).addBox(-0.5F, -3.6F, -0.5F, 1F, 4F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.35F)),
                PartPose.offset(0F, 0F, -0.6F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(102, 0).addBox(-4F, -5.4F, -4F, 8F, 6F, 8F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(152, 38).addBox(-3F, -6.6F, -3F, 6F, 2F, 6F, new CubeDeformation(-0.4F, -0.4F, -0.4F))
                .texOffs(107, 50).addBox(-1F, -7.9F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, -0.1F, -0.4F))
                .texOffs(116, 50).addBox(-3.1F, -4F, -4.25F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.25F))
                .texOffs(125, 50).addBox(0.1F, -4F, -4.25F, 3F, 3F, 1F, new CubeDeformation(-0.4F, -0.4F, -0.25F)),
                PartPose.offset(0F, -13.6F, -1.2F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(138, 25).addBox(-3F, -3F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(21, 38).addBox(-2F, 2.2F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(-9.6F, -10.4F, 0F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(230, 25).addBox(-2.5F, 0F, -2.5F, 5F, 6F, 5F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(203, 38).addBox(-3F, 0.4F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(135, 0).addBox(-4F, 5.7F, -3.5F, 8F, 6F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offset(0F, 9F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(163, 25).addBox(-3F, -3F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(38, 38).addBox(-2F, 2.2F, -2F, 4F, 7F, 4F, new CubeDeformation(-0.2F, -0.2F, -0.2F)),
                PartPose.offset(9.6F, -10.4F, 0F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-2.5F, 0F, -2.5F, 5F, 6F, 5F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(228, 38).addBox(-3F, 0.4F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(166, 0).addBox(-4F, 5.7F, -3.5F, 8F, 6F, 7F, new CubeDeformation(-0.2F, -0.3F, -0.1F)),
                PartPose.offset(0F, 9F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
