package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Rußschwinge (3.2.11): große Fledermaus mit Ohren, zweigliedrigen glühenden Flügeln (right_wing, right_wing_tip, left_wing, left_wing_tip), Krallenfüßen und kurzem Schwanz.
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SootWingGeometry {
    public static final int TEXTURE_WIDTH = 128;
    public static final int TEXTURE_HEIGHT = 64;

    private SootWingGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -2.5F, -4F, 6F, 5F, 8F)
                .texOffs(95, 14).addBox(-1F, -3.9F, -2.5F, 2F, 2F, 6F, new CubeDeformation(0F, -0.4F, 0F)),
                PartPose.offset(0F, 14F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 14).addBox(-2.5F, -2.5F, -4.25F, 5F, 5F, 5F, new CubeDeformation(0F, 0F, -0.25F))
                .texOffs(96, 25).addBox(-1.5F, 0F, -5.6F, 3F, 2F, 2F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offset(0F, -0.5F, -4F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(112, 14).addBox(-1.5F, -4.75F, -0.5F, 3F, 5F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(-1.6F, -2.4F, -1.5F, -0.1745F, 0F, -0.3142F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-1.5F, -4.75F, -0.5F, 3F, 5F, 1F, new CubeDeformation(-0.3F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(1.6F, -2.4F, -1.5F, -0.1745F, 0F, 0.3142F));
        PartDefinition p_right_wing = p_body.addOrReplaceChild("right_wing", CubeListBuilder.create()
                .texOffs(46, 25).addBox(-10F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0.04F, -0.4F, -0.4F))
                .texOffs(21, 14).addBox(-10F, -0.3F, 0.15F, 10F, 1F, 8F, new CubeDeformation(0F, -0.3F, -0.25F)),
                PartPose.offset(-3F, -1.5F, -2F));
        PartDefinition p_right_wing_tip = p_right_wing.addOrReplaceChild("right_wing_tip", CubeListBuilder.create()
                .texOffs(18, 32).addBox(-11F, -0.5F, -0.5F, 11F, 1F, 1F, new CubeDeformation(0.04F, -0.1F, -0.1F))
                .texOffs(29, 0).addBox(-11F, -0.3F, 0.15F, 11F, 1F, 9F, new CubeDeformation(0F, -0.3F, -0.25F))
                .texOffs(107, 25).addBox(-1.75F, -1.45F, -1.85F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offset(-10F, 0F, 0F));
        PartDefinition p_left_wing = p_body.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .texOffs(71, 25).addBox(0F, -1F, -1F, 10F, 2F, 2F, new CubeDeformation(0.04F, -0.4F, -0.4F))
                .texOffs(58, 14).addBox(0F, -0.3F, 0.15F, 10F, 1F, 8F, new CubeDeformation(0F, -0.3F, -0.25F)),
                PartPose.offset(3F, -1.5F, -2F));
        PartDefinition p_left_wing_tip = p_left_wing.addOrReplaceChild("left_wing_tip", CubeListBuilder.create()
                .texOffs(43, 32).addBox(0F, -0.5F, -0.5F, 11F, 1F, 1F, new CubeDeformation(0.04F, -0.1F, -0.1F))
                .texOffs(70, 0).addBox(0F, -0.3F, 0.15F, 11F, 1F, 9F, new CubeDeformation(0F, -0.3F, -0.25F))
                .texOffs(116, 25).addBox(-0.25F, -1.45F, -1.85F, 2F, 2F, 2F, new CubeDeformation(-0.25F, -0.25F, -0.25F)),
                PartPose.offset(10F, 0F, 0F));
        PartDefinition p_right_foot = p_body.addOrReplaceChild("right_foot", CubeListBuilder.create()
                .texOffs(9, 25).addBox(-1F, -0.25F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(0, 32).addBox(-1F, 3.1F, -1.2F, 2F, 1F, 2F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(-1.8F, 2F, 3F, 0.5236F, 0F, 0F));
        PartDefinition p_left_foot = p_body.addOrReplaceChild("left_foot", CubeListBuilder.create()
                .texOffs(18, 25).addBox(-1F, -0.25F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.4F, -0.25F, -0.4F))
                .texOffs(9, 32).addBox(-1F, 3.1F, -1.2F, 2F, 1F, 2F, new CubeDeformation(0F, -0.1F, 0F)),
                PartPose.offsetAndRotation(1.8F, 2F, 3F, 0.5236F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(27, 25).addBox(-2.5F, -0.3F, 0F, 5F, 1F, 4F, new CubeDeformation(0F, -0.3F, 0F)),
                PartPose.offsetAndRotation(0F, 0.5F, 4F, 0.3491F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
