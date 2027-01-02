package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Aufziehsoldaten (3.3.6): roter Rock (body) mit Aufziehschlüssel (key), Kopf mit Tschako (head), Arme mit Aufschlägen und Bajonett rechts (<seite>_arm, <seite>_forearm), Beine (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class ClockworkSoldierGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private ClockworkSoldierGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(77, 0).addBox(-1.5F, -0.25F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.1F))
                .texOffs(97, 16).addBox(-2F, 7F, -2.1F, 4F, 3F, 4F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(61, 34).addBox(-2F, 8.3F, -2.8F, 4F, 2F, 1F, new CubeDeformation(-0.36F, -0.26F, 0F)),
                PartPose.offset(-2F, 14F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-1.5F, -0.25F, -1.5F, 3F, 8F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.1F))
                .texOffs(0, 26).addBox(-2F, 7F, -2.1F, 4F, 3F, 4F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(72, 34).addBox(-2F, 8.3F, -2.8F, 4F, 2F, 1F, new CubeDeformation(-0.36F, -0.26F, 0F)),
                PartPose.offset(2F, 14F, 0F));
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -10F, -2.5F, 8F, 10F, 5F, new CubeDeformation(0F, 0F, -0.3F))
                .texOffs(45, 16).addBox(-4.5F, -2.55F, -2.5F, 9F, 2F, 5F, new CubeDeformation(-0.2F, -0.35F, 0F))
                .texOffs(74, 16).addBox(-4.5F, -1.8F, 1.3F, 9F, 5F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(17, 26).addBox(-3F, -10.8F, -2.5F, 6F, 1F, 5F, new CubeDeformation(-0.4F, 0F, -0.2F))
                .texOffs(40, 26).addBox(-5.8F, -10.75F, -2F, 3F, 2F, 4F, new CubeDeformation(-0.2F, -0.35F, -0.1F))
                .texOffs(55, 26).addBox(2.8F, -10.75F, -2F, 3F, 2F, 4F, new CubeDeformation(-0.2F, -0.35F, -0.1F)),
                PartPose.offset(0F, 14F, 0F));
        PartDefinition p_key = p_body.addOrReplaceChild("key", CubeListBuilder.create()
                .texOffs(83, 34).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 2F)
                .texOffs(103, 0).addBox(-0.5F, -3.5F, 1.6F, 1F, 7F, 3F, new CubeDeformation(-0.2F, -0.3F, 0F)),
                PartPose.offset(0F, -6F, 2.2F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(27, 0).addBox(-3F, -5.7F, -3F, 6F, 6F, 6F, new CubeDeformation(-0.2F, -0.3F, -0.2F))
                .texOffs(97, 34).addBox(-0.5F, -3.3F, -3.6F, 1F, 2F, 1F, new CubeDeformation(0F, -0.4F, -0.2F))
                .texOffs(52, 0).addBox(-3F, -10.9F, -3F, 6F, 6F, 6F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(44, 34).addBox(-3F, -5.9F, -4.55F, 6F, 1F, 2F, new CubeDeformation(0.04F, -0.2F, -0.25F))
                .texOffs(26, 34).addBox(-1.5F, -10.1F, -3.65F, 3F, 4F, 1F, new CubeDeformation(-0.1F, -0.4F, -0.35F))
                .texOffs(35, 34).addBox(-1F, -13.4F, -2.6F, 2F, 3F, 2F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(0F, -10.8F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(19, 16).addBox(-1.5F, -1F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(-5F, -9F, 0F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-1.5F, -0.4F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.4F, -0.05F))
                .texOffs(70, 26).addBox(-1.5F, 1F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(83, 26).addBox(-1.5F, 3.6F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(90, 34).addBox(-1F, 4.4F, -2.15F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.15F))
                .texOffs(0, 16).addBox(-0.5F, 4.9F, -9.7F, 1F, 1F, 8F, new CubeDeformation(-0.25F, 0F, -0.1F)),
                PartPose.offset(0F, 5F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-1.5F, -1F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(5F, -9F, 0F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(13, 34).addBox(-1.5F, -0.4F, -1.5F, 3F, 2F, 3F, new CubeDeformation(-0.05F, -0.4F, -0.05F))
                .texOffs(96, 26).addBox(-1.5F, 1F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(109, 26).addBox(-1.5F, 3.6F, -1.5F, 3F, 3F, 3F, new CubeDeformation(-0.2F, -0.4F, -0.2F)),
                PartPose.offset(0F, 5F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
