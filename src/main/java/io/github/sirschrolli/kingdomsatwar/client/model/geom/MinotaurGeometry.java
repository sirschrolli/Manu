package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie des Minotaurus (3.1.1).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class MinotaurGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    private MinotaurGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(103, 29).addBox(-5.5F, -3F, -3.5F, 11F, 6F, 7F)
                .texOffs(0, 45).addBox(-6F, -3.8F, -4F, 12F, 3F, 8F, new CubeDeformation(-0.1F, -0.4F, -0.1F))
                .texOffs(161, 68).addBox(-2F, -3.8F, -4.45F, 4F, 3F, 1F, new CubeDeformation(-0.4F, -0.1F, -0.25F))
                .texOffs(114, 57).addBox(-3.5F, -1.2F, -4.3F, 7F, 8F, 1F, new CubeDeformation(0F, 0F, -0.2F))
                .texOffs(157, 57).addBox(-4F, -1.2F, 3.4F, 8F, 7F, 1F, new CubeDeformation(0F, 0F, -0.2F)),
                PartPose.offset(0F, -2F, 1F));
        PartDefinition p_body = p_hips.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(9, 0).addBox(-8F, -15F, -4.5F, 16F, 15F, 9F)
                .texOffs(176, 57).addBox(-6.5F, -5.75F, -5.2F, 13F, 6F, 1F, new CubeDeformation(0F, -0.21F, 0F))
                .texOffs(0, 29).addBox(-7F, -19.25F, -2.75F, 14F, 6F, 9F, new CubeDeformation(0F, -0.25F, -0.25F))
                .texOffs(35, 57).addBox(-5F, -20.75F, -0.5F, 10F, 3F, 6F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(74, 45).addBox(-4F, -18.5F, -6F, 8F, 6F, 5F),
                PartPose.offsetAndRotation(0F, -2.5F, 0F, 0.192F, 0F, 0F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(168, 0).addBox(-4.5F, -8.25F, -7.5F, 9F, 9F, 8F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(140, 29).addBox(-4F, -4.9F, -12.8F, 8F, 6F, 6F, new CubeDeformation(-0.4F, -0.3F, -0.3F))
                .texOffs(183, 68).addBox(-2.8F, -4.2F, -13.1F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(190, 68).addBox(0.8F, -4.2F, -13.1F, 2F, 2F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.3F))
                .texOffs(172, 68).addBox(-2F, -2.6F, -13.35F, 4F, 3F, 1F, new CubeDeformation(-0.4F, 0F, -0.25F))
                .texOffs(197, 68).addBox(-4.6F, -6.8F, -8F, 2F, 2F, 1F, new CubeDeformation(0F, -0.4F, -0.3F))
                .texOffs(204, 68).addBox(2.6F, -6.8F, -8F, 2F, 2F, 1F, new CubeDeformation(0F, -0.4F, -0.3F))
                .texOffs(84, 68).addBox(-5F, -8.15F, -8.2F, 10F, 2F, 2F, new CubeDeformation(-0.4F, -0.35F, -0.3F))
                .texOffs(205, 57).addBox(-2.5F, -9.9F, -7F, 5F, 3F, 4F, new CubeDeformation(0F, -0.3F, -0.2F))
                .texOffs(210, 45).addBox(-3F, -0.2F, -7.75F, 6F, 3F, 7F, new CubeDeformation(0F, -0.4F, -0.21F)),
                PartPose.offsetAndRotation(0F, -15.5F, -4.5F, -0.1571F, 0F, 0F));
        PartDefinition p_left_ear = p_head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(109, 68).addBox(-0.2F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(4.4F, -5.6F, -3.2F, 0F, -0.1745F, 0.4887F));
        PartDefinition p_left_horn = p_head.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(237, 57).addBox(-0.2F, -1.5F, -1.5F, 6F, 3F, 3F, new CubeDeformation(-0.2F, 0F, 0F)),
                PartPose.offsetAndRotation(4F, -7.4F, -4.4F, 0F, 0F, -0.1745F));
        PartDefinition p_left_horn_mid = p_left_horn.addOrReplaceChild("left_horn_mid", CubeListBuilder.create()
                .texOffs(19, 68).addBox(-0.1F, -1.5F, -1.5F, 5F, 3F, 3F, new CubeDeformation(-0.1F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(5.2F, 0F, 0F, 0F, 0.5585F, -0.6283F));
        PartDefinition p_left_horn_tip = p_left_horn_mid.addOrReplaceChild("left_horn_tip", CubeListBuilder.create()
                .texOffs(122, 68).addBox(-0.1F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(4.5F, 0F, 0F, 0F, 0.4189F, -0.5585F));
        PartDefinition p_right_ear = p_head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(135, 68).addBox(-3.8F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.2F, -0.1F, -0.4F)),
                PartPose.offsetAndRotation(-4.4F, -5.6F, -3.2F, 0F, 0.1745F, -0.4887F));
        PartDefinition p_right_horn = p_head.addOrReplaceChild("right_horn", CubeListBuilder.create()
                .texOffs(0, 68).addBox(-5.8F, -1.5F, -1.5F, 6F, 3F, 3F, new CubeDeformation(-0.2F, 0F, 0F)),
                PartPose.offsetAndRotation(-4F, -7.4F, -4.4F, 0F, 0F, 0.1745F));
        PartDefinition p_right_horn_mid = p_right_horn.addOrReplaceChild("right_horn_mid", CubeListBuilder.create()
                .texOffs(36, 68).addBox(-4.9F, -1.5F, -1.5F, 5F, 3F, 3F, new CubeDeformation(-0.1F, -0.3F, -0.3F)),
                PartPose.offsetAndRotation(-5.2F, 0F, 0F, 0F, -0.5585F, 0.6283F));
        PartDefinition p_right_horn_tip = p_right_horn_mid.addOrReplaceChild("right_horn_tip", CubeListBuilder.create()
                .texOffs(148, 68).addBox(-3.9F, -1F, -1F, 4F, 2F, 2F, new CubeDeformation(-0.1F, -0.2F, -0.2F)),
                PartPose.offsetAndRotation(-4.5F, 0F, 0F, 0F, -0.4189F, 0.5585F));
        PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(118, 0).addBox(-3F, -2F, -3F, 6F, 12F, 6F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(169, 29).addBox(-3.5F, -2.9F, -3.5F, 7F, 5F, 7F, new CubeDeformation(-0.1F, -0.3F, -0.2F))
                .texOffs(41, 45).addBox(-4F, -3.4F, -4F, 8F, 3F, 8F, new CubeDeformation(-0.4F, 0F, -0.4F)),
                PartPose.offsetAndRotation(9.6F, -13F, 0F, -0.2443F, 0F, -0.1047F));
        PartDefinition p_left_forearm = p_left_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(203, 0).addBox(-2.5F, -0.25F, -2.5F, 5F, 11F, 5F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(101, 45).addBox(-3F, 2.8F, -3F, 6F, 5F, 6F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(126, 45).addBox(-3F, 9.4F, -3F, 6F, 5F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.384F, 0F, 0F));
        PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(143, 0).addBox(-3F, -2F, -3F, 6F, 12F, 6F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(198, 29).addBox(-3.5F, -2.9F, -3.5F, 7F, 5F, 7F, new CubeDeformation(-0.1F, -0.3F, -0.2F)),
                PartPose.offsetAndRotation(-9.6F, -13F, 0F, -0.2443F, 0F, 0.1047F));
        PartDefinition p_right_forearm = p_right_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(224, 0).addBox(-2.5F, -0.25F, -2.5F, 5F, 11F, 5F, new CubeDeformation(0F, -0.25F, 0F))
                .texOffs(151, 45).addBox(-3F, 2.8F, -3F, 6F, 5F, 6F, new CubeDeformation(-0.15F, -0.2F, -0.15F))
                .texOffs(176, 45).addBox(-3F, 9.4F, -3F, 6F, 5F, 6F, new CubeDeformation(-0.3F, -0.2F, -0.1F)),
                PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.384F, 0F, 0F));
        PartDefinition p_labrys = p_right_forearm.addOrReplaceChild("labrys", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1F, -18F, -1F, 2F, 26F, 2F, new CubeDeformation(-0.15F, 0F, -0.15F))
                .texOffs(131, 57).addBox(-1.5F, -3F, -1.5F, 3F, 6F, 3F, new CubeDeformation(-0.45F, 0F, -0.45F))
                .texOffs(144, 57).addBox(-1.5F, -22F, -1.5F, 3F, 6F, 3F)
                .texOffs(75, 68).addBox(-1F, -24.8F, -1F, 2F, 3F, 2F, new CubeDeformation(-0.4F, -0.2F, -0.4F))
                .texOffs(53, 68).addBox(1.25F, -21.5F, -0.5F, 4F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.05F))
                .texOffs(17, 57).addBox(4.8F, -23.5F, -0.5F, 3F, 9F, 1F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(89, 29).addBox(7.4F, -25.5F, -0.5F, 2F, 13F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.15F))
                .texOffs(64, 68).addBox(-5.25F, -21.5F, -0.5F, 4F, 5F, 1F, new CubeDeformation(-0.25F, 0F, -0.05F))
                .texOffs(26, 57).addBox(-7.8F, -23.5F, -0.5F, 3F, 9F, 1F, new CubeDeformation(-0.2F, 0F, -0.1F))
                .texOffs(96, 29).addBox(-9.4F, -25.5F, -0.5F, 2F, 13F, 1F, new CubeDeformation(-0.2F, -0.3F, -0.15F)),
                PartPose.offsetAndRotation(0F, 12F, -0.4F, 0.6458F, 0F, -0.3491F));
        PartDefinition p_left_leg = p_hips.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(60, 0).addBox(-3.5F, -1F, -3.5F, 7F, 11F, 7F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(3.6F, 0.5F, 0.5F, -0.384F, 0F, 0F));
        PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(47, 29).addBox(-2.5F, 0F, -2.5F, 5F, 9F, 5F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 9.4F, 0.4F, 0.8029F, 0F, 0F));
        PartDefinition p_left_foot = p_left_shin.addOrReplaceChild("left_foot", CubeListBuilder.create()
                .texOffs(237, 45).addBox(-2F, -0.2F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(68, 57).addBox(-2.5F, 4.6F, -3.8F, 5F, 3F, 6F, new CubeDeformation(-0.1F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_right_leg = p_hips.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(89, 0).addBox(-3.5F, -1F, -3.5F, 7F, 11F, 7F, new CubeDeformation(-0.4F, 0F, -0.3F)),
                PartPose.offsetAndRotation(-3.6F, 0.5F, 0.5F, -0.384F, 0F, 0F));
        PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(68, 29).addBox(-2.5F, 0F, -2.5F, 5F, 9F, 5F, new CubeDeformation(-0.3F, 0F, -0.2F)),
                PartPose.offsetAndRotation(0F, 9.4F, 0.4F, 0.8029F, 0F, 0F));
        PartDefinition p_right_foot = p_right_shin.addOrReplaceChild("right_foot", CubeListBuilder.create()
                .texOffs(0, 57).addBox(-2F, -0.2F, -2F, 4F, 6F, 4F, new CubeDeformation(-0.2F, -0.2F, -0.1F))
                .texOffs(91, 57).addBox(-2.5F, 4.6F, -3.8F, 5F, 3F, 6F, new CubeDeformation(-0.1F, -0.2F, -0.4F)),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -0.4189F, 0F, 0F));
        PartDefinition p_tail = p_hips.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(201, 45).addBox(-1F, 0F, -1F, 2F, 9F, 2F, new CubeDeformation(-0.3F, 0F, -0.3F)),
                PartPose.offsetAndRotation(0F, -2F, 3.6F, 0.4189F, 0F, 0F));
        PartDefinition p_tail_tip = p_tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(224, 57).addBox(-1.5F, -0.1F, -1.5F, 3F, 4F, 3F, new CubeDeformation(-0.2F, -0.1F, -0.2F)),
                PartPose.offsetAndRotation(0F, 8.6F, 0F, -0.1745F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
