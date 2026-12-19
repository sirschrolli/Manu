package io.github.sirschrolli.kingdomsatwar.client.model.geom;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie der Spinnen (seit 1.0 Beta 2 naturgetreu: Kopfbrust, Stiel und Hinterleib, acht Beine aus Schenkel, Schiene und Fuß; Knochen siehe SpiderRig).
 *
 * <p>ERZEUGT von tools/generate_entities.py – nicht von Hand ändern.
 */
@SuppressWarnings("unused")
public final class SpiderGeometry {
    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 128;

    private SpiderGeometry() {}

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(134, 18).addBox(-3.5F, -1.25F, -3F, 7F, 3F, 7F, new CubeDeformation(-0.3F, -0.05F, -0.4F))
                .texOffs(187, 32).addBox(-4F, -0.55F, -2F, 8F, 2F, 5F, new CubeDeformation(-0.3F, -0.05F, -0.2F))
                .texOffs(214, 32).addBox(-2.5F, -2.05F, -2.6F, 5F, 1F, 6F, new CubeDeformation(0F, -0.15F, -0.4F))
                .texOffs(45, 49).addBox(-2.5F, 1.45F, -2.1F, 5F, 1F, 5F, new CubeDeformation(0F, -0.25F, -0.1F))
                .texOffs(0, 57).addBox(-1F, -0.75F, 3.25F, 2F, 2F, 2F, new CubeDeformation(-0.3F, -0.45F, -0.35F)),
                PartPose.offset(0F, 16.5F, -2.4F));
        PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(237, 32).addBox(-2.5F, -1.85F, -2.65F, 5F, 4F, 3F, new CubeDeformation(-0.1F, -0.25F, -0.25F))
                .texOffs(243, 57).addBox(-2F, -2.3F, -2.15F, 4F, 1F, 2F, new CubeDeformation(-0.1F, -0.3F, -0.05F))
                .texOffs(28, 62).addBox(-1.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(33, 62).addBox(-0.925F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(38, 62).addBox(-0.075F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(43, 62).addBox(0.825F, -0.325F, -2.975F, 1F, 1F, 1F, new CubeDeformation(-0.225F, -0.225F, -0.325F))
                .texOffs(0, 62).addBox(-2F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(7, 62).addBox(0F, -1.9F, -2.975F, 2F, 2F, 1F, new CubeDeformation(-0.45F, -0.45F, -0.225F))
                .texOffs(48, 62).addBox(-2.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F))
                .texOffs(53, 62).addBox(1.05F, -2.65F, -1.6F, 1F, 1F, 1F, new CubeDeformation(-0.1F, -0.3F, -0.1F)),
                PartPose.offset(0F, -0.5F, -2.6F));
        PartDefinition p_right_fang = p_head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(236, 49).addBox(-1F, -0.395F, -1.0425F, 2F, 3F, 2F, new CubeDeformation(-0.32F, -0.395F, -0.32F))
                .texOffs(58, 62).addBox(-0.25F, 2.05F, -0.8625F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.075F, -0.225F)),
                PartPose.offsetAndRotation(-0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_right_palp = p_head.addOrReplaceChild("right_palp", CubeListBuilder.create()
                .texOffs(9, 57).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(-1.95F, 1.3F, -1.4F, 0.4887F, 0.3142F, 0F));
        PartDefinition p_right_palp_tip = p_right_palp.addOrReplaceChild("right_palp_tip", CubeListBuilder.create()
                .texOffs(18, 57).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_left_fang = p_head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(245, 49).addBox(-1F, -0.395F, -1.0425F, 2F, 3F, 2F, new CubeDeformation(-0.32F, -0.395F, -0.32F))
                .texOffs(63, 62).addBox(-0.75F, 2.05F, -0.8625F, 1F, 1F, 1F, new CubeDeformation(-0.25F, -0.075F, -0.225F)),
                PartPose.offsetAndRotation(0.85F, 1.4F, -1.9F, -0.1396F, 0F, 0F));
        PartDefinition p_left_palp = p_head.addOrReplaceChild("left_palp", CubeListBuilder.create()
                .texOffs(27, 57).addBox(-0.5F, -0.5F, -3F, 1F, 1F, 3F, new CubeDeformation(-0.05F, -0.05F, 0F)),
                PartPose.offsetAndRotation(1.95F, 1.3F, -1.4F, 0.4887F, -0.3142F, 0F));
        PartDefinition p_left_palp_tip = p_left_palp.addOrReplaceChild("left_palp_tip", CubeListBuilder.create()
                .texOffs(36, 57).addBox(-0.5F, -0.5F, -2.8F, 1F, 1F, 3F, new CubeDeformation(-0.08F, -0.08F, -0.2F)),
                PartPose.offsetAndRotation(0F, 0F, -3F, 0.7679F, 0F, 0F));
        PartDefinition p_abdomen = p_body.addOrReplaceChild("abdomen", CubeListBuilder.create()
                .texOffs(39, 18).addBox(-4.5F, -2.95F, 2F, 9F, 5F, 7F, new CubeDeformation(0F, -0.37F, -0.22F))
                .texOffs(173, 0).addBox(-3F, -4.45F, 2F, 6F, 8F, 7F, new CubeDeformation(-0.3F, -0.45F, -0.26F))
                .texOffs(103, 0).addBox(-3F, -2.95F, 0F, 6F, 5F, 11F, new CubeDeformation(-0.26F, -0.33F, -0.1F))
                .texOffs(29, 0).addBox(-4F, -3.45F, 0.5F, 8F, 6F, 10F, new CubeDeformation(-0.22F, -0.018F, -0.464F))
                .texOffs(105, 18).addBox(-4.5F, -3.95F, 3F, 9F, 7F, 5F, new CubeDeformation(-0.36F, -0.234F, -0.232F))
                .texOffs(0, 18).addBox(-4.5F, -1.95F, 0.5F, 9F, 3F, 10F, new CubeDeformation(-0.32F, -0.009F, -0.032F))
                .texOffs(0, 0).addBox(-2F, -3.95F, 0.5F, 4F, 7F, 10F, new CubeDeformation(-0.11F, -0.194F, 0.008F))
                .texOffs(72, 18).addBox(-4.5F, -2.95F, 2F, 9F, 5F, 7F, new CubeDeformation(0.45F, 0.08F, 0.23F))
                .texOffs(200, 0).addBox(-3F, -4.45F, 2F, 6F, 8F, 7F, new CubeDeformation(0.15F, 0F, 0.19F))
                .texOffs(138, 0).addBox(-3F, -2.95F, 0F, 6F, 5F, 11F, new CubeDeformation(0.19F, 0.12F, 0.35F))
                .texOffs(66, 0).addBox(-4F, -3.45F, 0.5F, 8F, 6F, 10F, new CubeDeformation(0.23F, 0.432F, -0.014F)),
                PartPose.offset(0F, 0.1F, 4.4F));
        PartDefinition p_spinnerets = p_abdomen.addOrReplaceChild("spinnerets", CubeListBuilder.create()
                .texOffs(14, 62).addBox(-0.95F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F))
                .texOffs(21, 62).addBox(-0.05F, -0.5F, -0.45F, 1F, 1F, 2F, new CubeDeformation(-0.15F, -0.15F, -0.45F)),
                PartPose.offsetAndRotation(0F, 1.5F, 10.9F, -0.4363F, 0F, 0F));
        PartDefinition p_right_front_leg = p_body.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(45, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(163, 18).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.3F))
                .texOffs(180, 18).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(0.2F, 0.2F, 0.15F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, -1.9F, -0.8378F, 0.5585F, 0F));
        PartDefinition p_right_front_shin = p_right_front_leg.addOrReplaceChild("right_front_shin", CubeListBuilder.create()
                .texOffs(54, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(197, 18).addBox(-1F, -1F, -6.9F, 2F, 2F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.3F))
                .texOffs(214, 18).addBox(-1F, -1F, -6.9F, 2F, 2F, 6F, new CubeDeformation(0.1F, 0.1F, 0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 1.5798F, 0F, 0F));
        PartDefinition p_right_front_foot = p_right_front_shin.addOrReplaceChild("right_front_foot", CubeListBuilder.create()
                .texOffs(66, 49).addBox(-0.5F, -0.5F, -4.932F, 1F, 1F, 5F, new CubeDeformation(0F, 0F, -0.068F))
                .texOffs(63, 57).addBox(-0.5F, -0.5F, -7.682F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.14F, -0.082F))
                .texOffs(79, 49).addBox(-0.5F, -0.5F, -4.932F, 1F, 1F, 5F, new CubeDeformation(0.36F, 0.36F, 0.292F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 0.4098F, 0F, 0F));
        PartDefinition p_left_front_leg = p_body.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(72, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(231, 18).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.3F))
                .texOffs(0, 32).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(0.2F, 0.2F, 0.15F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, -1.9F, -0.8378F, -0.5585F, 0F));
        PartDefinition p_left_front_shin = p_left_front_leg.addOrReplaceChild("left_front_shin", CubeListBuilder.create()
                .texOffs(81, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(17, 32).addBox(-1F, -1F, -6.9F, 2F, 2F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.3F))
                .texOffs(34, 32).addBox(-1F, -1F, -6.9F, 2F, 2F, 6F, new CubeDeformation(0.1F, 0.1F, 0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -6.8F, 1.5798F, 0F, 0F));
        PartDefinition p_left_front_foot = p_left_front_shin.addOrReplaceChild("left_front_foot", CubeListBuilder.create()
                .texOffs(92, 49).addBox(-0.5F, -0.5F, -4.932F, 1F, 1F, 5F, new CubeDeformation(0F, 0F, -0.068F))
                .texOffs(90, 57).addBox(-0.5F, -0.5F, -7.682F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.14F, -0.082F))
                .texOffs(105, 49).addBox(-0.5F, -0.5F, -4.932F, 1F, 1F, 5F, new CubeDeformation(0.36F, 0.36F, 0.292F)),
                PartPose.offsetAndRotation(0F, 0F, -6.6F, 0.4098F, 0F, 0F));
        PartDefinition p_right_mid_front_leg = p_body.addOrReplaceChild("right_mid_front_leg", CubeListBuilder.create()
                .texOffs(99, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(0, 41).addBox(-1F, -1F, -6.3F, 2F, 2F, 5F, new CubeDeformation(-0.25F, -0.25F, -0.1F))
                .texOffs(15, 41).addBox(-1F, -1F, -6.3F, 2F, 2F, 5F, new CubeDeformation(0.2F, 0.2F, 0.35F)),
                PartPose.offsetAndRotation(-3F, 0.9F, -0.2F, -0.8727F, 1.1868F, 0F));
        PartDefinition p_right_mid_front_shin = p_right_mid_front_leg.addOrReplaceChild("right_mid_front_shin", CubeListBuilder.create()
                .texOffs(108, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(30, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.1F))
                .texOffs(45, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(0.1F, 0.1F, 0.35F)),
                PartPose.offsetAndRotation(0F, 0F, -6.2F, 1.8225F, 0F, 0F));
        PartDefinition p_right_mid_front_foot = p_right_mid_front_shin.addOrReplaceChild("right_mid_front_foot", CubeListBuilder.create()
                .texOffs(118, 49).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(0F, 0F, -0.388F))
                .texOffs(117, 57).addBox(-0.5F, -0.5F, -6.862F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.14F, -0.262F))
                .texOffs(131, 49).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(0.36F, 0.36F, -0.028F)),
                PartPose.offsetAndRotation(0F, 0F, -6F, 0.2369F, 0F, 0F));
        PartDefinition p_left_mid_front_leg = p_body.addOrReplaceChild("left_mid_front_leg", CubeListBuilder.create()
                .texOffs(126, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(60, 41).addBox(-1F, -1F, -6.3F, 2F, 2F, 5F, new CubeDeformation(-0.25F, -0.25F, -0.1F))
                .texOffs(75, 41).addBox(-1F, -1F, -6.3F, 2F, 2F, 5F, new CubeDeformation(0.2F, 0.2F, 0.35F)),
                PartPose.offsetAndRotation(3F, 0.9F, -0.2F, -0.8727F, -1.1868F, 0F));
        PartDefinition p_left_mid_front_shin = p_left_mid_front_leg.addOrReplaceChild("left_mid_front_shin", CubeListBuilder.create()
                .texOffs(135, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(90, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.1F))
                .texOffs(105, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(0.1F, 0.1F, 0.35F)),
                PartPose.offsetAndRotation(0F, 0F, -6.2F, 1.8225F, 0F, 0F));
        PartDefinition p_left_mid_front_foot = p_left_mid_front_shin.addOrReplaceChild("left_mid_front_foot", CubeListBuilder.create()
                .texOffs(144, 49).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(0F, 0F, -0.388F))
                .texOffs(144, 57).addBox(-0.5F, -0.5F, -6.862F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.14F, -0.262F))
                .texOffs(157, 49).addBox(-0.5F, -0.5F, -4.612F, 1F, 1F, 5F, new CubeDeformation(0.36F, 0.36F, -0.028F)),
                PartPose.offsetAndRotation(0F, 0F, -6F, 0.2369F, 0F, 0F));
        PartDefinition p_right_mid_back_leg = p_body.addOrReplaceChild("right_mid_back_leg", CubeListBuilder.create()
                .texOffs(153, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(120, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(-0.25F, -0.25F, -0.3F))
                .texOffs(135, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(0.2F, 0.2F, 0.15F)),
                PartPose.offsetAndRotation(-3F, 0.9F, 1.5F, -0.9076F, 1.85F, 0F));
        PartDefinition p_right_mid_back_shin = p_right_mid_back_leg.addOrReplaceChild("right_mid_back_shin", CubeListBuilder.create()
                .texOffs(162, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(150, 41).addBox(-1F, -1F, -5.9F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.3F))
                .texOffs(165, 41).addBox(-1F, -1F, -5.9F, 2F, 2F, 5F, new CubeDeformation(0.1F, 0.1F, 0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -5.8F, 2.009F, 0F, 0F));
        PartDefinition p_right_mid_back_foot = p_right_mid_back_shin.addOrReplaceChild("right_mid_back_foot", CubeListBuilder.create()
                .texOffs(170, 49).addBox(-0.5F, -0.5F, -3.984F, 1F, 1F, 4F, new CubeDeformation(0F, 0F, -0.016F))
                .texOffs(171, 57).addBox(-0.5F, -0.5F, -6.534F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.14F, -0.334F))
                .texOffs(181, 49).addBox(-0.5F, -0.5F, -3.984F, 1F, 1F, 4F, new CubeDeformation(0.36F, 0.36F, 0.344F)),
                PartPose.offsetAndRotation(0F, 0F, -5.6F, 0.1203F, 0F, 0F));
        PartDefinition p_left_mid_back_leg = p_body.addOrReplaceChild("left_mid_back_leg", CubeListBuilder.create()
                .texOffs(180, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(180, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(-0.25F, -0.25F, -0.3F))
                .texOffs(195, 41).addBox(-1F, -1F, -6.1F, 2F, 2F, 5F, new CubeDeformation(0.2F, 0.2F, 0.15F)),
                PartPose.offsetAndRotation(3F, 0.9F, 1.5F, -0.9076F, -1.85F, 0F));
        PartDefinition p_left_mid_back_shin = p_left_mid_back_leg.addOrReplaceChild("left_mid_back_shin", CubeListBuilder.create()
                .texOffs(189, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(210, 41).addBox(-1F, -1F, -5.9F, 2F, 2F, 5F, new CubeDeformation(-0.35F, -0.35F, -0.3F))
                .texOffs(225, 41).addBox(-1F, -1F, -5.9F, 2F, 2F, 5F, new CubeDeformation(0.1F, 0.1F, 0.15F)),
                PartPose.offsetAndRotation(0F, 0F, -5.8F, 2.009F, 0F, 0F));
        PartDefinition p_left_mid_back_foot = p_left_mid_back_shin.addOrReplaceChild("left_mid_back_foot", CubeListBuilder.create()
                .texOffs(192, 49).addBox(-0.5F, -0.5F, -3.984F, 1F, 1F, 4F, new CubeDeformation(0F, 0F, -0.016F))
                .texOffs(198, 57).addBox(-0.5F, -0.5F, -6.534F, 1F, 1F, 3F, new CubeDeformation(-0.14F, -0.14F, -0.334F))
                .texOffs(203, 49).addBox(-0.5F, -0.5F, -3.984F, 1F, 1F, 4F, new CubeDeformation(0.36F, 0.36F, 0.344F)),
                PartPose.offsetAndRotation(0F, 0F, -5.6F, 0.1203F, 0F, 0F));
        PartDefinition p_right_back_leg = p_body.addOrReplaceChild("right_back_leg", CubeListBuilder.create()
                .texOffs(207, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(51, 32).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.1F))
                .texOffs(68, 32).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(0.2F, 0.2F, 0.35F)),
                PartPose.offsetAndRotation(-2.6F, 0.8F, 3F, -0.8029F, 2.4784F, 0F));
        PartDefinition p_right_back_shin = p_right_back_leg.addOrReplaceChild("right_back_shin", CubeListBuilder.create()
                .texOffs(216, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(85, 32).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.1F))
                .texOffs(102, 32).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(0.1F, 0.1F, 0.35F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.4075F, 0F, 0F));
        PartDefinition p_right_back_foot = p_right_back_shin.addOrReplaceChild("right_back_foot", CubeListBuilder.create()
                .texOffs(240, 41).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(0F, 0F, -0.312F))
                .texOffs(214, 49).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.14F, -0.14F, -0.438F))
                .texOffs(0, 49).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(0.36F, 0.36F, 0.048F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 0.5124F, 0F, 0F));
        PartDefinition p_left_back_leg = p_body.addOrReplaceChild("left_back_leg", CubeListBuilder.create()
                .texOffs(225, 57).addBox(-1F, -1F, -1.8F, 2F, 2F, 2F, new CubeDeformation(-0.07F, -0.07F, -0.2F))
                .texOffs(119, 32).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(-0.25F, -0.25F, -0.1F))
                .texOffs(136, 32).addBox(-1F, -1F, -7.3F, 2F, 2F, 6F, new CubeDeformation(0.2F, 0.2F, 0.35F)),
                PartPose.offsetAndRotation(2.6F, 0.8F, 3F, -0.8029F, -2.4784F, 0F));
        PartDefinition p_left_back_shin = p_left_back_leg.addOrReplaceChild("left_back_shin", CubeListBuilder.create()
                .texOffs(234, 57).addBox(-1F, -1.026F, -1.55F, 2F, 2F, 2F, new CubeDeformation(-0.22F, -0.22F, -0.25F))
                .texOffs(153, 32).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(-0.35F, -0.35F, -0.1F))
                .texOffs(170, 32).addBox(-1F, -1F, -7.1F, 2F, 2F, 6F, new CubeDeformation(0.1F, 0.1F, 0.35F)),
                PartPose.offsetAndRotation(0F, 0F, -7.2F, 1.4075F, 0F, 0F));
        PartDefinition p_left_back_foot = p_left_back_shin.addOrReplaceChild("left_back_foot", CubeListBuilder.create()
                .texOffs(15, 49).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(0F, 0F, -0.312F))
                .texOffs(225, 49).addBox(-0.5F, -0.5F, -8.838F, 1F, 1F, 4F, new CubeDeformation(-0.14F, -0.14F, -0.438F))
                .texOffs(30, 49).addBox(-0.5F, -0.5F, -5.688F, 1F, 1F, 6F, new CubeDeformation(0.36F, 0.36F, 0.048F)),
                PartPose.offsetAndRotation(0F, 0F, -7F, 0.5124F, 0F, 0F));
        return mesh;
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
