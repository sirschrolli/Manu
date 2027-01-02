package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Funkenkobolds (3.2.11): kleiner Kobold mit Ohren, Hörnern, Schürze und einem Schwanz mit Funkenquaste (tail, tail_tip).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SparkImpGeometry {
    public static final int TEXTURE_WIDTH = 64;
    public static final int TEXTURE_HEIGHT = 64;

    private SparkImpGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5F, -6.25F, -2F, 5F, 7F, 4F, new CubeDeformation(0F, -0.25F, -0.2F))
                .texOffs(36, 12).addBox(-3F, -2.75F, -2.5F, 6F, 5F, 1F, new CubeDeformation(-0.2F, -0.25F, -0.2F)),
                PartPose.offsetAndRotation(0F, 15F, 0F, 0.1745F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(19, 0).addBox(-3F, -5F, -3F, 6F, 5F, 5F),
                PartPose.offsetAndRotation(0F, -6F, -0.3F, -0.1745F, 0F, 0F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(22, 27).addBox(-4F, -1.5F, -0.5F, 4F, 3F, 1F, new CubeDeformation(0F, -0.3F, -0.25F))
                .texOffs(9, 33).addBox(-6F, -1F, -0.5F, 6F, 2F, 1F, new CubeDeformation(0.04F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(-3F, -2.8F, -0.5F, 0F, -0.3491F, 0.2443F));
        PartDefinition p_right_horn = p_head.addOrReplaceChild("right_horn", CubeListBuilder.create()
                .texOffs(44, 27).addBox(-1F, -1.8F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(57, 33).addBox(-0.5F, -3.35F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(-1.6F, -5F, -0.6F, -0.3491F, 0F, -0.2094F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(33, 27).addBox(0F, -1.5F, -0.5F, 4F, 3F, 1F, new CubeDeformation(0F, -0.3F, -0.25F))
                .texOffs(24, 33).addBox(0F, -1F, -0.5F, 6F, 2F, 1F, new CubeDeformation(0.04F, -0.4F, -0.3F)),
                PartPose.offsetAndRotation(3F, -2.8F, -0.5F, 0F, 0.3491F, -0.2443F));
        PartDefinition p_left_horn = p_head.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(53, 27).addBox(-1F, -1.8F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.4F, 0F, -0.4F))
                .texOffs(0, 38).addBox(-0.5F, -3.35F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.15F, -0.35F, -0.15F)),
                PartPose.offsetAndRotation(1.6F, -5F, -0.6F, -0.3491F, 0F, 0.2094F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(42, 0).addBox(-1F, -0.5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(-3.2F, -5F, 0F, -0.1745F, 0F, 0.2094F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-1F, 0F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(39, 33).addBox(-1F, 0.9F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(44, 20).addBox(-1F, 3.6F, -1.6F, 2F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 4.5F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(51, 0).addBox(-1F, -0.5F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.25F, 0F, -0.25F)),
                PartPose.offsetAndRotation(3.2F, -5F, 0F, -0.1745F, 0F, -0.2094F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(9, 20).addBox(-1F, 0F, -1F, 2F, 4F, 2F, new CubeDeformation(-0.3F, 0F, -0.3F))
                .texOffs(48, 33).addBox(-1F, 0.9F, -1F, 2F, 1F, 2F, new CubeDeformation(-0.1F, -0.1F, -0.1F))
                .texOffs(0, 27).addBox(-1F, 3.6F, -1.6F, 2F, 2F, 3F, new CubeDeformation(0F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 4.5F, 0F, -0.3491F, 0F, 0F));
        PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-1F, -0.25F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(-1.4F, 0.3F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(9, 12).addBox(-1F, -0.25F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(18, 20).addBox(-1F, 4F, -2.8F, 2F, 1F, 4F, new CubeDeformation(0F, 0F, -0.36F)),
                PartPose.offsetAndRotation(0F, 4.2F, 0F, 0.4538F, 0F, 0F));
        PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(18, 12).addBox(-1F, -0.25F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.1F, -0.25F, -0.1F)),
                PartPose.offsetAndRotation(1.4F, 0.3F, 0F, -0.2793F, 0F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(27, 12).addBox(-1F, -0.25F, -1F, 2F, 5F, 2F, new CubeDeformation(-0.2F, -0.25F, -0.2F))
                .texOffs(31, 20).addBox(-1F, 4F, -2.8F, 2F, 1F, 4F, new CubeDeformation(0F, 0F, -0.36F)),
                PartPose.offsetAndRotation(0F, 4.2F, 0F, 0.4538F, 0F, 0F));
        PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(51, 12).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 5F, new CubeDeformation(-0.1F, -0.1F, 0F)),
                PartPose.offsetAndRotation(0F, -0.5F, 1.6F, 0.4887F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(11, 27).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 4F, new CubeDeformation(-0.2F, -0.2F, 0F))
                .texOffs(0, 33).addBox(-1F, -1F, 3.6F, 2F, 2F, 2F),
                PartPose.offsetAndRotation(0F, 0F, 5F, 0.733F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
