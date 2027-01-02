package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Schreitpilzes (3.3.5): Stiel mit Manschette (body), Kopf mit den Augen und dem roten Hut (head, cap), Wurzelarme mit Krallenfasern (<seite>_arm, <seite>_hand), Wurzelbeine (<seite>_leg).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class ShroomWalkerGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private ShroomWalkerGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(54, 18).addBox(-3.5F, -5.8F, -3F, 7F, 6F, 6F, new CubeDeformation(-0.1F, -0.2F, -0.2F))
                .texOffs(81, 18).addBox(-3F, -12.2F, -2F, 6F, 7F, 4F, new CubeDeformation(-0.4F, -0.16F, 0F))
                .texOffs(0, 32).addBox(-4F, -12F, -3F, 8F, 2F, 6F, new CubeDeformation(-0.4F, 0F, 0F)),
                PartPose.offset(0F, 12F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(92, 32).addBox(-2.5F, -3F, -2F, 5F, 3F, 4F, new CubeDeformation(-0.1F, 0F, 0F)),
                PartPose.offset(0F, -12F, 0F));
        PartDefinition p_cap = p_head.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7.5F, -2F, -7.5F, 15F, 2F, 15F)
                .texOffs(61, 0).addBox(-6.5F, -4.7F, -6.5F, 13F, 3F, 13F, new CubeDeformation(0F, -0.3F, 0F))
                .texOffs(13, 18).addBox(-5F, -6.3F, -5F, 10F, 2F, 10F, new CubeDeformation(0F, -0.1F, 0F))
                .texOffs(67, 32).addBox(-3F, -7.2F, -3F, 6F, 1F, 6F, new CubeDeformation(-0.2F, 0F, -0.2F)),
                PartPose.offset(0F, -3F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(102, 18).addBox(-1F, -1F, -1F, 2F, 8F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(-3.4F, -10.6F, 0F, 0F, 0F, 0.1396F));
        PartDefinition p_right_hand = p_right_arm.addOrReplaceChild("right_hand", CubeListBuilder.create()
                .texOffs(111, 32).addBox(-1F, -0.4F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(28, 41).addBox(-1.1F, 3.8F, -1.1F, 1F, 3F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(33, 41).addBox(0F, 3.6F, -1F, 1F, 3F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.16F))
                .texOffs(48, 41).addBox(-0.6F, 3.9F, 0F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.16F)),
                PartPose.offsetAndRotation(0F, 6.6F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(111, 18).addBox(-1F, -1F, -1F, 2F, 8F, 2F, new CubeDeformation(0F, -0.2F, 0F)),
                PartPose.offsetAndRotation(3.4F, -10.6F, 0F, 0F, 0F, -0.1396F));
        PartDefinition p_left_hand = p_left_arm.addOrReplaceChild("left_hand", CubeListBuilder.create()
                .texOffs(120, 32).addBox(-1F, -0.4F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.4F, -0.2F))
                .texOffs(38, 41).addBox(-1.1F, 3.8F, -1.1F, 1F, 3F, 1F, new CubeDeformation(-0.2F, -0.2F, -0.2F))
                .texOffs(43, 41).addBox(0F, 3.6F, -1F, 1F, 3F, 1F, new CubeDeformation(-0.16F, -0.4F, -0.16F))
                .texOffs(53, 41).addBox(-0.6F, 3.9F, 0F, 1F, 2F, 1F, new CubeDeformation(-0.2F, -0.1F, -0.16F)),
                PartPose.offsetAndRotation(0F, 6.6F, 0F, -0.1745F, 0F, 0F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(114, 0).addBox(-1.5F, -0.1F, -1.5F, 3F, 10F, 3F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(29, 32).addBox(-2F, 9.3F, -3F, 4F, 3F, 5F, new CubeDeformation(0F, -0.3F, -0.2F))
                .texOffs(0, 41).addBox(-1.8F, 10.4F, -4.3F, 1F, 2F, 2F, new CubeDeformation(0F, -0.36F, -0.3F))
                .texOffs(7, 41).addBox(0.8F, 10.4F, -4.2F, 1F, 2F, 2F, new CubeDeformation(0F, -0.36F, -0.4F)),
                PartPose.offset(-1.9F, 12F, 0F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-1.5F, -0.1F, -1.5F, 3F, 10F, 3F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(48, 32).addBox(-2F, 9.3F, -3F, 4F, 3F, 5F, new CubeDeformation(0F, -0.3F, -0.2F))
                .texOffs(14, 41).addBox(-1.8F, 10.4F, -4.3F, 1F, 2F, 2F, new CubeDeformation(0F, -0.36F, -0.3F))
                .texOffs(21, 41).addBox(0.8F, 10.4F, -4.2F, 1F, 2F, 2F, new CubeDeformation(0F, -0.36F, -0.4F)),
                PartPose.offset(1.9F, 12F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
